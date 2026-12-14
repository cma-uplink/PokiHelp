package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.VoxelIcons

/**
 * Screen section header: optional voxel identity icon, then Silkscreen 16 (the chrome style, clamped at 1.15x); one TalkBack
 * heading; Dense.headerGap below. Wraps at words, never truncates.
 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    Row(
        modifier.semantics(mergeDescendants = true) { heading() }.padding(bottom = Dense.headerGap),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (icon != null) VoxelIcon(icon, null)
        PixelText(text, Modifier.weight(1f, fill = false), maxLines = Int.MAX_VALUE)
    }

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SectionHeaderNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionHeader("Recent and favourites", icon = VoxelIcons.dex) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SectionHeaderDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionHeader("My teams", icon = VoxelIcons.teams) } }
