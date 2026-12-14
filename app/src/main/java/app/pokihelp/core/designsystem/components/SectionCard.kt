package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing

/** Section header in Silkscreen 16 (handoff: section headers) on a PixelCard. */
@Composable
fun SectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PixelCard(modifier) {
        if (title != null || trailing != null) {
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (title != null) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (title != null) Row(
                    Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (icon != null) VoxelIcon(icon, null)
                    PixelText(title)
                }
                trailing?.invoke()
            }
        }
        content()
    }
}

@Preview(showBackground = true) @Composable private fun CardLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun CardDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
