package id.situs.quran.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withScale
import id.situs.quran.QuranViewModel
import id.situs.quran.R
import id.situs.quran.Route
import id.situs.quran.Strings
import id.situs.quran.Verse
import id.situs.quran.VerseRef
import id.situs.quran.endOfAyah
import id.situs.quran.neighbour
import kotlin.math.roundToInt

/** The picture of one verse, light or dark like the rest of the app. */
@Composable
fun PicturePage(model: QuranViewModel, route: Route.Picture, t: Strings, top: Dp, onScrolled: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val (surah, n) = route
    val surahs = model.store.surahs
    val verse by produceState<Verse?>(null, route, model.lang) { value = model.store.read(surah, model.lang).verses[n - 1] }
    val title = "${surah.name} ${surah.no}:$n"
    val list = rememberLazyListState()
    ReportScroll(list, onScrolled)
    LazyColumn(state = list, contentPadding = WindowInsets.navigationBars.asPaddingValues(), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Banner(top + 32.dp, 20.dp) {
                Heading(t.heading)
                Row(
                    Modifier.padding(top = 8.dp).clip(CircleShape).clickable { model.openVerse(surah, n) }.padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(R.drawable.ic_arrow_left, palette.bannerInk)
                    Label(t.backToVerse("${surah.name} $n"), style = type(14.sp, palette.bannerInk, FontWeight.SemiBold), maxLines = 1)
                }
            }
        }
        item {
            Column(Modifier.widthIn(max = 640.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VerseCard(verse, title)
                Row(
                    Modifier.fillMaxWidth().card(palette.line, palette.card).clickable { context.share(route, model.lang, title) }.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(R.drawable.ic_share, palette.ink)
                    Label(t.share, style = type(weight = FontWeight.SemiBold))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (step in listOf(-1, 1)) {
                        val to = surahs.neighbour(VerseRef(surah, n), step)
                        if (to == null) Spacer(Modifier.weight(1f))
                        else Row(
                            Modifier.weight(1f).card(palette.line, palette.card).clickable { model.swap(Route.Picture(to.surah, to.n)) }
                                .semantics { contentDescription = if (step < 0) t.prevVerse else t.nextVerse }.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, if (step < 0) Alignment.Start else Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (step < 0) Icon(R.drawable.ic_chevron_left, palette.ink)
                            Label("${to.surah.no}:${to.n}", style = type(14.sp, weight = FontWeight.SemiBold))
                            if (step > 0) Icon(R.drawable.ic_chevron_right, palette.ink)
                        }
                    }
                }
            }
        }
        item { Footer(t.credit) }
    }
}

// The card is laid out on 1080 by 1080, like the site's (../quran-web/app/components/AyatCanvas.tsx), and scaled to the size it is shown at.
private const val SIZE = 1080f
private const val PAD = 90f
private const val WIDTH = SIZE - 2 * PAD
private const val BODY_TOP = 163f
private const val BODY_BOTTOM = 925f
private const val LOGO = 52f

private class Block(val lines: List<String>, val paint: TextPaint, val height: Float)

private fun wrap(text: String, paint: Paint): List<String> {
    val lines = mutableListOf<String>()
    var line = ""
    for (word in text.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
        val longer = if (line.isEmpty()) word else "$line $word"
        if (line.isNotEmpty() && paint.measureText(longer) > WIDTH) {
            lines += line
            line = word
        } else line = longer
    }
    return if (line.isEmpty()) lines else lines + line
}

/** The largest size at which the Arabic and the translation fit; a long verse gets tighter lines and a smaller translation. */
private fun layout(verse: Verse, quran: Typeface?, ink: Int): Triple<Block, Block, Float> {
    var size = 74
    while (true) {
        val small = (size * .46f).roundToInt().coerceAtLeast(15).toFloat()
        val gap = if (size >= 34) 34f else 18f
        val arabic = paint(quran, size.toFloat(), ink).let { Block(wrap("${verse.arabic} ${endOfAyah(verse.n)}", it), it, size * if (size >= 52) 2.15f else if (size >= 34) 1.95f else 1.8f) }
        val text = paint(null, small, ink).let { Block(wrap(verse.text, it), it, small * if (size >= 34) 1.5f else 1.4f) }
        if (size == 18 || arabic.lines.size * arabic.height + gap + text.lines.size * text.height <= BODY_BOTTOM - BODY_TOP) return Triple(arabic, text, gap)
        size--
    }
}

private fun paint(font: Typeface?, size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    typeface = font ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    textSize = size
    textAlign = Paint.Align.CENTER
    this.color = color
}

@Composable
private fun VerseCard(verse: Verse?, title: String) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val quran = remember { ResourcesCompat.getFont(context, R.font.amiri_quran) }
    val ink = palette.ink.toArgb()
    val laid = remember(verse, ink) { verse?.let { layout(it, quran, ink) } }
    val logo = painterResource(R.drawable.logo)
    val shape = RoundedCornerShape(16.dp)
    val label = if (verse == null) title else "$title. ${verse.arabic} ${verse.text}"
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).border(1.dp, palette.line, shape).semantics { contentDescription = label }) {
        val unit = size.width / SIZE
        val mark = Size(LOGO * logo.intrinsicSize.width / logo.intrinsicSize.height * unit, LOGO * unit)
        drawContext.canvas.save()
        drawContext.canvas.translate((size.width - mark.width) / 2, (90 - LOGO / 2) * unit)
        with(logo) { draw(mark) }
        drawContext.canvas.restore()
        val canvas = drawContext.canvas.nativeCanvas
        canvas.withScale(unit, unit) {
            val line = Paint().apply { color = palette.line.toArgb() }
            drawRect(PAD, 137f, SIZE - PAD, 138.5f, line)
            drawRect(PAD, 950f, SIZE - PAD, 951.5f, line)
            if (laid != null) {
                val (arabic, text, gap) = laid
                var y = BODY_TOP + (BODY_BOTTOM - BODY_TOP - arabic.lines.size * arabic.height - gap - text.lines.size * text.height) / 2
                for (block in listOf(arabic, text)) {
                    // the middle of a capital letter's height is the middle of the line
                    val base = block.height / 2 + block.paint.textSize * .32f
                    for (l in block.lines) {
                        drawText(l, SIZE / 2, y + base, block.paint)
                        y += block.height
                    }
                    y += gap
                }
            }
            drawText(title, SIZE / 2, 1008f, paint(null, 32f, palette.accentText.toArgb(), bold = true))
        }
    }
}
