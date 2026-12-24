package id.situs.quran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import id.situs.quran.R

/** A field that shows [value]; a tap opens the list of [options], at the chosen one. */
@Composable
fun <T> Select(
    label: String,
    value: String,
    options: List<T>,
    chosen: (T) -> Boolean,
    name: (T) -> String,
    close: String,
    modifier: Modifier = Modifier,
    onChoose: (T) -> Unit,
) = SelectField(label, value, options, chosen, name, close, modifier, CircleShape, LocalPalette.current.card, onChoose)

@Composable
fun <T> SelectField(
    label: String,
    value: String,
    options: List<T>,
    chosen: (T) -> Boolean,
    name: (T) -> String,
    close: String,
    modifier: Modifier,
    shape: Shape,
    fill: Color,
    onChoose: (T) -> Unit,
) {
    val palette = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.height(if (shape == CircleShape) 38.dp else 46.dp).clip(shape).background(fill).border(1.dp, palette.line, shape)
            .clickable(options.isNotEmpty(), role = Role.DropdownList) { open = true }.semantics { contentDescription = label }.padding(start = 12.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(value, Modifier.weight(1f, fill = shape != CircleShape), type(14.sp, weight = FontWeight.Medium), maxLines = 1)
        Icon(R.drawable.ic_chevron_down, palette.muted, size = 14.dp)
    }
    if (open) Dialog({ open = false }) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(20.dp)).background(palette.card)) {
            Row(Modifier.padding(start = 20.dp, top = 6.dp, end = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(label, Modifier.weight(1f), type(17.sp, weight = FontWeight.Bold))
                IconButton(R.drawable.ic_x, close, size = 44.dp) { open = false }
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
            val at = options.indexOfFirst(chosen)
            LazyColumn(state = rememberLazyListState((at - 3).coerceAtLeast(0))) {
                items(options) { option ->
                    val on = chosen(option)
                    Label(
                        name(option),
                        Modifier.fillMaxWidth().background(if (on) palette.accent.copy(alpha = .15f) else Color.Transparent)
                            .selectable(on, role = Role.RadioButton) { open = false; onChoose(option) }.padding(horizontal = 20.dp, vertical = 12.dp),
                        type(15.sp, if (on) palette.accentText else palette.ink, if (on) FontWeight.SemiBold else FontWeight.Normal),
                    )
                }
            }
        }
    }
}
