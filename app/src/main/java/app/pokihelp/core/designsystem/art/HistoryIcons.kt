package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.hypot

/**
 * Undo and redo for the team editor (spec 10.3), drawn on the HD 32 grid like [PixelIconsHd.refresh]: blue ramp lit from
 * the top left, ink outline. They keep their own colours, so draw them untinted (alpha only when disabled).
 */
object HistoryIcons {
    /** A left-pointing head on a 6px band that turns down around the right and comes back along the bottom. */
    private val undoMask by lazy {
        val head = listOf(0.0 to 7.5, 11.0 to -1.0, 11.0 to 16.0)
        PixelArt.shape(28, 27) { x, y ->
            (x >= 17 && hypot(x - 17.0, y - 15.5) in 5.5..10.5) || (y in 5..10 && x in 9..17) || (y in 21..26 && x in 6..17) ||
                PixelIconsHd.inPolygon(head, x.toDouble(), y.toDouble())
        }
    }

    private fun art(name: String, mask: List<String>): ImageVector =
        PixelIconsHd.colourise(mask, VoxelIcons.BLUE.h, VoxelIcons.BLUE.m, VoxelIcons.BLUE.l).let { (rows, palette) -> PixelArt.grid("$name-hd", rows, palette) }

    val undo: ImageVector by lazy { art("undo", undoMask) }

    /** The mirror of [undo]; the light still comes from the top left because the mask is mirrored, not the colours. */
    val redo: ImageVector by lazy { art("redo", undoMask.map { it.reversed() }) }
}
