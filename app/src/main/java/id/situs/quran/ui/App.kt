package id.situs.quran.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.quran.Lang
import id.situs.quran.QuranViewModel
import id.situs.quran.R
import id.situs.quran.Route
import id.situs.quran.Strings
import id.situs.quran.stringsFor
import id.situs.quran.url

/** The height of the header under the status bar. */
val HEADER = 56.dp

@Composable
fun App(model: QuranViewModel) {
    val palette = LocalPalette.current
    val t = stringsFor(model.lang)
    val entry = model.stack.last()
    val pages = rememberSaveableStateHolder()
    // pages that were closed forget their scroll position
    val seen = remember { mutableStateMapOf<Int, Unit>() }
    LaunchedEffect(model.stack) {
        val open = model.stack.map { it.id }
        (seen.keys - open.toSet()).forEach { pages.removeState(it); seen.remove(it) }
        open.forEach { seen[it] = Unit }
    }
    val scrolled = remember { mutableStateMapOf<Int, Boolean>() }
    BackHandler(enabled = model.stack.size > 1 || model.query.isNotEmpty()) { model.back() }

    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val top = status + HEADER
    Box(Modifier.fillMaxSize().background(palette.bg).imePadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val report = { value: Boolean -> scrolled[entry.id] = value }
        key(entry.id) {
            pages.SaveableStateProvider(entry.id) {
                when (val route = entry.route) {
                    Route.Home -> HomePage(model, t, top, report)
                    Route.Shalat -> ShalatPage(model.lang, t.shalat, top, report)
                    is Route.Read -> ReadPage(model, route, t, top)
                    is Route.Picture -> PicturePage(model, route, t, top, report)
                }
            }
        }
        // on a page with a banner the header is a pill floating over it, and a full-width bar once the page is scrolled
        Header(model, t, status, bar = entry.route is Route.Read || scrolled[entry.id] == true)
    }
}

@Composable
private fun Header(model: QuranViewModel, t: Strings, status: Dp, bar: Boolean) {
    val palette = LocalPalette.current
    val inset by animateDpAsState(if (bar) 0.dp else 12.dp, label = "inset")
    val drop by animateDpAsState(if (bar) 0.dp else 8.dp, label = "drop")
    val corner by animateDpAsState(if (bar) 0.dp else 28.dp, label = "corner")
    val shape = RoundedCornerShape(corner)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (bar) Spacer(Modifier.fillMaxWidth().height(status).background(palette.card))
        Row(
            Modifier.padding(top = status + drop, start = inset, end = inset).widthIn(max = if (bar) Dp.Unspecified else 1024.dp).fillMaxWidth()
                .shadow(if (bar) 2.dp else 8.dp, shape).background(palette.card, shape).height(HEADER).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button) { model.type(""); model.open(Route.Home) }.semantics { contentDescription = t.home }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.logo), null, Modifier.height(20.dp))
            }
            SearchBox(model.query, model::type, model::submit, t, Modifier.weight(1f))
            Row(Modifier.height(40.dp).clip(CircleShape).background(palette.ink.copy(alpha = .1f)).padding(4.dp)) {
                Section(R.drawable.ic_book_open, t.home, model.route != Route.Shalat) { model.open(Route.Home) }
                Section(R.drawable.ic_clock, t.shalat.nav, model.route == Route.Shalat) { model.open(Route.Shalat) }
            }
            val other = if (model.lang == Lang.ID) Lang.EN else Lang.ID
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button) { model.changeLang(other) }.semantics { contentDescription = "${t.language}: ${model.lang.name}" },
                contentAlignment = Alignment.Center,
            ) { Label(model.lang.name, style = type(14.sp, weight = FontWeight.Bold)) }
            IconButton(if (model.dark) R.drawable.ic_sun else R.drawable.ic_moon, t.theme, tint = palette.ink, size = 36.dp, onClick = model::toggleTheme)
        }
    }
}

@Composable
private fun Section(icon: Int, label: String, on: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.fillMaxHeight().size(width = 36.dp, height = 32.dp).clip(CircleShape).background(if (on) palette.accent else palette.accent.copy(alpha = 0f))
            .clickable(role = Role.Tab, onClick = onClick).semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, if (on) palette.accentInk else palette.muted, size = 16.dp) }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, onSubmit: () -> Unit, t: Strings, modifier: Modifier) {
    val palette = LocalPalette.current
    val focus = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.height(40.dp).clip(CircleShape).background(palette.ink.copy(alpha = .08f)).semantics { contentDescription = t.searchLabel },
        singleLine = true,
        textStyle = type(14.sp),
        cursorBrush = SolidColor(palette.accentText),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); onSubmit() }),
        decorationBox = { field ->
            Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(R.drawable.ic_search, palette.muted, size = 16.dp)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Label(t.search, style = type(14.sp, palette.muted), maxLines = 1)
                    field()
                }
                if (value.isNotEmpty()) IconButton(R.drawable.ic_x, t.close, size = 36.dp) { onChange("") }
            }
        },
    )
}

/** The address of the page on the site: the preview of a verse's address is its picture. */
fun Context.share(route: Route, lang: Lang, title: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TITLE, title).putExtra(Intent.EXTRA_TEXT, route.url(lang))
    startActivity(Intent.createChooser(send, null))
}
