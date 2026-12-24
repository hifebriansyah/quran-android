package id.situs.quran.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.situs.quran.Day
import id.situs.quran.Lang
import id.situs.quran.NextPrayer
import id.situs.quran.Prayer
import id.situs.quran.R
import id.situs.quran.SHALAT_YEARS
import id.situs.quran.ShalatStrings
import id.situs.quran.ShalatViewModel
import id.situs.quran.countdown
import id.situs.quran.month
import id.situs.quran.nextPrayer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as NameStyle
import kotlinx.coroutines.delay

/** The prayer times of a city: today's with a countdown, and a whole month. */
@Composable
fun ShalatPage(lang: Lang, t: ShalatStrings, top: Dp, onScrolled: (Boolean) -> Unit, model: ShalatViewModel = viewModel()) {
    val palette = LocalPalette.current
    val list = rememberLazyListState()
    ReportScroll(list, onScrolled)
    val now = now()
    val today = model.days[now.toLocalDate()]
    val next = today?.let { nextPrayer(now, it, model.days[now.toLocalDate().plusDays(1)]) }
    LazyColumn(state = list, contentPadding = WindowInsets.navigationBars.asPaddingValues(), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Banner(top + 40.dp, 28.dp) {
                Heading(t.heading)
                Label(t.subtitle, Modifier.padding(top = 6.dp), type(14.sp, palette.bannerInk.copy(alpha = .8f)))
            }
        }
        item {
            Column(Modifier.page().padding(start = 16.dp, end = 16.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (today != null && next != null) Today(today, next, model, lang, t)
                Choices(model, lang, t)
                Month(model, next?.current, now.toLocalDate(), lang, t)
            }
        }
        item { Footer(t.credit) }
    }
}

/** The time, every second while the app is on the screen. */
@Composable
private fun now(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalDateTime.now()
                delay(1000L - now.nano / 1_000_000)
            }
        }
    }
    return now
}

private val NUMBERS = TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun Today(today: Day, next: NextPrayer, model: ShalatViewModel, lang: Lang, t: ShalatStrings) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().card(palette.line, palette.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label(t.today, Modifier.background(palette.accent, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp), type(12.sp, palette.accentInk, FontWeight.SemiBold))
            Label(today.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", lang.locale)), style = type(14.sp, palette.muted, FontWeight.Medium))
            Label("${model.place.city} · ${model.place.province}", Modifier.semantics { heading() }, type(18.sp, weight = FontWeight.Bold, line = 1.3f))
        }
        Row(
            Modifier.fillMaxWidth().background(palette.accent.copy(alpha = .1f), RoundedCornerShape(12.dp)).border(1.dp, palette.accent.copy(alpha = .4f), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Label("${t.next} (${t.prayers[next.prayer.ordinal]}${if (next.tomorrow) " · ${t.tomorrow}" else ""} ${next.at})", style = type(12.sp, palette.muted, FontWeight.Medium))
                Label(countdown(next.left), style = type(22.sp, palette.accentText, FontWeight.Bold).merge(NUMBERS))
            }
            Icon(R.drawable.ic_clock, palette.accentText, size = 26.dp)
        }
        BoxWithConstraints {
            val columns = if (maxWidth < 560.dp) 4 else 8
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in Prayer.entries.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (prayer in row) {
                        val on = prayer == next.current
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            Modifier.weight(1f).background(if (on) palette.accent.copy(alpha = .15f) else palette.bg.copy(alpha = .6f), shape).border(if (on) 2.dp else 1.dp, if (on) palette.accent else palette.line, shape).padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Label(t.prayers[prayer.ordinal], style = type(12.sp, if (on) palette.accentText else palette.muted, FontWeight.SemiBold), maxLines = 1)
                            Label("${today.times[prayer]}", style = type(16.sp, weight = FontWeight.Bold).merge(NUMBERS), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(model: ShalatViewModel, lang: Lang, t: ShalatStrings) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val notFound = { Toast.makeText(context, t.noLocation, Toast.LENGTH_LONG).show() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) model.locate(notFound) else notFound() }
    Column(Modifier.fillMaxWidth().card(palette.line, palette.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Choice(t.province, model.place.province, model.provinces, { it.name == model.place.province }, { it.name }, Modifier.fillMaxWidth(), model::choose)
        Choice(t.city, model.place.city, model.cities, { it.name == model.place.city }, { it.name }, Modifier.fillMaxWidth(), model::choose)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val name = { m: Month -> m.getDisplayName(NameStyle.FULL_STANDALONE, lang.locale) }
            Choice(t.month, name(model.month.month), Month.entries, { it == model.month.month }, name, Modifier.weight(1f)) { model.choose(model.month.withMonth(it.value)) }
            Choice(t.year, "${model.month.year}", SHALAT_YEARS.toList(), { it == model.month.year }, { "$it" }, Modifier.weight(1f)) { model.choose(model.month.withYear(it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.height(44.dp).alpha(if (model.locating) .6f else 1f).clip(CircleShape).background(palette.bg).border(1.dp, palette.line, CircleShape).clickable(!model.locating, role = Role.Button) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) model.locate(notFound)
                    else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }.padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(R.drawable.ic_map_pin, palette.ink, size = 16.dp)
                Label(if (model.locating) t.locating else t.useLocation, style = type(13.sp, weight = FontWeight.SemiBold))
            }
            Spacer(Modifier.weight(1f))
            IconButton(R.drawable.ic_refresh_cw, t.refresh, Modifier.border(1.dp, palette.line, CircleShape).background(palette.bg, CircleShape), palette.ink, enabled = !model.loading, size = 44.dp) { model.load(fresh = true) }
        }
        Label(t.hint, style = type(12.sp, palette.muted))
    }
}

@Composable
private fun <T> Choice(label: String, value: String, options: List<T>, chosen: (T) -> Boolean, name: (T) -> String, modifier: Modifier, onChoose: (T) -> Unit) {
    val palette = LocalPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, style = type(12.sp, palette.muted, FontWeight.SemiBold))
        SelectField(label, value, options, chosen, name, label, Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), palette.bg, onChoose)
    }
}

@Composable
private fun Month(model: ShalatViewModel, current: Prayer?, today: LocalDate, lang: Lang, t: ShalatStrings) {
    val palette = LocalPalette.current
    val days = remember(model.days, model.month) { model.days.month(model.month) }
    Column(Modifier.fillMaxWidth().card(palette.line, palette.card)) {
        Column(Modifier.padding(16.dp)) {
            Label("${t.monthly} · ${model.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", lang.locale))}", Modifier.semantics { heading() }, type(16.sp, weight = FontWeight.Bold))
            Label("${model.place.city}, ${model.place.province}", style = type(12.sp, palette.muted, FontWeight.Medium))
        }
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        when {
            days.isEmpty() && model.loading -> Label(t.loading, Modifier.fillMaxWidth().padding(vertical = 56.dp), type(14.sp, palette.muted).copy(textAlign = TextAlign.Center))
            days.isEmpty() || model.failed -> Column(Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(t.errorTitle, style = type(weight = FontWeight.SemiBold))
                Label(t.errorText, style = type(14.sp, palette.muted).copy(textAlign = TextAlign.Center))
            }
            else -> Column(Modifier.horizontalScroll(rememberScrollState())) {
                Line(palette.bg.copy(alpha = .6f), listOf(t.date, t.day) + t.prayers, palette.muted, FontWeight.SemiBold, current)
                val date = DateTimeFormatter.ofPattern("d MMM", lang.locale)
                val weekday = DateTimeFormatter.ofPattern("EEEE", lang.locale)
                for (day in days) {
                    val on = day.date == today
                    val cells = listOf(day.date.format(date), day.date.format(weekday)) + Prayer.entries.map { "${day.times[it]}" }
                    Line(if (on) palette.accent.copy(alpha = .15f) else Color.Transparent, cells, palette.ink, if (on) FontWeight.SemiBold else FontWeight.Normal, current)
                }
            }
        }
    }
}

@Composable
private fun Line(back: Color, cells: List<String>, color: Color, weight: FontWeight, current: Prayer?) {
    val palette = LocalPalette.current
    Row(Modifier.background(back)) {
        cells.forEachIndexed { i, cell ->
            val on = current != null && i - 2 == current.ordinal
            Box(Modifier.width(if (i == 0) 84.dp else if (i == 1) 92.dp else 72.dp).background(if (on) palette.accent.copy(alpha = .15f) else Color.Transparent).padding(vertical = 10.dp)) {
                Label(
                    cell,
                    Modifier.fillMaxWidth().padding(start = if (i == 0) 16.dp else 4.dp),
                    type(13.sp, if (on) palette.accentText else color, if (on) FontWeight.Bold else weight).merge(NUMBERS).copy(textAlign = if (i < 2) TextAlign.Start else TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}
