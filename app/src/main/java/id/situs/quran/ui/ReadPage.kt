package id.situs.quran.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.quran.QuranViewModel
import id.situs.quran.R
import id.situs.quran.Recitation
import id.situs.quran.Route
import id.situs.quran.Strings
import id.situs.quran.Surah
import id.situs.quran.SurahText
import id.situs.quran.Verse
import id.situs.quran.endOfAyah
import kotlinx.coroutines.launch

/** One surah. It opens at the verse of the route, if there is one. */
@Composable
fun ReadPage(model: QuranViewModel, route: Route.Read, t: Strings, top: Dp) {
    val surah = route.surah
    // the old text stays until the other language is read, so the page keeps its place
    val text by produceState<SurahText?>(null, surah, model.lang) { value = model.store.read(surah, model.lang) }
    Column(Modifier.fillMaxSize().padding(top = top)) {
        var target by rememberSaveable { mutableStateOf(route.verse) }
        val shown = text
        if (shown == null) SurahNav(model, surah, t) {}
        else {
            val list = rememberLazyListState(initialFirstVisibleItemIndex = route.verse ?: 0) // item 0 is the heading, so verse n is item n
            val scope = rememberCoroutineScope()
            SurahNav(model, surah, t) { n ->
                target = n
                scope.launch { list.scrollToItem(n) }
            }
            val recitation = model.recitation
            val current = if (recitation.surah == surah) recitation.verse else 0
            LaunchedEffect(current) { // the next verse comes to the upper part of the screen
                if (current > 0 && recitation.follow) list.animateScrollToItem(current, -list.layoutInfo.viewportSize.height / 5)
            }
            Box {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    list,
                    WindowInsets.navigationBars.asPaddingValues(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item { SurahHeading(surah, shown.bismillah, model, t) }
                    items(shown.verses, key = { it.n }) { VerseRow(model, surah, it, t, marked = if (current > 0) current == it.n else target == it.n) }
                    item { Footer(t.credit, if (current > 0) Modifier.padding(bottom = 64.dp) else Modifier) }
                }
                if (current > 0) Player(recitation, surah, t, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun SurahNav(model: QuranViewModel, surah: Surah, t: Strings, onVerse: (Int) -> Unit) {
    val palette = LocalPalette.current
    val surahs = model.store.surahs
    Column(Modifier.fillMaxWidth().background(palette.bg), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.page().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(R.drawable.ic_layout_grid, t.home) { model.open(Route.Home) }
            Spacer(Modifier.weight(1f))
            val prev = surahs.getOrNull(surah.no - 2)
            val next = surahs.getOrNull(surah.no)
            IconButton(R.drawable.ic_chevron_left, t.prev, enabled = prev != null) { prev?.let { model.swap(Route.Read(it)) } }
            Select(t.surah, surah.name, surahs, { it.no == surah.no }, { "${it.no}. ${it.name}" }, t.close, Modifier.widthIn(max = 140.dp)) { if (it != surah) model.swap(Route.Read(it)) }
            Select(t.pickVerse, t.pickVerse, (1..surah.ayat).toList(), { false }, { "$it" }, t.close, Modifier.widthIn(max = 130.dp), onVerse)
            IconButton(R.drawable.ic_chevron_right, t.next, enabled = next != null) { next?.let { model.swap(Route.Read(it)) } }
        }
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
    }
}

@Composable
private fun SurahHeading(surah: Surah, bismillah: String?, model: QuranViewModel, t: Strings) {
    val palette = LocalPalette.current
    Column(Modifier.page().padding(horizontal = 16.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label("${if (surah.meccan) t.meccan else t.medinan} · Juz ${surah.juz} · ${t.verses(surah.ayat)}", style = type(12.sp, palette.muted))
        Label(surah.arabic, Modifier.padding(top = 8.dp), arabic(48.sp, palette.accentText, 1.7f))
        Label(surah.name, Modifier.semantics { heading() }, type(24.sp, weight = FontWeight.Bold))
        Label(surah.meaning(model.lang), style = type(14.sp, palette.muted))
        if (bismillah != null) Label(bismillah, Modifier.padding(top = 20.dp), arabic(30.sp, line = 2.2f).copy(textAlign = TextAlign.Center))
    }
}

@Composable
private fun VerseRow(model: QuranViewModel, surah: Surah, verse: Verse, t: Strings, marked: Boolean) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val recitation = model.recitation
    val loaded = recitation.surah == surah && recitation.verse == verse.n
    val playing = loaded && !recitation.paused
    val back by animateColorAsState(if (marked) palette.accent.copy(alpha = .1f) else palette.accent.copy(alpha = 0f), label = "marked")
    val picture = Route.Picture(surah, verse.n)
    Column(Modifier.fillMaxWidth().background(back), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.page().padding(horizontal = 16.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(t.verse(verse.n), Modifier.weight(1f), type(12.sp, palette.muted, FontWeight.SemiBold))
                PlayButton(playing, loaded && recitation.loading, t, if (playing) palette.accentText else palette.muted) { recitation.toggle(surah, verse.n) }
                IconButton(R.drawable.ic_copy, t.copy, size = 44.dp) {
                    val text = "${verse.arabic}\n${verse.text}\n— ${surah.name}: ${verse.n}"
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(surah.name, text))
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, t.copied, Toast.LENGTH_SHORT).show() // newer ones show it themselves
                }
                IconButton(R.drawable.ic_image, t.viewImage, size = 44.dp) { model.open(picture) }
                IconButton(R.drawable.ic_share, t.share, size = 44.dp) { context.share(picture, model.lang, "${surah.name}: ${verse.n}") }
            }
            Label("${verse.arabic} ${endOfAyah(verse.n)}", Modifier.fillMaxWidth(), arabic(30.sp))
            Label(verse.latin, Modifier.padding(top = 10.dp), type(14.sp, palette.accentText).copy(fontStyle = FontStyle.Italic))
            Label(verse.text, Modifier.padding(top = 8.dp), type(line = 1.6f))
        }
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
    }
}

/** A spinner takes its place while the sound is loading. */
@Composable
private fun PlayButton(playing: Boolean, loading: Boolean, t: Strings, tint: Color, onClick: () -> Unit) {
    val turn = if (loading) rememberInfiniteTransition(label = "loading").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn").value else 0f
    val icon = if (loading) R.drawable.ic_loader_circle else if (playing) R.drawable.ic_pause else R.drawable.ic_play
    IconButton(icon, if (playing) t.pause else t.play, tint = tint, size = 44.dp, iconModifier = Modifier.rotate(turn), onClick = onClick)
}

/** Floating at the bottom while a recitation is loaded. */
@Composable
private fun Player(recitation: Recitation, surah: Surah, t: Strings, modifier: Modifier) {
    val palette = LocalPalette.current
    Row(
        modifier.navigationBarsPadding().padding(16.dp).widthIn(max = 576.dp).fillMaxWidth().shadow(8.dp, CircleShape).background(palette.card, CircleShape).border(1.dp, palette.line, CircleShape).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val n = recitation.verse
        IconButton(R.drawable.ic_chevron_left, t.prevVerse, enabled = n > 1, size = 44.dp) { recitation.go(n - 1) }
        PlayButton(!recitation.paused, recitation.loading, t, palette.accentText, recitation::togglePause)
        IconButton(R.drawable.ic_chevron_right, t.nextVerse, enabled = n < surah.ayat, size = 44.dp) { recitation.go(n + 1) }
        SeekBar(recitation, t.verse(n), Modifier.weight(1f))
        IconButton(R.drawable.ic_x, t.close, size = 44.dp, onClick = recitation::stop)
    }
}

@Composable
private fun SeekBar(recitation: Recitation, label: String, modifier: Modifier) {
    val palette = LocalPalette.current
    val length by rememberUpdatedState(recitation.duration)
    var dragged by remember { mutableFloatStateOf(-1f) } // where the finger is, or -1
    val played = if (length == 0L) 0f else (recitation.position.toFloat() / length).coerceIn(0f, 1f)
    val shown = if (dragged >= 0) dragged else played
    fun seek(part: Float) {
        if (length > 0) recitation.seek((part * length).toLong())
    }
    Box(
        modifier.height(44.dp).padding(horizontal = 10.dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(played, 0f..1f)
            setProgress { seek(it.coerceIn(0f, 1f)); true }
        }.pointerInput(Unit) { detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragged = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { seek(dragged); dragged = -1f },
                    onDragCancel = { dragged = -1f },
                ) { change, _ -> dragged = (change.position.x / size.width).coerceIn(0f, 1f) }
            }.drawBehind {
                val thick = 4.dp.toPx()
                val y = center.y - thick / 2
                drawRoundRect(palette.line, Offset(0f, y), Size(size.width, thick), CornerRadius(thick))
                drawRoundRect(palette.accentText, Offset(0f, y), Size(size.width * shown, thick), CornerRadius(thick))
                drawCircle(palette.accentText, 7.dp.toPx(), Offset(size.width * shown, center.y))
            },
    )
}
