package id.situs.quran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.quran.Lang
import id.situs.quran.QuranViewModel
import id.situs.quran.R
import id.situs.quran.Route
import id.situs.quran.Strings
import id.situs.quran.Surah
import id.situs.quran.parseRef
import id.situs.quran.search

private const val TAB_JUZ = 1
private const val TAB_ORDER = 2

/** Tells the header when a page with a banner is scrolled. */
@Composable
fun ReportScroll(state: LazyListState, onScrolled: (Boolean) -> Unit) {
    val scrolled by remember { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 20 } }
    LaunchedEffect(scrolled) { onScrolled(scrolled) }
}

/** The list of surahs: all in order, by the juz they start in, or in the order they were revealed. */
@Composable
fun HomePage(model: QuranViewModel, t: Strings, top: Dp, onScrolled: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    val focus = LocalFocusManager.current
    val lang = model.lang
    val surahs = model.store.surahs
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(false) }
    val ref = remember(model.query) { surahs.parseRef(model.query) }
    val found = remember(model.query, lang) { if (ref != null) surahs else surahs.search(model.query, lang) }
    val list = rememberLazyListState()
    ReportScroll(list, onScrolled)

    val open = { route: Route ->
        focus.clearFocus()
        model.open(route)
    }

    BoxWithConstraints {
        val columns = if (maxWidth < 640.dp) 1 else if (maxWidth < 1024.dp) 2 else 3
        LazyColumn(state = list, contentPadding = WindowInsets.navigationBars.asPaddingValues(), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Banner(top + 40.dp, 36.dp) {
                    Heading(t.heading)
                    Label(t.bannerCredit, Modifier.padding(top = 8.dp), type(14.sp, palette.bannerInk.copy(alpha = .8f), line = 1.6f))
                }
            }
            item {
                Row(Modifier.page().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tabs(t.tabs, tab) { tab = it }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.height(40.dp).clip(CircleShape).clickable(role = Role.Button) { descending = !descending }.semantics { contentDescription = t.sortLabel }.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label(if (descending) t.sortDesc else t.sortAsc, style = type(14.sp, palette.muted, FontWeight.Medium), maxLines = 1)
                        Icon(if (descending) R.drawable.ic_chevron_down else R.drawable.ic_chevron_up, palette.muted, size = 14.dp)
                    }
                }
            }
            if (ref != null) item {
                Row(
                    Modifier.page().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).card(palette.accent).clickable { model.type(""); open(Route.Read(ref.surah, ref.n)) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(t.goTo(ref.surah.name, ref.n), Modifier.weight(1f), type(weight = FontWeight.Medium))
                    Icon(R.drawable.ic_chevron_right, palette.ink)
                }
            }
            if (found.isEmpty()) item { Label(t.noResult, Modifier.padding(48.dp), type(color = palette.muted)) }
            if (tab == TAB_JUZ) {
                val groups = found.groupBy { it.juz }.toSortedMap(if (descending) reverseOrder() else naturalOrder())
                for ((juz, group) in groups) {
                    item(key = "juz$juz") { Label("Juz $juz", Modifier.page().padding(start = 18.dp, top = 8.dp, bottom = 8.dp).semantics { heading() }, type(14.sp, palette.muted, FontWeight.SemiBold)) }
                    cards(group, columns, lang, t) { open(Route.Read(it)) }
                }
            } else {
                val sorted = found.sortedBy { (if (tab == TAB_ORDER) it.order else it.no) * if (descending) -1 else 1 }
                cards(sorted, columns, lang, t) { open(Route.Read(it)) }
            }
            item { Footer(t.credit) }
        }
    }
}

fun Modifier.card(border: Color, fill: Color? = null) = this.then(Modifier.clip(RoundedCornerShape(16.dp))).let { if (fill == null) it else it.background(fill) }.border(1.dp, border, RoundedCornerShape(16.dp))

private fun LazyListScope.cards(surahs: List<Surah>, columns: Int, lang: Lang, t: Strings, onOpen: (Surah) -> Unit) {
    items(surahs.chunked(columns), key = { row -> row[0].no }) { row ->
        Row(Modifier.page().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (surah in row) SurahCard(surah, lang, t, Modifier.weight(1f)) { onOpen(surah) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SurahCard(surah: Surah, lang: Lang, t: Strings, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier.card(palette.line, palette.card).clickable(onClick = onClick).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).background(palette.bg, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Label("${surah.no}", style = type(14.sp, palette.muted, FontWeight.SemiBold))
        }
        Column(Modifier.weight(1f)) {
            Label(surah.name, style = type(weight = FontWeight.SemiBold), maxLines = 1)
            Label("${surah.meaning(lang)} · ${t.verses(surah.ayat)}", style = type(12.sp, palette.muted), maxLines = 1)
        }
        Label(surah.arabic, style = arabic(24.sp, palette.accentText, 1.7f), maxLines = 1)
    }
}

@Composable
private fun Tabs(tabs: List<String>, value: Int, onChange: (Int) -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.background(palette.line.copy(alpha = .6f), CircleShape).padding(4.dp)) {
        tabs.forEachIndexed { i, label ->
            Box(
                Modifier.height(34.dp).clip(CircleShape).background(if (i == value) palette.accent else Color.Transparent).selectable(i == value, role = Role.Tab) { onChange(i) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Label(label, style = type(14.sp, if (i == value) palette.accentInk else palette.muted, FontWeight.Medium).copy(textAlign = TextAlign.Center), maxLines = 1) }
        }
    }
}
