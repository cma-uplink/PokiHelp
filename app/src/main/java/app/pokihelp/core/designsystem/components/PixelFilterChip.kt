package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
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
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/** The face a chip group agreed on ([LabelGroup]); null outside one, where each chip decides by its own label. */
val LocalLabelGroupPixel = compositionLocalOf<Boolean?> { null }

/**
 * Chips of one row or group share one face (owner ruling, final gate): the pixel face only when every one of [labels] fits it,
 * else the body face for all. Wrap the row's chips in this.
 */
@Composable
fun LabelGroup(labels: List<String>, content: @Composable () -> Unit) = LabelGroup(labelsFitPixel(labels), content)

/** [LabelGroup] with the face already decided: true the pixel face, false the body face, for every chip inside. */
@Composable
fun LabelGroup(pixel: Boolean, content: @Composable () -> Unit) = CompositionLocalProvider(LocalLabelGroupPixel provides pixel, content = content)

/**
 * 40dp (Pro 28dp; taller when the label wraps) c4 chip, 2dp slab depth (Low). UI audit A1: selected = the selection ink with
 * cream words and a corner notch ([SelectedNotch]); unselected = the cream raised fill with its border; gold is only the
 * primary button. The label is the tag (the body face with tabular figures, A2).
 * [leading] (an icon, decorative) sits before the label; [opensList] ends it with a down chevron.
 */
@Composable
fun PixelFilterChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, pressed: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    opensList: Boolean = false,
    role: Role = Role.Checkbox, // Role.RadioButton for one choice of several
) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    PixelSurface(
        modifier.semantics { this.selected = selected }, shape = PixelShapes.c4,
        color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, pressed = pressed, role = role, tileHeight = LocalDenseTokens.current.chipTile,
        toggleState = if (role == Role.Checkbox) androidx.compose.ui.state.ToggleableState(selected) else null, feedback = Feedback.Select,
    ) {
        if (selected && enabled) SelectedNotch(pick.notch)
        // Long labels wrap at spaces and the tile grows (never an ellipsis).
        Row(Modifier.align(Alignment.Center).padding(horizontal = narrowPad(10.dp, 8.dp), vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            PixelText(label, style = MaterialTheme.pokiType.tag.forLabel(label, LocalLabelGroupPixel.current), maxLines = Int.MAX_VALUE)
            if (opensList) PixelIcon(PixelIcons.chevronDown, null)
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
    PixelFilterChip("Opens a list", false, {}, opensList = true)
}

@Preview(showBackground = true) @Composable private fun ChipsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelFilterChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ChipsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelFilterChipSamples() } }
