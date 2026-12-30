package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/**
 * One kind of filter in a filter sheet: its name in a column of its own, what is set ([value], or "Any" in soft ink) and an arrow. [types]
 * draws each type's symbol and name instead of [value]. [open] null: the row opens another picker; true or false: its choices open under
 * it, in place.
 */
@Composable
fun FilterValueRow(label: String, value: String?, onClick: () -> Unit, modifier: Modifier = Modifier, types: List<String> = emptyList(), open: Boolean? = null) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) { if (open != null) stateDescription = if (open) "Open" else "Closed" },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(label, Modifier.width(if (isLargeText()) 120.dp else 104.dp), style = t.cardTitle)
    if (types.isNotEmpty()) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        types.forEach {
            TypeIcon(it, nameOnLongPress = false)
            Text(it, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else Text(
        // Open, the choices under the row carry the weight; the value steps back.
        value ?: "Any", Modifier.weight(1f), style = t.body, fontWeight = if (value != null && open != true) FontWeight.Medium else null, color = if (value != null && open != true) Color.Unspecified else soft,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    PixelGlyph(when (open) { null -> Glyphs.chevronRight; true -> Glyphs.chevronUp; false -> Glyphs.chevronDown }, tint = soft)
}

/** A filter that is only on or off: the whole row is the switch. */
@Composable
fun FilterSwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    PixelSwitch(on, null)
}

/** One choice of a short list in a pop-up: its words in a 40dp box in a 48dp target, the chosen one ink with a notch. */
@Composable
fun PickLine(label: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pick = MaterialTheme.selection
    PixelSurface(
        modifier.semantics { selected = chosen }, shape = PixelShapes.c4, color = if (chosen) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (chosen) pick.content else LocalContentColor.current, shadow = if (chosen) 0.dp else 2.dp,
        onClick = onClick, role = Role.RadioButton, tileHeight = 40.dp,
    ) {
        if (chosen) SelectedNotch(pick.notch)
        Box(Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp)) {
            Text(label, style = MaterialTheme.pokiType.body, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
