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
 * Best 6 plan glyphs on the HD 32 grid, drawn with [PixelIconsHd.colourise]: lit from the top left, 1px ink outline, strokes at
 * least 3px. They keep their own colours: draw them with `PixelImage(icon, size, desc)` untinted.
 */
object PlanIcons {
    private fun hd(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        PixelIconsHd.colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("plan-$name-hd", rows, palette) }

    private fun seg(x: Int, y: Int, x0: Double, y0: Double, x1: Double, y1: Double): Double {
        val dx = x1 - x0; val dy = y1 - y0
        val t = (((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        return hypot(x - x0 - t * dx, y - y0 - t * dy)
    }

    /** Trick Room: a clock whose hands run backwards: a ring, two hands, and an arrow head turning left on the rim. */
    val trickRoom: ImageVector by lazy {
        val head = listOf(0.0 to 10.0, 11.0 to 10.0, 2.5 to 0.5)
        hd("trick-room", shape(28, 28) { x, y ->
            val r = hypot(x - 13.5, y - 13.5)
            val deg = Math.toDegrees(atan2(y - 13.5, x - 13.5))
            val rim = r in 9.6..13.6 && deg !in -165.0..-125.0
            rim || PixelIconsHd.inPolygon(head, x + 0.5, y + 0.5) || seg(x, y, 13.5, 13.5, 13.5, 7.5) <= 1.6 || seg(x, y, 13.5, 13.5, 18.5, 16.5) <= 1.6
        }, VoxelIcons.PURPLE)
    }

    /** Tailwind: three gusts, the top and bottom ones curling at the end. */
    val tailwind: ImageVector by lazy {
        hd("tailwind", shape(28, 26) { x, y ->
            fun curl(cx: Double, cy: Double, up: Boolean) = hypot(x - cx, y - cy) in 2.2..5.4 && (x >= cx || (if (up) y < cy else y > cy))
            (y in 8..10 && x in 2..17) || curl(17.0, 5.2, up = true) || (y in 13..15 && x in 0..26) || (y in 18..20 && x in 4..19) || curl(19.0, 20.4, up = false) && y >= 18
        }, VoxelIcons.TEAL)
    }

    /** Sun: a disc with eight rays. */
    val sun: ImageVector by lazy {
        hd("sun", shape(28, 28) { x, y ->
            val r = hypot(x - 13.5, y - 13.5)
            r <= 7.2 || (0 until 8).any { i -> val a = i * PI / 4; seg(x, y, 13.5 + 10.8 * cos(a), 13.5 + 10.8 * sin(a), 13.5 + 12.6 * cos(a), 13.5 + 12.6 * sin(a)) <= 1.6 }
        }, VoxelIcons.ORANGE)
    }

    /** Rain: a cloud over three slanted drops. */
    val rain: ImageVector by lazy {
        hd("rain", shape(28, 28) { x, y ->
            val cloud = y <= 15 && (hypot(x - 7.0, y - 10.5) <= 5.6 || hypot(x - 14.5, y - 7.0) <= 7.0 || hypot(x - 21.5, y - 10.5) <= 5.6 || y in 10..15 && x in 6..22)
            cloud || listOf(7, 14, 21).any { seg(x, y, it + 0.5, 20.0, it - 1.5, 25.5) <= 1.6 }
        }, VoxelIcons.BLUE)
    }

    /** Sand: a whirl of sand, wide bands at the top and narrow ones at the foot. */
    val sand: ImageVector by lazy {
        hd("sand", shape(28, 28) { x, y ->
            val band = y / 6
            val half = listOf(13.5, 10.5, 7.0, 4.0, 2.0)[minOf(band, 4)]
            val mid = 13.5 + listOf(0.0, 1.5, -1.0, 1.0, 0.0)[minOf(band, 4)]
            y % 6 <= 3 && abs(x - mid) <= half
        }, VoxelIcons.BROWN)
    }

    /** Snow: a six-armed flake with a short fork on each arm. */
    val snow: ImageVector by lazy {
        hd("snow", shape(28, 28) { x, y ->
            (0 until 6).any { i ->
                val a = -PI / 2 + i * PI / 3
                fun px(r: Double, t: Double) = 13.5 + r * cos(a) + t * sin(a)
                fun py(r: Double, t: Double) = 13.5 + r * sin(a) - t * cos(a)
                seg(x, y, 13.5, 13.5, px(12.4, 0.0), py(12.4, 0.0)) <= 1.5 ||
                    seg(x, y, px(7.0, 0.0), py(7.0, 0.0), px(10.6, 3.8), py(10.6, 3.8)) <= 1.2 || seg(x, y, px(7.0, 0.0), py(7.0, 0.0), px(10.6, -3.8), py(10.6, -3.8)) <= 1.2
            }
        }, VoxelIcons.STEEL)
    }

    /** All-out attack: a sword pointing up to the right, with a guard and a pommel. */
    val attack: ImageVector by lazy {
        hd("attack", shape(28, 28) { x, y ->
            seg(x, y, 10.0, 17.0, 25.0, 2.0) <= 2.6 || seg(x, y, 5.0, 14.0, 13.0, 22.0) <= 1.8 || seg(x, y, 8.0, 19.0, 3.0, 24.0) <= 1.8
        }, VoxelIcons.RED)
    }

    /** Bulky: a shield with a cross of light cut through it. */
    val bulky: ImageVector by lazy {
        hd("bulky", shape(24, 28) { x, y ->
            val half = if (y <= 14) 11.6 else 11.6 * kotlin.math.sqrt(1 - ((y - 14) / 14.0) * ((y - 14) / 14.0))
            abs(x - 11.5) <= half && !(x in 11..12 && y in 4..22) && !(y in 11..12 && x in 4..19)
        }, VoxelIcons.GREEN)
    }

    /** Around a Pokémon: a heart. */
    val around: ImageVector by lazy {
        hd("around", shape(28, 25) { x, y ->
            val u = (x - 13.5) / 11.6; val v = (11.0 - y) / 11.0 + 0.1
            val k = u * u + v * v - 1
            k * k * k - u * u * v * v * v <= 0.0
        }, VoxelIcons.RED)
    }
}
