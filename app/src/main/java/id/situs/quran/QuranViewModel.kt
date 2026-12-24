package id.situs.quran

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope

/** A page that is open; [id] keeps its scroll position apart from another visit to the same page. */
data class Entry(val id: Int, val route: Route)

class QuranViewModel(app: Application, private val handle: SavedStateHandle) : AndroidViewModel(app) {
    private val settings = Settings(app)
    val store = QuranStore(app)
    val recitation = Recitation(app, viewModelScope) { Toast.makeText(app, stringsFor(lang).audioFailed, Toast.LENGTH_LONG).show() }

    var dark by mutableStateOf(settings.dark)
        private set
    var lang by mutableStateOf(settings.lang)
        private set
    var query by mutableStateOf(handle.get<String>(QUERY).orEmpty())
        private set

    /** The open pages, the one on the screen last. The list of surahs is always at the bottom. */
    var stack by mutableStateOf(restore())
        private set
    val route get() = stack.last().route

    private fun restore(): List<Entry> {
        val saved = handle.get<ArrayList<String>>(STACK).orEmpty().mapIndexedNotNull { i, path -> store.surahs.route(path)?.let { Entry(i, it) } }
        return saved.ifEmpty { listOf(Entry(0, Route.Home)) }
    }

    private fun show(next: List<Entry>) {
        stack = next
        handle[STACK] = ArrayList(next.map { it.route.path })
        // the recitation belongs to the page of its surah
        if (recitation.surah != null && (next.last().route as? Route.Read)?.surah != recitation.surah) recitation.stop()
    }

    private fun entry(route: Route) = Entry(stack.maxOf { it.id } + 1, route)

    /** Opens a page. The list closes everything above it. */
    fun open(route: Route) {
        if (route == Route.Home) show(stack.take(1))
        else if (route != this.route) show(stack + entry(route))
    }

    /** Another page in the place of this one: the next surah, the next picture. */
    fun swap(route: Route) = show(stack.dropLast(1) + entry(route))

    /** From a picture to its verse: back to the surah when it is the page below. */
    fun openVerse(surah: Surah, verse: Int) {
        val below = stack.dropLast(1)
        val same = (below.lastOrNull()?.route as? Route.Read)?.surah == surah
        show((if (same) below.dropLast(1) else below) + entry(Route.Read(surah, verse)))
    }

    /** False when there is nothing to go back to. */
    fun back(): Boolean {
        when {
            stack.size > 1 -> show(stack.dropLast(1))
            query.isNotEmpty() -> type("")
            else -> return false
        }
        return true
    }

    /** Typing on another page shows the list with what matches. */
    fun type(text: String) {
        query = text
        handle[QUERY] = text
        if (text.isNotEmpty() && route != Route.Home) open(Route.Home)
    }

    /** The keyboard's go key: opens "2:124", or the surah when only one matches. */
    fun submit() {
        val ref = store.surahs.parseRef(query)
        val target = if (ref != null) Route.Read(ref.surah, ref.n) else store.surahs.search(query, lang).singleOrNull()?.let { Route.Read(it) }
        if (target == null) return
        type("")
        open(target)
    }

    fun openLink(url: String) {
        val (lang, route) = store.surahs.link(url) ?: return
        if (lang != null) changeLang(lang)
        type("")
        open(route)
    }

    fun toggleTheme() {
        dark = !dark
        settings.dark = dark
    }

    fun changeLang(lang: Lang) {
        this.lang = lang
        settings.lang = lang
    }

    override fun onCleared() = recitation.release()

    private companion object {
        const val STACK = "stack"
        const val QUERY = "query"
    }
}
