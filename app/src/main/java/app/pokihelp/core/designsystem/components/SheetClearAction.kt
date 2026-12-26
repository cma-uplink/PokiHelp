package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType

/**
 * A picker's "Remove move" / "No item": a small word with a cross in the sheet's title row, never a full-width button of its own.
 * The ink, not red (UI audit A7: red is only for destructive actions; clearing a slot is undone by picking again).
 * Visually one text line; the touch area is still 48 dp tall.
 */
@Composable
fun SheetClearAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}.padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    PixelIcon(PixelIcons.close, null, size = 16.dp, tint = ink) // the red minus keeps its own colour, so the ink cross
    Text(label, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
