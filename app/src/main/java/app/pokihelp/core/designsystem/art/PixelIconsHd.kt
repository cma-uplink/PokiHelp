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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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
    internal fun inPolygon(pts: List<Pair<Double, Double>>, x: Double, y: Double): Boolean {
        var inside = false
        var j = pts.lastIndex
        for (i in pts.indices) {
            val (xi, yi) = pts[i]; val (xj, yj) = pts[j]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * [art] crossed by a 3px slash along x - y == [off] with 2px of clear on each side (spec ruling 5). The cut keeps only
     * pixels inside a 2x2 block of what is left, so it leaves no 1px slivers.
     */
    private fun slashed(w: Int, h: Int, off: Int, art: (Int, Int) -> Boolean): List<String> {
        fun part(x: Int, y: Int) = x in 0 until w && y in 0 until h && abs(x - y - off) > 3 && art(x, y)
        fun block(x: Int, y: Int) = part(x, y) && part(x + 1, y) && part(x, y + 1) && part(x + 1, y + 1)
        return shape(w, h) { x, y -> abs(x - y - off) <= 1 || (part(x, y) && (block(x, y) || block(x - 1, y) || block(x, y - 1) || block(x - 1, y - 1))) }
    }

    /** Five-point star filling a [size] square (pixel centres), point up, symmetric about its vertical centre line. */
    internal fun starMask(size: Int): (Int, Int) -> Boolean {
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
    private val refreshMask by lazy {
        val o = 14.5 // ring centre (not `c`, which would hide the glyph helper)
        val a = Math.toRadians(-75.0) // tune: where the ring ends
        fun at(r: Double, t: Double = 0.0) = (o + r * cos(a) - t * sin(a)) to (o + r * sin(a) + t * cos(a))
        val head = listOf(at(5.0), at(15.0), at(10.0, 11.0)) // tune: a long head, so it reads as an arrow at 24dp
        shape(30, 30) { x, y ->
            val deg = Math.toDegrees(atan2(y - o, x - o))
            (hypot(x - o, y - o) in 8.0..12.0 && deg !in -75.0..-15.0) || inPolygon(head, x.toDouble(), y.toDouble())
        }
    }
    val refresh by lazy { c("refresh", refreshMask, VoxelIcons.GREEN) }

    /** Blue anticlockwise arrow: the refresh ring mirrored, nothing inside, so it reads at 16dp. */
    val restore by lazy { c("restore", refreshMask.map { it.reversed() }, VoxelIcons.BLUE) }

    /** Two purple sheets: a solid front sheet and a 4px frame of the sheet behind, 2px clear between them. */
    val copy by lazy {
        c("copy", shape(26, 28) { x, y ->
            val front = x in 0..17 && y in 8..27
            val back = x in 8..25 && y in 0..19 && (x <= 11 || y <= 3 || x >= 22 || y >= 16)
            front || (back && !(x <= 19 && y >= 6))
        }, VoxelIcons.PURPLE)
    }

    val cross by lazy { StatusArt.cross(32) }
    val plus by lazy { c("plus", shape(26, 26) { x, y -> x in 10..15 || y in 10..15 }, VoxelIcons.GREEN) }
    val minus by lazy { c("minus", List(6) { "#".repeat(26) }, VoxelIcons.RED) }

    val info by lazy { StatusArt.info(32) }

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

    /** A box open at the top right with an arrow leaving it: the link out of the app (the credit line). */
    val externalLink by lazy {
        u3("externalLink", shape(26, 26) { x, y ->
            val box = (x == 0 && y in 0..25) || (y == 25 && x in 0..22) || (y == 0 && x in 0..9) || (x == 22 && y in 15..25)
            val arrow = x + y == 25 && x >= 12
            val head = (y == 0 && x in 16..25) || (x == 25 && y in 0..9)
            box || arrow || head
        })
    }

    /** Magnifier: a 3px lens ring and a 5px handle to the bottom right. */
    val search by lazy {
        val lens = ring(21, 10.4, 7.4)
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

    val arrowUp by lazy { StatusArt.arrowUp(32) }
    val arrowDown by lazy { StatusArt.arrowDown(32) }

    val star by lazy { u("star", PixelArt.strokeShape(28, 28, 3, starMask(28))) }

    /** Eight 3px rays around a solid core. */
    val physical by lazy {
        u("physical", shape(28, 28) { x, y ->
            val dx = x - 13.5; val dy = y - 13.5; val r = hypot(dx, dy)
            val off = (Math.toDegrees(atan2(dy, dx)) + 360.0) % 45.0 // angle from the nearest ray, every 45 degrees from 0
            r <= 6.0 || (r <= 13.9 && r * sin(Math.toRadians(minOf(off, 45.0 - off))) <= 1.6) // tune: core, ray half-width
        })
    }

    val special by lazy { u("special", shape(28, 28) { x, y -> hypot(x - 13.5, y - 13.5).let { it in 10.5..13.9 || it <= 4.6 } }) }

    val status by lazy {
        u("status", shape(28, 28) { x, y -> hypot(x - 13.5, y - 13.5).let { it in 10.5..13.9 || (it <= 7.0 && x >= 14) } })
    }

    val check by lazy { StatusArt.check(32) }
    val warn by lazy { StatusArt.warn(32) }
    val warnDouble by lazy { StatusArt.warnDouble(32) }

    /** Four-point twinkle with 2px points. */
    val sparkle by lazy {
        u("sparkle", shape(28, 28) { x, y ->
            val s = sqrt(abs(x - 13.5)) + sqrt(abs(y - 13.5))
            s <= 3.8 || (s <= 4.2 && (x in 13..14 || y in 13..14)) // tune: body and point length
        })
    }

    /** The shiny toggle's twinkle: a 2px outline (3 would fill it), and the same shape filled. */
    val twinkle by lazy { u("twinkle", PixelArt.strokeShape(28, 28, 2, PixelArt.twinkle(13.5))) }
    val twinkleFilled by lazy { u("twinkle-filled", shape(28, 28, PixelArt.twinkle(13.5))) }

    val bolt by lazy {
        val pts = listOf(16.0 to 0.0, 4.0 to 15.0, 12.0 to 15.0, 8.0 to 27.0, 24.0 to 11.0, 15.5 to 11.0, 21.0 to 0.0) // tune
        u("bolt", shape(28, 28) { x, y -> inPolygon(pts, x.toDouble(), y.toDouble()) })
    }

    /** Flame: tapered top leaning left, round base, a lick on the right (as on the small flame) and an inner pointed tongue. */
    val flame by lazy {
        u("flame", shape(24, 28) { x, y ->
            val t = (y + 0.5) / 28.0 // 0 at the tip, 1 at the base
            val k = 0.68 // tune: where the flame is widest
            val half = if (t <= k) 10.5 * (t / k).pow(0.8) else 10.5 * sqrt(1 - ((t - k) / (1 - k)).pow(2)) // convex flanks, round base
            val cx = 11.5 - 4.0 * (1 - minOf(t / k, 1.0)).pow(2) // tune: tip lean
            val lt = (y - 6.5) / 9.0 // the lick: a point at (20.5, 7) widening into the right flank
            val lick = lt > 0 && lt <= 1 && abs(x - (20.5 - 2.0 * lt)) <= 2.4 * lt
            val tt = (y - 12.0) / 11.5 // the tongue: pointed at the top, round at the bottom
            val tongue = tt > 0 && tt <= 1 && abs(x - 10.5 - tt) <= 3.2 * sin(PI * tt.pow(1.6)) // tune: tongue size
            (abs(x - cx) <= half || lick) && !tongue
        })
    }

    val shield by lazy { StatusArt.shield(32) }
    val shieldDouble by lazy { StatusArt.shieldDouble(32) }
    val immune by lazy { StatusArt.immune(32) }

    /** Box with a lid and a ribbon that runs up into the knot of a two-loop bow. */
    val gift by lazy {
        u("gift", shape(28, 28) { x, y ->
            val lid = y in 8..12
            val box = y in 13..27 && x in 2..25 && (x <= 4 || x >= 23 || y >= 25)
            val ribbon = x in 12..15 && y >= 3
            val bow = y <= 7 && hypot(abs(x - 13.5) - 5.5, y - 4.0) in 1.5..4.5 // tune: loops
            lid || box || ribbon || bow
        })
    }

    val download by lazy {
        u3("download", shape(25, 25) { x, y ->
            (x == 12 && y in 0..15) || (x in 4..12 && y == x + 4) || (x in 12..20 && y == 28 - x) ||
                (y == 24) || ((x == 0 || x == 24) && y in 18..24)
        })
    }

    /** Eye outline and pupil, slashed corner to corner. */
    val eyeOff by lazy {
        val outline = PixelArt.strokeShape(28, 28, 3) { x, y -> abs(y - 13.5) <= 11.0 * (1 - ((x - 13.5) / 14.0).pow(2)) } // tune
        u("eye-off", slashed(28, 28, 0) { x, y -> outline[y][x] == '#' || hypot(x - 13.5, y - 13.5) <= 5.5 })
    }

    /** Head ring over a shoulders arc closed by a flat base. */
    val user by lazy {
        u("user", shape(26, 28) { x, y ->
            val head = hypot(x - 12.5, y - 7.5) in 4.0..7.4
            val outer = hypot((x - 12.5) / 12.5, (y - 26.5) / 9.5) <= 1.0
            val inner = hypot((x - 12.5) / 9.5, (y - 26.5) / 6.5) <= 1.0
            head || (y >= 17 && outer && (!inner || y >= 25)) // tune: shoulder weight
        })
    }

    val news by lazy {
        u("news", shape(28, 26) { x, y ->
            val frame = x <= 2 || x >= 25 || y <= 2 || y >= 23
            val headline = y in 6..8 && x in 6..21
            val lines = (y in 12..13 || y in 17..18) && (x in 6..12 || x in 15..21)
            frame || headline || lines
        })
    }

    /** Solid cup with a loop handle on each side below the rim, a stem and a two-step base. */
    val trophy by lazy {
        u("trophy", shape(28, 28) { x, y ->
            val cx = abs(x - 13.5)
            val cup = y in 0..15 && cx <= 8.5 * sqrt(1 - (maxOf(0, y - 9) / 6.5).pow(2)) // round bowl below the handles
            fun inEar(a: Double, b: Double) = ((cx - 8.5) / a).pow(2) + ((y - 6.0) / b).pow(2) <= 1 // half-ellipse off the bowl side
            val handles = cx > 8.5 && inEar(5.4, 5.0) && !inEar(3.2, 2.6) // tune: loop and hole
            val stem = y in 15..21 && cx <= 1.5
            val base = y in 22..27 && cx <= (if (y < 24) 5.5 else 7.5)
            cup || handles || stem || base
        })
    }

    /** Cloud outline (a small bump on the left, a big one on the right, a round-ended base), slashed. */
    val cloudOff by lazy {
        fun cloud(x: Int, y: Int): Boolean {
            val base = abs(y - 17) <= 5 && (x in 5..22 || hypot(x - 5.0, y - 17.0) <= 5.4 || hypot(x - 22.0, y - 17.0) <= 5.4)
            return base || hypot(x - 17.5, y - 10.5) <= 8.5 || hypot(x - 7.5, y - 13.0) <= 6.0 // tune: bumps
        }
        val outline = PixelArt.strokeShape(28, 24, 3, ::cloud)
        u("cloud-off", slashed(28, 24, 2) { x, y -> outline[y][x] == '#' })
    }

    val calendar by lazy {
        u("calendar", shape(28, 27) { x, y ->
            val frame = (y >= 3 && (x <= 2 || x >= 25)) || y in 3..8 || y >= 24
            val rings = y in 0..4 && (x in 6..8 || x in 19..21)
            val days = x in 5..22 && (x - 5) % 7 < 4 && y in 11..21 && (y - 11) % 7 < 4
            frame || rings || days
        })
    }

    val card by lazy {
        u("card", shape(28, 22) { x, y ->
            val frame = x <= 2 || x >= 25 || y <= 2 || y >= 19
            val photo = x in 6..12 && y in 6..15
            val lines = (x in 16..21 && (y in 6..7 || y in 10..11)) || (x in 16..19 && y in 14..15)
            frame || photo || lines
        })
    }

    val clock by lazy {
        u("clock", shape(28, 28) { x, y ->
            hypot(x - 13.5, y - 13.5) in 10.5..13.9 || (x in 13..14 && y in 6..14) || (y in 13..14 && x in 13..20)
        })
    }

    /** Expand: four corner arrows pointing out, an L at each corner and a shaft in from it, stroked 3. */
    val expand by lazy {
        u3("expand", shape(26, 26) { x, y ->
            val a = minOf(x, 25 - x); val b = minOf(y, 25 - y)
            (a == 0 && b <= 7) || (b == 0 && a <= 7) || (a == b && a <= 9)
        })
    }

    val bars by lazy { u("bars", shape(28, 25) { x, y -> y % 7 < 4 && x < listOf(28, 21, 14, 7)[y / 7] }) }

    /** The bell: a 3px wall widening to the rim, a solid crown, the knob on top and the clapper below. */
    val bell by lazy {
        u("bell", shape(28, 28) { x, y ->
            val half = if (y in 4..19) listOf(3, 5, 6, 7, 7, 8, 8, 8, 8, 8, 9, 9, 10, 10, 11, 12)[y - 4] else 0
            val d = abs(x - 13.5)
            val wall = y in 4..19 && d <= half + 0.5 && (y <= 6 || d > half - 2.5)
            val knob = y in 1..3 && x in 12..15
            val rim = y in 20..22
            val clapper = y in 24..26 && x in 11..16
            wall || knob || rim || clapper
        })
    }

    /** Every twin by contract name: one for each of the [PixelIcons]. */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "starFilled" to starFilled, "calc" to calc, "compare" to compare, "swap" to swap, "refresh" to refresh, "restore" to restore,
            "copy" to copy, "cross" to cross, "plus" to plus, "minus" to minus, "info" to info,
            "home" to home, "dex" to dex, "teams" to teams, "meta" to meta, "search" to search, "externalLink" to externalLink, "settings" to settings,
            "back" to back, "chevronDown" to chevronDown, "chevronRight" to chevronRight, "chevronUp" to chevronUp, "arrowUp" to arrowUp, "arrowDown" to arrowDown,
            "star" to star, "physical" to physical, "special" to special, "status" to status, "check" to check,
            "warn" to warn, "sparkle" to sparkle, "bolt" to bolt, "flame" to flame, "shield" to shield,
            "gift" to gift, "download" to download, "eyeOff" to eyeOff, "user" to user, "news" to news, "trophy" to trophy,
            "cloudOff" to cloudOff, "calendar" to calendar, "card" to card, "clock" to clock, "bars" to bars, "bell" to bell,
            "warnDouble" to warnDouble, "shieldDouble" to shieldDouble, "immune" to immune, "expand" to expand, "twinkle" to twinkle, "twinkleFilled" to twinkleFilled,
        )
    }
}
