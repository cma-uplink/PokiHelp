package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.shape

/** My Pokémon art on the HD 32 grid (lit top left, ink outline), drawn with [PixelIconsHd.colourise]. */
object CollectionIcons {
    private const val SIDE = 24

    private fun hd(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        PixelIconsHd.colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("$name-hd", rows, palette) }

    /** An empty tick box: a 4px steel frame. */
    val box: ImageVector by lazy {
        hd("collection-box", shape(SIDE, SIDE) { x, y -> x < 4 || y < 4 || x >= SIDE - 4 || y >= SIDE - 4 }, VoxelIcons.STEEL)
    }

    /** A ticked box: a gold block with a check cut out of it, so the cut edges draw the check in ink. */
    val boxChecked: ImageVector by lazy {
        hd("collection-box-checked", shape(SIDE, SIDE) { x, y -> !inCheck(x, y) }, VoxelIcons.GOLD)
    }

    /** A 3px check: the short arm falls from (5,11) to (10,16), the long arm rises from there to (19,7). */
    private fun inCheck(x: Int, y: Int): Boolean {
        val short = x in 5..10 && y - x in 6..8
        val long = x in 10..19 && x + y in 25..27
        return short || long
    }
}
