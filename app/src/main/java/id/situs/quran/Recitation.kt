package id.situs.quran

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mishary Alafasy, one file per verse, from the site's own bucket. */
fun recitationUrl(surah: Int, verse: Int) = String.format(Locale.ROOT, "https://quran-img.situs.id/voices_tanzil_net/%03d%03d.m4a", surah, verse)

/** Holds the player, so the recitation goes on with the screen off and shows in the notification and on the lock screen. */
class RecitationService : MediaSessionService() {
    private var session: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val speech = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()
        val player = ExoPlayer.Builder(this).setAudioAttributes(speech, true).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_NETWORK).build()
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        session = MediaSession.Builder(this, player).setSessionActivity(open).setCallback(Items).build()
    }

    /** A controller only sends the id of a verse ("2:255"); its address is filled in here. */
    private object Items : MediaSession.Callback {
        override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo, items: List<MediaItem>): ListenableFuture<List<MediaItem>> =
            Futures.immediateFuture(
                items.mapNotNull { item ->
                    val (surah, verse) = item.mediaId.split(":").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
                    item.buildUpon().setUri(recitationUrl(surah, verse)).build()
                },
            )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/** What the screens see of the recitation. Playing a verse goes on with the next ones until the surah ends. */
class Recitation(private val context: Context, private val scope: CoroutineScope, private val onError: () -> Unit) {
    /** the surah that is loaded, null when nothing is */
    var surah by mutableStateOf<Surah?>(null)
        private set
    var verse by mutableIntStateOf(0)
        private set
    var paused by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var position by mutableLongStateOf(0)
        private set
    var duration by mutableLongStateOf(0)
        private set

    /** the verse changed by itself or from the player, not by a tap on it: the page scrolls to it */
    var follow by mutableStateOf(false)
        private set

    private var connecting: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = update(player)

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) follow = true
        }

        override fun onPlayerError(error: PlaybackException) {
            stop()
            onError()
        }
    }

    init {
        scope.launch {
            while (true) {
                delay(250)
                controller?.let { if (surah != null && it.isPlaying) update(it) }
            }
        }
    }

    private fun update(player: Player) {
        if (surah == null) return
        if (player.playbackState == Player.STATE_ENDED) return stop()
        if (player.mediaItemCount == 0) return
        verse = player.currentMediaItemIndex + 1
        paused = !player.playWhenReady
        loading = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
        position = player.currentPosition
        duration = player.duration.coerceAtLeast(0) // unknown is negative
    }

    fun play(surah: Surah, verse: Int) {
        this.surah = surah
        this.verse = verse
        follow = false
        paused = false
        loading = true
        position = 0
        duration = 0
        withController { player ->
            if (this.surah != surah) return@withController // stopped, or another surah, while the player was starting
            val items = List(surah.ayat) { i ->
                val about = MediaMetadata.Builder().setTitle("${surah.name}: ${i + 1}").setArtist("Mishary Alafasy").build()
                MediaItem.Builder().setMediaId("${surah.no}:${i + 1}").setMediaMetadata(about).build()
            }
            player.setMediaItems(items, this.verse - 1, 0)
            player.prepare()
            player.play()
        }
    }

    /** The button on a verse: start it, or pause and resume it when it is the one that is loaded. */
    fun toggle(surah: Surah, verse: Int) {
        if (this.surah == surah && this.verse == verse) togglePause()
        else play(surah, verse)
    }

    fun togglePause() {
        controller?.let { if (it.playWhenReady) it.pause() else it.play() }
    }

    fun go(verse: Int) {
        val count = surah?.ayat ?: return
        if (verse in 1..count) controller?.run {
            seekTo(verse - 1, 0)
            play()
        }
    }

    fun seek(position: Long) {
        controller?.seekTo(position)
    }

    fun stop() {
        surah = null
        verse = 0
        controller?.run {
            stop()
            clearMediaItems()
        }
    }

    private fun withController(use: (MediaController) -> Unit) {
        controller?.takeIf { it.isConnected }?.let { return use(it) }
        val future = connecting ?: MediaController.Builder(context, SessionToken(context, ComponentName(context, RecitationService::class.java))).buildAsync().also { connecting = it }
        future.addListener({
            connecting = null
            val made = runCatching { future.get() }.getOrNull()
            if (made == null) {
                stop()
                onError()
            } else {
                if (controller !== made) made.addListener(listener)
                controller = made
                use(made)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun release() {
        stop()
        connecting?.let { MediaController.releaseFuture(it) }
        controller?.release()
        controller = null
    }
}
