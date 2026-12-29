package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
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
 * cream words, a corner notch ([SelectedNotch]) and no step; unselected = the cream raised fill with its border; gold is only the
 * primary button. The label is the tag (the body face with tabular figures, A2).
 * [leading] (an icon, decorative) sits before the label; [opensList] ends it with a down chevron.
 */
@Composable
fun PixelFilterChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, pressed: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    opensList: Boolean = false,
    role: Role = Role.Checkbox, // Role.RadioButton for one choice of several
    maxLines: Int = Int.MAX_VALUE, // 1 in a row that must stay one line
    spoken: String? = null, // what TalkBack says in place of the label
    listOpen: Boolean = false, // with [opensList]: the list stands open under the chip, so the arrow points up
    pad: Dp = CHIP_PAD, // its side padding; the calc's Field rows take 8dp beside their 24dp glyphs
    tile: Dp = LocalDenseTokens.current.chipTile, // its drawn height
    onRemove: (() -> Unit)? = null, // a removable chip: a tap anywhere on it takes it away, and a small cross says so
    gap: Dp = 6.dp, // between the label and what stands beside it
) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    PixelSurface(
        modifier.semantics { if (onRemove == null) this.selected = selected; if (spoken != null) contentDescription = spoken }, shape = PixelShapes.c4,
        color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else c.onSurface, border = if (selected && enabled) pick.fill else c.outline,
        shadow = 2.dp, onClick = onRemove ?: onClick, enabled = enabled, pressed = pressed, role = if (onRemove != null) Role.Button else role, tileHeight = tile,
        toggleState = if (role == Role.Checkbox && onRemove == null) androidx.compose.ui.state.ToggleableState(selected) else null, feedback = Feedback.Select,
    ) {
        if (selected && enabled) SelectedNotch(pick.notch)
        // Long labels wrap at spaces and the tile grows (never an ellipsis).
        Row(Modifier.align(Alignment.Center).padding(start = pad, end = if (onRemove != null) 14.dp else pad, top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            val style = MaterialTheme.pokiType.tag.forLabel(label, LocalLabelGroupPixel.current)
            // With its own [spoken] words the chip is described as a whole, so its label must not be read as a second description.
            if (spoken == null) PixelText(label, style = style, maxLines = maxLines) else Text(label, style = style, maxLines = maxLines)
            if (opensList) PixelGlyph(if (listOpen) Glyphs.chevronUp else Glyphs.chevronDown)
            if (onRemove != null) PixelGlyph(Glyphs.clear, Modifier.padding(start = 2.dp))
        }
    }
}

/** The side padding of every chip. */
internal val CHIP_PAD = 12.dp

/**
 * "+N ▾" at the end of a one-row chip line, or an arrow alone: a button that opens the rest, a chip like the others. [picked]: a hidden
 * option is chosen, so it wears the selection ink. [up]: the rest is open and a tap closes it.
 */
@Composable
fun MoreChip(label: String?, up: Boolean, spoken: String, picked: Boolean = false, pad: Dp = CHIP_PAD, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.semantics { contentDescription = spoken }, shape = PixelShapes.c4, color = if (picked) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (picked) pick.content else MaterialTheme.colorScheme.onSurface, border = if (picked) pick.fill else MaterialTheme.colorScheme.outline,
        shadow = 2.dp, onClick = onClick, role = Role.Button, tileHeight = LocalDenseTokens.current.chipTile,
    ) {
        if (picked) SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).padding(horizontal = pad, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (label != null) Text(label, style = MaterialTheme.pokiType.tag, maxLines = 1, softWrap = false)
            PixelGlyph(if (up) Glyphs.chevronUp else Glyphs.chevronDown)
        }
    }
}
