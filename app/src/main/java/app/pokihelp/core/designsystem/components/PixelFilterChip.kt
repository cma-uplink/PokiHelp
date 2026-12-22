package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * 28dp (or taller when the label wraps) c2 chip inside a 48dp target, 2dp slab depth (Low); selected = gold with a check icon, a 2dp ink (light) or gold (dark) edge and
 * the night glow. [leading] (an icon, decorative) sits before the label, after the check.
 */
@Composable
fun PixelFilterChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, pressed: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    role: Role = Role.Checkbox, // Role.RadioButton for one choice of several
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.semantics { this.selected = selected }, shape = PixelShapes.c2,
        color = if (selected) c.primaryContainer else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) c.onPrimaryContainer else c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, pressed = pressed, role = role, tileHeight = Dense.chipTile, glow = selected,
        toggleState = if (role == Role.Checkbox) androidx.compose.ui.state.ToggleableState(selected) else null, feedback = Feedback.Select,
    ) {
        if (selected) SelectedEdge(PixelShapes.c2)
        // Long labels wrap at spaces and the tile grows (never an ellipsis).
        Row(Modifier.align(Alignment.Center).padding(horizontal = narrowPad(10.dp, 8.dp), vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) PixelIcon(PixelIcons.check, null)
            leading?.invoke()
            PixelText(label, style = MaterialTheme.pokiType.label.forLabel(label), maxLines = Int.MAX_VALUE)
        }
    }
}

@Composable
internal fun PixelFilterChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    PixelFilterChip("Mega", true, {})
    PixelFilterChip("Upcoming", false, {})
    PixelFilterChip("Pressed", false, {}, pressed = true)
    PixelFilterChip("Disabled", false, {}, enabled = false)
    PixelFilterChip("With icon", true, {}, leading = { PixelIcon(PixelIcons.bolt, null) })
}

@Preview(showBackground = true) @Composable private fun ChipsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelFilterChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ChipsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelFilterChipSamples() } }
