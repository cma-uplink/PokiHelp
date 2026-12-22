package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiExtendedColors
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ButtonColors
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.buttonColors
import app.pokihelp.core.designsystem.components.buttonIconSize
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** Compare off is a plain secondary button; on it is the teal "set value" tile (Q33 b), never gold. */
internal fun compareLook(comparing: Boolean, scheme: ColorScheme, ext: PokiExtendedColors): ButtonColors =
    if (comparing) ButtonColors(ext.value, ext.cardFill, scheme.outline) else buttonColors(PixelButtonStyle.Secondary, true, scheme, ext)

/** The actions that wear the gold fill: only Save, and only while the calc is not saved yet. */
internal fun goldActions(comparing: Boolean, saved: Boolean): Set<String> = buildSet {
    if (!saved) add("Save")
    if (comparing) remove("Compare") // on it is the teal tile, off the secondary one: Compare is never gold
}

/** Compare, Save and Share on one row; at most one of them is ever gold. */
@Composable
internal fun CalcActionRow(state: CalcUiState, actions: CalcActions, saved: List<SavedCalcRow>, modifier: Modifier = Modifier) {
    val comparing = state.inputs.compare != null
    val savedNow = isSaved(saved, state.inputs)
    val label = "Compare"
    val look = compareLook(comparing, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    val icon = if (comparing) PixelIcons.check else PixelIcons.compare
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // The Compare tile is built like PixelButton's: same shape, tile height and label rules, but its own colours.
        PixelSurface(
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).semantics { selected = comparing },
            shape = PixelShapes.c4, color = look.fill, contentColor = look.ink, border = look.border, shadow = 2.dp,
            onClick = actions::onCompare, tileHeight = LocalDenseTokens.current.buttonTile,
        ) {
            Row(
                Modifier.align(Alignment.Center).padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(icon, null, size = buttonIconSize(icon))
                PixelText(label, style = MaterialTheme.pokiType.label.forLabel(label), maxLines = Int.MAX_VALUE)
            }
        }
        // A lasting sign that this calc is saved: "Saved" with a filled star until an input changes.
        val gold = "Save" in goldActions(comparing, savedNow)
        PixelButton(
            if (savedNow) "Saved" else "Save", actions::onSave, Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).semantics { selected = savedNow },
            style = if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
            icon = if (savedNow) PixelIcons.starFilled else PixelIcons.star,
        )
        ShareCalcButton(actions)
    }
}
