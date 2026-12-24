package app.pokihelp.feature.teams.history

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.HistoryIcons
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors

/** Gates undo, redo and team history (H14-H15). SP6 sets it to true in its last commit. */
const val HISTORY_READY = true

/** The team page bar's Undo. */
@Composable
/** [tile] is the drawn tile; the tap target stays 48dp. The editor header passes a smaller tile so its row of buttons stays light. */
internal fun UndoButton(canUndo: Boolean, onUndo: () -> Unit, tile: Dp = Dp.Unspecified) = ArtButton(HistoryIcons.undo, "Undo", canUndo, onUndo, tile)

/**
 * [app.pokihelp.core.designsystem.components.PixelIconButton]'s tile for art that keeps its own colours (PixelIcon would
 * tint it flat): 36dp tile in a 48dp target, 24dp glyph at a whole-number scale, 38% alpha and "unavailable" when off.
 */
@Composable
private fun ArtButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, tile: Dp = Dp.Unspecified) {
    val tileSide = if (tile != Dp.Unspecified) tile else LocalDenseTokens.current.iconTile
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.semantics { contentDescription = if (enabled) label else "$label, unavailable" },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.tileFill, contentColor = c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, tileHeight = tileSide, tileWidth = tileSide,
    ) {
        val density = LocalDensity.current
        val artPx = icon.viewportWidth.toInt()
        val side = with(density) { (PixelArt.nearestScale(artPx, Dense.glyphButton.value, density.density) * artPx).toDp() }
        Box(Modifier.align(Alignment.Center)) {
            Image(rememberVectorPainter(icon), null, Modifier.requiredSize(side).alpha(if (enabled) 1f else 0.38f))
        }
    }
}

@Preview(showBackground = true) @Composable private fun UndoLight() = PokiHelpTheme(darkTheme = false) { Surface { UndoButton(true, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun UndoDark() = PokiHelpTheme(darkTheme = true) { Surface { UndoButton(false, {}) } }
