package id.situs.quran.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.quran.R

/** The palette of the site (../quran-web/app/styles/app.css). */
class Palette(
    val bg: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accentText: Color,
    val accentInk: Color,
    val bannerFrom: Color,
    val bannerTo: Color,
    val bannerInk: Color,
) {
    val accent = Color(0xFF30C2B1)
}

private val Light = Palette(
    bg = Color(0xFFF4F2EB), card = Color(0xFFFBFAF6), ink = Color(0xFF404040), muted = Color(0xFF6A6A66), line = Color(0xFFE2DFD3), accentText = Color(0xFF0F7A6E),
    accentInk = Color(0xFF1B2926), bannerFrom = Color(0xFF44CFBF), bannerTo = Color(0xFF30C2B1), bannerInk = Color(0xFF1B2926),
)
private val Dark = Palette(
    bg = Color(0xFF1C1B18), card = Color(0xFF262521), ink = Color(0xFFECE9E1), muted = Color(0xFFA8A59B), line = Color(0xFF37352F), accentText = Color(0xFF5FD9C9),
    accentInk = Color(0xFF10221F), bannerFrom = Color(0xFF1D7F74), bannerTo = Color(0xFF166A61), bannerInk = Color.White,
)

val LocalPalette = staticCompositionLocalOf { Light }
val QuranFont = FontFamily(Font(R.font.amiri_quran))

@Composable
fun QuranTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) Dark else Light
    CompositionLocalProvider(LocalPalette provides palette, LocalTextSelectionColors provides TextSelectionColors(palette.accent, palette.accent.copy(alpha = .35f)), content = content)
}

/** Lines are 1.5 times as high as the letters, unless [line] says otherwise. */
@Composable
fun type(size: TextUnit = 16.sp, color: Color = LocalPalette.current.ink, weight: FontWeight = FontWeight.Normal, line: Float = 1.5f) = TextStyle(
    color = color,
    fontSize = size,
    fontWeight = weight,
    lineHeight = size * line,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

@Composable
fun arabic(size: TextUnit, color: Color = LocalPalette.current.ink, line: Float = 2.3f) =
    type(size, color, line = line).copy(fontFamily = QuranFont, textDirection = TextDirection.Rtl)

@Composable
fun Label(text: String, modifier: Modifier = Modifier, style: TextStyle = type(), maxLines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
fun Icon(@DrawableRes icon: Int, tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) =
    Image(painterResource(icon), null, modifier.size(size), colorFilter = ColorFilter.tint(tint))

@Composable
fun IconButton(
    @DrawableRes icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalPalette.current.muted,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit,
) = Box(
    modifier.size(size).alpha(if (enabled) 1f else .4f).clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Icon(icon, tint, iconModifier) }

/** A page's content is never wider than this. */
fun Modifier.page() = widthIn(max = 1024.dp).fillMaxWidth()

/** The teal banner at the top of a page: the brand gradient, overlapping circles and a soft shade at the edges. The header floats over it. */
@Composable
fun Banner(top: Dp, bottom: Dp, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Box(Modifier.fillMaxWidth().clipToBounds().drawBehind { banner(palette) }, contentAlignment = Alignment.TopCenter) {
        Column(Modifier.page().padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom), content = content)
    }
}

private fun DrawScope.banner(palette: Palette) {
    drawRect(Brush.linearGradient(listOf(palette.bannerFrom, palette.bannerTo)))
    // circles on a triangular lattice, as wide as two steps, so they overlap (../quran-web/tools/make_pattern.py)
    val ink = palette.bannerInk.copy(alpha = .13f)
    val step = 28.dp.toPx()
    val row = step * .866f
    val ring = Stroke(1.1.dp.toPx())
    for (j in -1..(size.height / row).toInt() + 2) {
        for (i in -1..(size.width / step).toInt() + 2) {
            val at = Offset(i * step - if (j % 2 == 0) 0f else step / 2, j * row)
            drawCircle(ink, step, at, style = ring)
            drawCircle(ink, 1.5.dp.toPx(), at)
        }
    }
    val edge = 14.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .1f), Color.Transparent), 0f, edge))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .14f)), size.height - edge, size.height))
}

@Composable
fun Heading(text: String) = Label(text, style = type(30.sp, LocalPalette.current.bannerInk, FontWeight.Bold, 1.2f))

private val TANZIL = Regex("tanzil\\.net", RegexOption.IGNORE_CASE)

/** The credits at the end of a page. Tanzil's terms ask for a link to its site, so its name is one. */
@Composable
fun Footer(text: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val linked = buildAnnotatedString {
        append(text)
        val style = TextLinkStyles(SpanStyle(color = palette.accentText, textDecoration = TextDecoration.Underline))
        for (found in TANZIL.findAll(text)) addLink(LinkAnnotation.Url("https://tanzil.net", style), found.range.first, found.range.last + 1)
    }
    BasicText(linked, modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 36.dp), type(12.sp, palette.muted).copy(textAlign = TextAlign.Center))
}
