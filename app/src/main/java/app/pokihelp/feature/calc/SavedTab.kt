package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** Spec 2: saved calcs (deletable, with Undo) and recent calcs. Tapping a row opens it on the Damage tab. */
@Composable
internal fun SavedTab(
    saved: List<SavedCalcRow>, history: List<SavedCalcRow>, onOpen: (SavedCalcRow) -> Unit, onDelete: (SavedCalcRow) -> Unit,
    onClearHistory: () -> Unit, modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionCard("Saved", icon = VoxelIcons.data) {
            if (saved.isEmpty()) Hint("Tap Save on the Damage tab to keep a calc here.")
            saved.forEach { row -> SavedRow(row, onOpen) { PixelIconButton(PixelIcons.cross, "Delete saved calc ${row.title}", { onDelete(row) }) } }
        }
        SectionCard(
            "Recent", icon = VoxelIcons.calc,
            trailing = if (history.isEmpty()) null else ({ PixelButton("Clear recent", onClearHistory, style = PixelButtonStyle.Secondary) }),
        ) {
            if (history.isEmpty()) Hint("Calcs you finish on the Damage tab appear here.")
            history.forEach { row -> SavedRow(row, onOpen, trailing = null) }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SavedRow(row: SavedCalcRow, onOpen: (SavedCalcRow) -> Unit, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open on the Damage tab") { onOpen(row) }.padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(breakAfterHyphen(row.title), Modifier.realName(row.title), style = MaterialTheme.typography.bodyLarge)
            Text(row.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}
