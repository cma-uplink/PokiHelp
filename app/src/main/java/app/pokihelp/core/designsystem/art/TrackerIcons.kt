package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.shape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Battle tracker log-bar glyphs on the HD 32 grid, drawn with [PixelIconsHd.colourise]: lit from the top left, 1px ink outline,
 * strokes at least 4px. They keep their own colours: draw them with `PixelImage(icon, size, desc)` untinted.
 */
object TrackerIcons {
    private fun hd(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        PixelIconsHd.colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("tracker-$name-hd", rows, palette) }

    /** A star of [points] spikes in a [size] square, inner radius [inner] of the outer. */
    private fun burst(size: Int, points: Int, inner: Double): (Int, Int) -> Boolean {
        val o = (size - 1) / 2.0
        val pts = List(points * 2) { i ->
            val r = if (i % 2 == 0) size / 2.0 else size / 2.0 * inner
            val a = -PI / 2 + i * PI / points
            (o + r * cos(a)) to (o + r * sin(a))
        }
        return { x, y -> PixelIconsHd.inPolygon(pts, x + 0.5, y + 0.5) }
    }

    /** Move: an eight-spike impact burst. */
    val move: ImageVector by lazy { hd("move", shape(28, 28, burst(28, 8, 0.55)), VoxelIcons.RED) }

    /** Item: a round flask with a neck and a cork. */
    val item: ImageVector by lazy {
        hd("item", shape(22, 28) { x, y -> hypot(x - 10.5, y - 17.5) <= 10.2 || (x in 7..14 && y in 3..9) || (x in 5..16 && y in 0..2) }, VoxelIcons.PURPLE)
    }

    /** Ability: a four-point sparkle. */
    val ability: ImageVector by lazy { hd("ability", shape(28, 28, burst(28, 4, 0.32)), VoxelIcons.GOLD) }

    /** Fainted: a thick X. */
    val fainted: ImageVector by lazy { hd("fainted", shape(24, 24) { x, y -> abs(x - y) <= 2 || abs(x + y - 23) <= 2 }, VoxelIcons.STEEL) }

    /** Next turn: an arrow pointing right into a bar. */
    val nextTurn: ImageVector by lazy {
        hd("next-turn", shape(28, 22) { x, y ->
            val d = 21 - x // distance from the arrow tip
            val arrow = x <= 21 && abs(y - 10.5) < if (d >= 10) 2.5 else (d + 1) * 11.0 / 10.0
            arrow || x in 24..27
        }, VoxelIcons.GREEN)
    }

    /** Undo: an arc turning back to the left with its head at the left end. */
    val undo: ImageVector by lazy {
        val o = 15.0
        val head = listOf(1.0 to 10.0, 13.0 to 10.0, 7.0 to 20.0)
        hd("undo", shape(30, 26) { x, y ->
            val deg = Math.toDegrees(atan2(y - o, x - o))
            (hypot(x - o, y - o) in 8.0..12.0 && deg in -180.0..30.0 && x >= 4) || PixelIconsHd.inPolygon(head, x + 0.5, y + 0.5)
        }, VoxelIcons.ORANGE)
    }
}
