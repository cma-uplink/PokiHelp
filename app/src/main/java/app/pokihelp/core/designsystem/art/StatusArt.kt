package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The 2.5D status marks (weak, resists, immune), the flat check, cross and info, and the flat shaded stat arrows. Each mark is
 * drawn from its geometry on every grid (16, 24 and 32), so each tier is its own drawing, never an upscale. A face is lit from
 * the top left and ringed in ink so it reads on every fill, light or dark; a 2.5D mark is also extruded down and to the right
 * into a darker side. The check, cross, info and arrows stay flat, like the other pixel glyphs (spec F5).
 */
internal object StatusArt {
    /** One shape of a mark, back to front. [splitAt]: the face right of this x is a shade darker (a faceted shield). */
    class Layer(
        val mask: (Int, Int) -> Boolean,
        val ramp: VoxelIcons.Ramp,
        val splitAt: Double? = null,
        val detail: (Int, Int) -> Color? = { _, _ -> null },
    )

    /** Greys for the shaded arrows: PixelIcon multiplies them by the caller's tint, so white is the tint itself. */
    val SHADE = VoxelIcons.Ramp(Color.White, Color(0xFFE0E0E0), Color(0xFFB0B0B0))

    /** Side depth in art px: 2 on the 16 and 24 grids, 3 on the 32 grid. */
    fun depth(n: Int) = if (n <= 24) 2 else 3

    private fun Color.times(f: Float) = Color(red * f, green * f, blue * f, alpha)

    /**
     * The face box (inclusive) on an [n] grid: room for the ink ring, the side below and the side's half step right, and on
     * the 32 grid the 1px clear margin of the HD icons.
     */
    class Box(n: Int, d: Int = depth(n)) {
        private val margin = if (n >= 32) 1 else 0
        val x0 = margin + 1
        val y0 = margin + 1
        val x1 = n - 2 - margin - (d + 1) / 2
        val y1 = n - 2 - margin - d
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        val cx = (x0 + x1) / 2.0

        /** A centred bar width of about [even] px that keeps the bar mirror-exact: odd on an odd-width box, even on an even one. */
        fun bar(even: Int) = if (w % 2 == 1) even + 1 else even
    }

    /** The colours of an [n] grid, row by row (null = clear). */
    internal fun paint(n: Int, layers: List<Layer>, d: Int = depth(n)): List<List<Color?>> {
        val b = Box(n, d) // faces stay in the box, so the side and the ink ring always fit
        val top = Array(n) { y -> IntArray(n) { x -> if (x in b.x0..b.x1 && y in b.y0..b.y1) layers.indexOfLast { it.mask(x, y) } else -1 } }
        fun lay(x: Int, y: Int) = if (x in 0 until n && y in 0 until n) top[y][x] else -1
        // A clear pixel up to d steps below (and half a step right of) a face is that face's side.
        val side = Array(n) { y ->
            Array(n) { x -> if (lay(x, y) >= 0) null else (1..d).firstNotNullOfOrNull { s -> lay(x - (s + 1) / 2, y - s).takeIf { it >= 0 }?.let { it to s } } }
        }
        fun body(x: Int, y: Int) = lay(x, y) >= 0 || (x in 0 until n && y in 0 until n && side[y][x] != null)
        return List(n) { y ->
            List(n) { x ->
                val i = lay(x, y)
                val s = if (i < 0) side[y][x] else null
                when {
                    i >= 0 -> face(layers[i], i, x, y, ::lay, flat = d == 0)
                    s != null -> layers[s.first].ramp.l.let { l ->
                        if (s.second == d || !body(x, y + 1) || !body(x - 1, y) || !body(x + 1, y)) l.times(0.62f) else l.times(0.8f)
                    }
                    body(x - 1, y) || body(x + 1, y) || body(x, y - 1) || body(x, y + 1) -> VoxelIcons.INK
                    else -> null
                }
            }
        }
    }

    private fun face(layer: Layer, i: Int, x: Int, y: Int, lay: (Int, Int) -> Int, flat: Boolean): Color {
        // A front shape is parted from the one behind by an ink line.
        if (listOf(lay(x - 1, y), lay(x + 1, y), lay(x, y - 1), lay(x, y + 1)).any { it > i }) return VoxelIcons.INK
        layer.detail(x, y)?.let { return it }
        val above = if (!flat && lay(x, y - 1) == i) layer.detail(x, y - 1) else null // a flat symbol has no lip or shadow
        val r = layer.ramp
        return when {
            above == VoxelIcons.INK -> r.h // the lit lower lip of an engraved symbol
            above != null -> r.l // the shadow under a raised symbol
            lay(x, y - 1) != i || lay(x - 1, y) != i -> r.h
            lay(x + 1, y) != i || lay(x, y + 1) != i -> r.l
            layer.splitAt != null && x > layer.splitAt -> r.m.times(0.86f)
            else -> r.m
        }
    }

    private fun icon(name: String, n: Int, vararg layers: Layer, flat: Boolean = false): ImageVector =
        VoxelArt.fromColours(name + when (n) { 16 -> ""; 24 -> "-mid"; else -> "-hd" }, paint(n, layers.toList(), if (flat) 0 else depth(n)))

    // ---- Geometry (pixel centres on the n grid) ----

    internal fun segDist(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax; val dy = by - ay
        val t = (((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        return hypot(px - ax - t * dx, py - ay - t * dy)
    }

    /** Warning triangle, point up, filling the face box. */
    internal fun triangle(b: Box): (Int, Int) -> Boolean = { x, y ->
        y in b.y0..b.y1 && abs(x - b.cx) <= (y - b.y0 + 1).toDouble() / b.h * b.w / 2 - 0.15
    }

    /** One "!" (or two side by side for ×4, a 1-2px gap apart) with a dot below, mirror-exact on the box. */
    private fun bangs(n: Int, b: Box, count: Int): (Int, Int) -> Boolean {
        val bw = if (count == 1) b.bar(if (n < 32) 2 else 4) else if (n < 32) 2 else 3
        val gap = if (b.w % 2 == 1) 1 else 2
        val centres = if (count == 1) listOf(b.cx) else listOf(b.cx - (bw + gap) / 2.0, b.cx + (bw + gap) / 2.0)
        val top = b.y0 + (b.h * 0.36).roundToInt(); val bottom = b.y0 + (b.h * 0.70).roundToInt()
        val dot = b.y0 + (b.h * 0.80).roundToInt(); val dotH = if (n < 32) 2 else 3
        return { x, y -> centres.any { abs(x - it) < bw / 2.0 } && (y in top..bottom || y in dot until dot + dotH) }
    }

    /**
     * Heater shield: a flat top and two arcs meeting in a point, [scale] of the face box, its centre [dx] right and its top [dy]
     * down. Each side's arc is centred on the other side, so the point is mirror-exact.
     */
    internal fun shield(b: Box, dx: Double = 0.0, dy: Double = 0.0, scale: Double = 1.0): (Int, Int) -> Boolean {
        val c = b.cx + dx
        val w = b.w * 0.86 * scale
        val left = c - w / 2; val right = c + w / 2
        val top = b.y0 - 0.5 + dy; val bottom = top + b.h * scale
        val yc = bottom - 0.866 * w
        return { x, y ->
            y > top && y < bottom && x > left && x < right && (y <= yc || hypot(x - if (x >= c) left else right, y - yc) <= w)
        }
    }

    // ---- The marks ----

    private fun bang(n: Int, count: Int): ImageVector {
        val b = Box(n)
        val mark = bangs(n, b, count)
        return icon(if (count == 1) "warn" else "warn-double", n, Layer(triangle(b), VoxelIcons.GOLD, detail = { x, y -> if (mark(x, y)) VoxelIcons.INK else null }))
    }

    /** Weak: a gold warning triangle with an engraved "!". */
    fun warn(n: Int) = bang(n, 1)

    /** Weak ×4: the triangle with "!!". */
    fun warnDouble(n: Int) = bang(n, 2)

    /** Resists: a faceted blue shield. */
    fun shield(n: Int): ImageVector = Box(n).let { b -> icon("shield", n, Layer(shield(b), VoxelIcons.BLUE, splitAt = b.cx)) }

    /** Resists ×¼: two shields, the second peeking out behind the first at the top right. */
    fun shieldDouble(n: Int): ImageVector {
        val b = Box(n)
        val o = max(2, n / 6).toDouble()
        val scale = (b.h - o) / b.h
        return icon(
            "shield-double", n,
            Layer(shield(b, dx = o / 2, scale = scale), VoxelIcons.BLUE),
            Layer(shield(b, dx = -o / 2, dy = o, scale = scale), VoxelIcons.BLUE, splitAt = b.cx - o / 2),
        )
    }

    /** Immune: a faceted purple shield bearing a cream null sign. */
    fun immune(n: Int): ImageVector {
        val b = Box(n)
        val cy = (b.y0 + (b.y1 - b.y0) * 0.42).roundToInt() + (b.cx % 1.0) // on the same pixel phase as cx, so the ring is round
        val r = b.w * 0.30 - 0.45 // just under a whole radius: no 1px nubs at the ring's four extremes
        val sw = max(1.6, n / 14.0)
        val sign = { x: Int, y: Int ->
            val d = hypot(x - b.cx, y - cy)
            d <= r && (d > r - sw || abs((x - b.cx) + (y - cy)) <= sw * 0.7)
        }
        return icon("immune", n, Layer(shield(b), VoxelIcons.PURPLE, splitAt = b.cx, detail = { x, y -> if (sign(x, y)) VoxelIcons.CRT else null }))
    }

    /** A thick green tick, flat; its stroke ends stay [t] inside the box, so they keep their round ends. */
    fun check(n: Int): ImageVector {
        val b = Box(n, 0)
        val t = max(1.6, n / 9.0)
        fun x(f: Double) = b.x0 + t + f * (b.w - 1 - 2 * t)
        fun y(f: Double) = b.y0 + t + f * (b.h - 1 - 2 * t)
        val ax = x(0.0); val ay = y(0.55)
        val mx = x(0.36); val my = y(1.0)
        val ex = x(1.0); val ey = y(0.0)
        return icon("check", n, Layer({ x, y ->
            segDist(x.toDouble(), y.toDouble(), ax, ay, mx, my) <= t || segDist(x.toDouble(), y.toDouble(), mx, my, ex, ey) <= t
        }, VoxelIcons.GREEN), flat = true)
    }

    /** A thick red X, flat. */
    fun cross(n: Int): ImageVector {
        val b = Box(n, 0)
        val t = max(1.6, n / 9.0)
        val l = b.x0 + t; val r = b.x1 - t; val tp = b.y0 + t; val bt = b.y1 - t
        return icon("cross", n, Layer({ x, y ->
            segDist(x.toDouble(), y.toDouble(), l, tp, r, bt) <= t || segDist(x.toDouble(), y.toDouble(), r, tp, l, bt) <= t
        }, VoxelIcons.RED), flat = true)
    }

    /** A flat blue disc with a cream "i". */
    fun info(n: Int): ImageVector {
        val b = Box(n, 0)
        val cy = (b.y0 + b.y1) / 2.0; val r = b.h / 2.0
        val sw = b.bar(if (n < 32) 2 else 4)
        val dot = b.y0 + b.h * 0.2
        val i = { x: Int, y: Int -> abs(x - b.cx) < sw / 2.0 && (y >= dot && y < dot + sw || y >= b.y0 + b.h * 0.38 && y <= b.y0 + b.h * 0.80) }
        return icon("info", n, Layer({ x, y -> hypot(x - b.cx, y - cy) <= r - 0.3 }, VoxelIcons.BLUE, detail = { x, y -> if (i(x, y)) VoxelIcons.CRT else null }), flat = true)
    }

    /** Solid up arrow: a head half the box tall and 84% of its width over a shaft 36% of its width. */
    internal fun arrowUpMask(b: Box): (Int, Int) -> Boolean {
        val head = (b.h * 0.5).roundToInt()
        val shaft = b.w * 0.36
        return { x, y ->
            y in b.y0..b.y1 && if (y < b.y0 + head) abs(x - b.cx) <= (y - b.y0 + 1).toDouble() / head * b.w * 0.42 - 0.15 else abs(x - b.cx) < shaft / 2 + 0.01
        }
    }

    /** Stat raise mark in flat [SHADE] greys, tinted by callers. */
    fun arrowUp(n: Int): ImageVector = icon("arrow-up", n, Layer(arrowUpMask(Box(n, 0)), SHADE), flat = true)

    /** Stat lower mark: the up arrow's face turned over, flat like it. */
    fun arrowDown(n: Int): ImageVector = Box(n, 0).let { b ->
        val up = arrowUpMask(b)
        icon("arrow-down", n, Layer({ x, y -> up(x, b.y0 + b.y1 - y) }, SHADE), flat = true)
    }

    /** The marks that have a twin on every grid, by contract name. */
    fun all(n: Int): Map<String, ImageVector> = mapOf(
        "check" to check(n), "cross" to cross(n), "info" to info(n), "warn" to warn(n), "shield" to shield(n),
        "warnDouble" to warnDouble(n), "shieldDouble" to shieldDouble(n), "immune" to immune(n),
        "arrowUp" to arrowUp(n), "arrowDown" to arrowDown(n),
    )
}

/**
 * 24-grid twins of the status marks: on the 420dpi phone a 16dp box draws them at 2x where the 16 grid draws at 3x and the
 * 32 grid would shrink to 1x, so the marks keep their size with finer pixels.
 */
internal object PixelIconsMid {
    val all: Map<String, ImageVector> by lazy { StatusArt.all(24) }
}
