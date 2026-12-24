package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.CardHeader
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** Spec 2: saved calcs (deletable, with Undo) and recent calcs. Tapping a row opens it on the Damage tab. */
@Composable
internal fun SavedTab(
    saved: List<SavedCalcRow>, history: List<SavedCalcRow>, onOpen: (SavedCalcRow) -> Unit, onDelete: (SavedCalcRow) -> Unit,
    onClearHistory: () -> Unit, modifier: Modifier = Modifier,
) {
    // Item 13: not a lazy list, so a deleted (or restored) row is keyed and the card steps to its new height.
    val motion = rememberItemMotion()
    val grows = if (motion.size == null) Modifier else Modifier.animateContentSize(motion.size)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        PixelCard(grows) {
            CardHeader("Saved")
            if (saved.isEmpty()) Hint("Tap Save on the Damage tab to keep a calc here.")
            saved.forEachIndexed { i, row -> key(row.id) {
                if (i > 0) PixelDivider()
                SavedRow(row, onOpen) {
                    // A 48dp target; the cross reads as delete by its error colour and its spoken label.
                    Box(
                        Modifier.size(48.dp).pixelClickable(role = Role.Button) { onDelete(row) }.semantics { contentDescription = "Delete saved calc ${row.title}" },
                        contentAlignment = Alignment.Center,
                    ) { PixelIcon(PixelIcons.cross, null, tint = MaterialTheme.colorScheme.error) }
                }
            } }
        }
        PixelCard(grows) {
            CardHeader("Recent") {
                if (history.isNotEmpty()) PixelButton("Clear", onClearHistory, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Clear recent calcs")
            }
            if (history.isEmpty()) Hint("Calcs you finish on the Damage tab appear here.")
            history.forEachIndexed { i, row -> key(row.id) {
                if (i > 0) PixelDivider()
                SavedRow(row, onOpen, trailing = null)
            } }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SavedRow(row: SavedCalcRow, onOpen: (SavedCalcRow) -> Unit, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = (if (LocalProMode.current) LocalDenseTokens.current.spriteRowMin else 64.dp)).pixelClickable(role = Role.Button, onClickLabel = "Open on the Damage tab") { onOpen(row) }
                .padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SpriteSlot(row.spriteId, row.type, 40.dp, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(breakAfterHyphen(row.title), Modifier.realName(row.title), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
                Text(row.subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}
