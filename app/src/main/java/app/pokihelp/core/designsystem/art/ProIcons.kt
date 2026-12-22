package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.shape
import kotlin.math.abs
import kotlin.math.pow

/**
 * Pro usage marks (trend up, trend down, new) on the HD 32 grid (spec 4.1), drawn with [PixelIconsHd.colourise]: lit from the top
 * left, 1px ink outline. The tools' own icons are voxels in [VoxelIcons] (spec F5).
 * Lines inside a glyph are 1px cuts, which the outline pass fills with ink. They keep their own colours: draw them untinted.
 */
object ProIcons {
    private fun hd(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        PixelIconsHd.colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("pro-$name-hd", rows, palette) }

    /** A thick stroke rising to the top right with an arrow head. */
    private val trendMask by lazy {
        val head = listOf(11.0 to 1.0, 27.0 to 1.0, 27.0 to 17.0)
        shape(28, 28) { x, y -> (abs(x + y - 27) <= 3 && x in 0..18) || PixelIconsHd.inPolygon(head, x + 0.5, y + 0.5) }
    }

    /** Usage up: a green arrow rising to the right. */
    val trendUp: ImageVector by lazy { hd("trend-up", trendMask, VoxelIcons.GREEN) }

    /** Usage down: the up arrow mirrored top to bottom (the mask, so the light still comes from the top left). */
    val trendDown: ImageVector by lazy { hd("trend-down", trendMask.reversed(), VoxelIcons.RED) }

    /** New in the data: a four-point sparkle. */
    val newMark: ImageVector by lazy {
        val r = 13.5.pow(0.75)
        hd("new", shape(28, 28) { x, y -> abs(x - 13.5).pow(0.75) + abs(y - 13.5).pow(0.75) <= r }, VoxelIcons.GOLD)
    }
}
