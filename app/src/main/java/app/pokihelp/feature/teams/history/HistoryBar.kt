package app.pokihelp.feature.teams.history

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.HistoryIcons
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface

/** Gates undo, redo and team history (H14-H15). SP6 sets it to true in its last commit. */
const val HISTORY_READY = false

/** H14, the editor header: Undo and Redo icon buttons and a "History" button (clock + word), on their own line. */
@Composable
fun EditorHistoryBar(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, onHistory: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        ArtButton(HistoryIcons.undo, "Undo", canUndo, onUndo)
        ArtButton(HistoryIcons.redo, "Redo", canRedo, onRedo)
        PixelButton("History", onHistory, style = PixelButtonStyle.Secondary, icon = PixelIcons.clock)
    }
}

/**
 * [app.pokihelp.core.designsystem.components.PixelIconButton]'s tile for art that keeps its own colours (PixelIcon would
 * tint it flat): 36dp tile in a 48dp target, 24dp glyph at a whole-number scale, 38% alpha and "unavailable" when off.
 */
@Composable
private fun ArtButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.semantics { contentDescription = if (enabled) label else "$label, unavailable" },
        shape = PixelShapes.c4, color = c.surfaceContainerLowest, contentColor = c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, tileHeight = Dense.iconTile, tileWidth = Dense.iconTile,
    ) {
        val density = LocalDensity.current
        val artPx = icon.viewportWidth.toInt()
        val side = with(density) { (PixelArt.nearestScale(artPx, Dense.glyphButton.value, density.density) * artPx).toDp() }
        Box(Modifier.align(Alignment.Center)) {
            Image(rememberVectorPainter(icon), null, Modifier.requiredSize(side).alpha(if (enabled) 1f else 0.38f))
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun HistoryBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { EditorHistoryBar(true, false, {}, {}, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun HistoryBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { EditorHistoryBar(false, true, {}, {}, {}) } }
