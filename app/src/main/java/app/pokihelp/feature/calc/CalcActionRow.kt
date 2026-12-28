package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle

/** Save and Compare share the line (C1). Save is the tab's one gold button until this calc is saved; Compare is never gold. */
@Composable
internal fun CalcActionRow(state: CalcUiState, actions: CalcActions, saved: List<SavedCalcRow>, modifier: Modifier = Modifier) {
    val savedNow = isSaved(saved, state.inputs)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // A lasting sign that this calc is saved: "Saved" with a filled star until an input changes.
        PixelButton(
            if (savedNow) "Saved" else "Save", actions::onSave, Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).semantics { selected = savedNow },
            style = if (savedNow) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, icon = if (savedNow) PixelIcons.starFilled else PixelIcons.star,
        )
        PixelButton(
            "Compare", actions::onCompare, Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp), style = PixelButtonStyle.Secondary, icon = PixelIcons.compare,
        )
    }
}
