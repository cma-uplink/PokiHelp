package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.shape
import app.pokihelp.core.designsystem.art.PixelArt.transpose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 32x32 HD twins of [PixelIcons] (HD spec H2), under the same contract names. Callers keep passing [PixelIcons]; [HdTwins]
 * swaps a twin in where it draws at least as big (spec ruling 1). Utility twins are single colour (black, tinted at the call
 * site) with 3-art-px strokes; the twins of [PixelIcons.coloured] carry their ramp, lit from the top left, and a 1px ink outline.
 */
internal object PixelIconsHd {
    /**
     * Mask (content at most 28x28, strokes at least 4 px) centred on the 32 grid and lit from the top left: a mask pixel is
     * light when the pixel above or to its left is clear, else dark when the pixel below or to its right is clear, else mid.
     * Every clear pixel touching the mask side-on becomes ink, so the glyph reads on any background (spec ruling 6).
     */
    internal fun colourise(mask: List<String>, h: Color, m: Color, l: Color, ink: Color = VoxelIcons.INK): Pair<List<String>, Map<Char, Color>> {
        val n = PixelArt.ICON_GRID
        require(mask.size <= n - 2 && mask[0].length <= n - 2) { "mask must leave room for the outline" }
        val g = PixelArt.centered(mask, n)
        fun on(x: Int, y: Int) = y in 0 until n && x in 0 until n && g[y][x] == '#'
        val rows = List(n) { y ->
            String(CharArray(n) { x ->
                when {
                    on(x, y) -> if (!on(x, y - 1) || !on(x - 1, y)) 'h' else if (!on(x, y + 1) || !on(x + 1, y)) 'l' else 'm'
                    on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1) -> 'k'
                    else -> '.'
                }
            })
        }
        return rows to mapOf('k' to ink, 'h' to h, 'm' to m, 'l' to l)
    }

    private fun c(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid("$name-hd", rows, palette) }

    /** HD utility glyph: single colour on the 32 grid (spec H2 §1). */
    private fun u(name: String, rows: List<String>): ImageVector = PixelArt.icon("$name-hd", rows, PixelArt.ICON_GRID)

    /** HD utility glyph from a 1px skeleton, stroked 3 art px (spec ruling 5). */
    private fun u3(name: String, skeleton: List<String>): ImageVector = u(name, PixelArt.dilate(skeleton, 3))

    /** 1px V, 22 wide and 11 tall with a flat 2px bottom: mirror-exact. */
    private val chevronSkeleton by lazy { shape(22, 11) { x, y -> (x <= 10 && y == x) || (x >= 11 && y == 21 - x) } }

    /** Pixels of a [size] square whose centre distance is in (inner, outer]. */
    private fun ring(size: Int, outer: Double, inner: Double): (Int, Int) -> Boolean {
        val o = (size - 1) / 2.0
        return { x, y -> hypot(x - o, y - o).let { it <= outer && it > inner } }
    }

    /** Even-odd test of the point ([x], [y]) against a closed polygon. */
    private fun inPolygon(pts: List<Pair<Double, Double>>, x: Double, y: Double): Boolean {
        var inside = false
        var j = pts.lastIndex
        for (i in pts.indices) {
            val (xi, yi) = pts[i]; val (xj, yj) = pts[j]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    /** Five-point star filling a [size] square (pixel centres), point up, symmetric about its vertical centre line. */
    private fun starMask(size: Int): (Int, Int) -> Boolean {
        val o = (size - 1) / 2.0
        val outer = size / 2.0
        val inner = outer * 0.5 // tune
        val pts = List(10) { i ->
            val r = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + i * PI / 5
            (o + r * cos(a)) to (o + 0.06 * size + r * sin(a)) // tune: drops the star so its feet reach the bottom
        }
        return { x, y -> inPolygon(pts, x.toDouble(), y.toDouble()) }
    }

    /** Arrow along x on a [w] x [h] box pointing right (both ways when [both]): a [shaft]-px shaft and heads [head] px long. */
    private fun arrow(w: Int, h: Int, shaft: Int, head: Int, both: Boolean = false): (Int, Int) -> Boolean = { x, y ->
        val d = if (both) minOf(x, w - 1 - x) else w - 1 - x // distance from the nearest tip
        abs(y - (h - 1) / 2.0) < if (d >= head) shaft / 2.0 else (d + 1) * h / (2.0 * head)
    }

    val starFilled by lazy { c("star-filled", shape(28, 28, starMask(28)), VoxelIcons.GOLD) }

    /** Gold calculator: dark screen with a readout, a 3x3 block of 4px cream keys (the last one red), ink outline. */
    val calc by lazy {
        val (rows, palette) = colourise(List(28) { "#".repeat(20) }, VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        // Body spans x 6..25, y 2..29 on the 32 grid. Keys: 4px with 2px gaps from (8, 12); each key's bottom row is its shade.
        val detail = rows.mapIndexed { y, row ->
            String(CharArray(32) { x ->
                val kx = x - 8; val ky = y - 12
                when {
                    y in 4..9 && x in 8..23 -> if (y == 7 && x in 16..22) 'w' else 's'
                    kx in 0..15 && ky in 0..15 && kx % 6 < 4 && ky % 6 < 4 -> {
                        val red = kx >= 12 && ky >= 12
                        if (ky % 6 == 3) (if (red) 'R' else 'v') else (if (red) 'r' else 'w')
                    }
                    else -> row[x]
                }
            })
        }
        PixelArt.grid(
            "calc-hd", detail,
            palette + mapOf('s' to Color(0xFF1C2A2A), 'w' to VoxelIcons.CRT, 'v' to VoxelIcons.CRM, 'r' to VoxelIcons.RED.m, 'R' to VoxelIcons.RED.l),
        )
    }

    /** Two blue arrows: the top one points right, the bottom one left, with a 2px gap so each keeps its ink outline. */
    val compare by lazy {
        val a = arrow(28, 12, 4, 10) // tune: head length
        c("compare", shape(28, 26) { x, y -> when { y < 12 -> a(x, y); y >= 14 -> a(27 - x, y - 14); else -> false } }, VoxelIcons.BLUE)
    }

    /** Blue up-and-down arrow. */
    val swap by lazy {
        val a = arrow(28, 14, 4, 9, both = true)
        c("swap", shape(14, 28) { x, y -> a(y, x) }, VoxelIcons.BLUE)
    }

    /** Green clockwise circular arrow: a 4px ring open at the top right, its head at the open end pointing clockwise. */
    val refresh by lazy {
        val o = 14.5 // ring centre (not `c`, which would hide the glyph helper)
        val a = Math.toRadians(-75.0) // tune: where the ring ends
        fun at(r: Double, t: Double = 0.0) = (o + r * cos(a) - t * sin(a)) to (o + r * sin(a) + t * cos(a))
        val head = listOf(at(5.5), at(14.5), at(10.0, 8.0))
        c("refresh", shape(30, 30) { x, y ->
            val deg = Math.toDegrees(atan2(y - o, x - o))
            (hypot(x - o, y - o) in 8.0..12.0 && deg !in -75.0..-15.0) || inPolygon(head, x.toDouble(), y.toDouble())
        }, VoxelIcons.GREEN)
    }

    /** Two purple sheets: a solid front sheet and a 4px frame of the sheet behind, 2px clear between them. */
    val copy by lazy {
        c("copy", shape(26, 28) { x, y ->
            val front = x in 0..17 && y in 8..27
            val back = x in 8..25 && y in 0..19 && (x <= 11 || y <= 3 || x >= 22 || y >= 16)
            front || (back && !(x <= 19 && y >= 6))
        }, VoxelIcons.PURPLE)
    }

    val cross by lazy { c("cross", shape(24, 24) { x, y -> abs(x - y) <= 2 || abs(x + y - 23) <= 2 }, VoxelIcons.RED) }
    val plus by lazy { c("plus", shape(26, 26) { x, y -> x in 10..15 || y in 10..15 }, VoxelIcons.GREEN) }
    val minus by lazy { c("minus", List(6) { "#".repeat(26) }, VoxelIcons.RED) }

    /** Blue disc with a cream "i" (4px dot and stem), ink outline. */
    val info by lazy {
        val disc = ring(28, 13.9, -1.0)
        val (rows, palette) = colourise(shape(28, 28) { x, y -> disc(x, y) }, VoxelIcons.BLUE.h, VoxelIcons.BLUE.m, VoxelIcons.BLUE.l)
        // The disc spans 2..29 (centre 15.5).
        val detail = rows.mapIndexed { y, row -> String(CharArray(32) { x -> if (x in 14..17 && (y in 7..10 || y in 13..24)) 'w' else row[x] }) }
        PixelArt.grid("info-hd", detail, palette + ('w' to VoxelIcons.CRT))
    }

    /** House: pitched roof, two walls, a floor with a 3px door gap and a door frame. */
    val home by lazy {
        u3("home", shape(25, 24) { x, y ->
            val roof = x + y == 12 || x - y == 12
            val walls = (x == 3 || x == 21) && y in 9..23
            val floor = y == 23 && x in 3..21 && x !in 10..14
            val door = ((x == 9 || x == 15) && y in 16..23) || (y == 16 && x in 9..15)
            roof || walls || floor || door
        })
    }

    /** Device: frame, screen and two keys, with 2px clear gaps between them. */
    val dex by lazy {
        u3("dex", shape(21, 26) { x, y ->
            val frame = ((x == 0 || x == 20) && y in 0..25) || ((y == 0 || y == 25) && x in 0..20)
            val screen = ((x == 5 || x == 15) && y in 5..13) || ((y == 5 || y == 13) && x in 5..15)
            val keys = y == 20 && (x in 5..7 || x in 13..15)
            frame || screen || keys
        })
    }

    /** Four hollow squares, 2px apart. */
    val teams by lazy {
        u3("teams", shape(26, 26) { x, y ->
            val cx = x % 15; val cy = y % 15
            cx <= 10 && cy <= 10 && (cx == 0 || cx == 10 || cy == 0 || cy == 10)
        })
    }

    /** Three rising bars on a baseline, 2px clear above the baseline. */
    val meta by lazy {
        u3("meta", shape(25, 25) { x, y ->
            y == 24 || (y <= 19 && ((x in 2..3 && y >= 14) || (x in 10..11 && y >= 7) || x in 18..19))
        })
    }

    /** Magnifier: a 3px lens ring and a 5px handle to the bottom right. */
    val search by lazy {
        val lens = ring(21, 10.4, 7.4) // tune: radii
        u("search", shape(29, 29) { x, y -> lens(x, y) || (x in 16..27 && y in 16..27 && abs(x - y) <= 2) })
    }

    /** Three 3px slider rails, each with a 7x7 knob at a different place. */
    val settings by lazy {
        u("settings", shape(28, 28) { x, y ->
            val knobX = listOf(7, 20, 12)[y / 10]
            y % 10 in 3..5 || (y % 10 in 1..7 && abs(x - knobX) <= 3)
        })
    }

    /** Left arrow: a shaft and two head strokes meeting at the tip. */
    val back by lazy { u3("back", shape(25, 19) { x, y -> y == 9 || x + y == 9 || x - y == -9 }) }

    val chevronDown by lazy { u3("chevron-down", chevronSkeleton) }
    val chevronRight by lazy { u3("chevron-right", transpose(chevronSkeleton)) }
    val chevronUp by lazy { u3("chevron-up", chevronSkeleton.reversed()) }

    /** Every twin by contract name. Tasks 3-5 add the other batches. */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "starFilled" to starFilled, "calc" to calc, "compare" to compare, "swap" to swap, "refresh" to refresh,
            "copy" to copy, "cross" to cross, "plus" to plus, "minus" to minus, "info" to info,
            "home" to home, "dex" to dex, "teams" to teams, "meta" to meta, "search" to search, "settings" to settings,
            "back" to back, "chevronDown" to chevronDown, "chevronRight" to chevronRight, "chevronUp" to chevronUp,
        )
    }
}
