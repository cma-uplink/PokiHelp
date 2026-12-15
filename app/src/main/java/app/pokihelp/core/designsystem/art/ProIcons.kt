package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.shape
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Pro tools glyphs on the HD 32 grid (spec 4.1), drawn with [PixelIconsHd.colourise]: lit from the top left, 1px ink outline.
 * Lines inside a glyph are 1px cuts, which the outline pass fills with ink. They keep their own colours: draw them untinted.
 */
object ProIcons {
    private fun hd(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        PixelIconsHd.colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("pro-$name-hd", rows, palette) }

    private fun dist(x: Int, y: Int, c: Double) = hypot(x - c, y - c)

    /** Battle tracker: a clipboard with a clip on top and three ruled lines. */
    val tracker: ImageVector by lazy {
        hd("tracker", shape(22, 28) { x, y ->
            val clip = x in 7..14 && y in 0..5
            val board = y >= 4 && !(y in listOf(11, 16, 21) && x in 5..16) && !(y == 6 && x in 7..14)
            clip || board
        }, VoxelIcons.ORANGE)
    }

    /** Replay review: a play triangle inside a 4px ring. */
    val replay: ImageVector by lazy {
        val play = listOf(10.0 to 7.5, 10.0 to 20.5, 21.0 to 14.0)
        hd("replay", shape(28, 28) { x, y -> dist(x, y, 13.5) in 9.5..13.6 || PixelIconsHd.inPolygon(play, x.toDouble(), y.toDouble()) }, VoxelIcons.BLUE)
    }

    /** Team sheet: a page with a folded top-right corner and three lines. */
    val sheet: ImageVector by lazy {
        hd("sheet", shape(22, 28) { x, y -> x - y < 14 && !(y in listOf(12, 17, 22) && x in 4..17) && !(x == 13 && y <= 8) && !(y == 8 && x >= 13) }, VoxelIcons.CREAM)
    }

    /** Match log: three logged rows, each a square bullet and a bar. */
    val matchLog: ImageVector by lazy {
        hd("match-log", shape(26, 24) { x, y -> (y % 9) <= 5 && (x <= 5 || x >= 8) }, VoxelIcons.INDIGO)
    }

    /** Pro drills: a dumbbell, outer and inner plates on a bar. */
    val drill: ImageVector by lazy {
        hd("drill", shape(28, 20) { x, y ->
            (x <= 5 || x >= 22) || ((x in 6..9 || x in 18..21) && y in 3..16) || (y in 7..12)
        }, VoxelIcons.PURPLE)
    }

    /** Season goals: a cup with two handles on a stem, base and plinth. */
    val trophy: ImageVector by lazy {
        hd("trophy", shape(26, 28) { x, y ->
            val cup = y in 0..13 && x in (5 + y / 4)..(20 - y / 4)
            val handle = y in 1..11 && (hypot(x - 5.0, y - 6.0) in 2.5..5.6 && x < 5 || hypot(x - 20.0, y - 6.0) in 2.5..5.6 && x > 20)
            cup || handle || (x in 11..14 && y in 14..19) || (x in 7..18 && y in 20..23) || (x in 4..21 && y >= 24)
        }, VoxelIcons.GOLD)
    }

    /** Spread optimizer: three slider tracks, each with a knob at a different height. */
    val optimize: ImageVector by lazy {
        hd("optimize", shape(28, 26) { x, y ->
            (x in 3..4 || x in 13..14 || x in 23..24) || (x in 0..7 && y in 15..20) || (x in 10..17 && y in 4..9) || (x in 20..27 && y in 12..17)
        }, VoxelIcons.TEAL)
    }

    /** Vs the meta: a bullseye, a 4px ring around a solid centre. */
    val target: ImageVector by lazy {
        hd("target", shape(28, 28) { x, y -> dist(x, y, 13.5).let { it in 9.5..13.6 || it <= 5.6 } }, VoxelIcons.RED)
    }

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
