package app.pokihelp.core.designsystem.art

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bitto's materials, each a ramp of seven tones: 0 line, 1 deep shade, 2 shade, 3 base, 4 light, 5 highlight, 6 glint.
 * Every pixel is one of these colours, so the art stays pixel art however it is posed.
 */
internal enum class Mat(vararg val ramp: Int) {
    Violet(0x22104A, 0x3A1F8C, 0x5032B8, 0x6B4BE0, 0x8B70F6, 0xB7A5FF, 0xF1ECFF),
    Plum(0x1B0D3C, 0x2A1768, 0x3A2288, 0x4C30A8, 0x6446C8, 0x8A70E6, 0xD8CCFF),
    Gold(0x4C2108, 0x8E4A10, 0xC97C12, 0xF3AE1F, 0xFFD045, 0xFFEC9C, 0xFFFDEB),
    Scarf(0x3E0526, 0x6E0A3A, 0x9C1149, 0xC91F56, 0xE8416C, 0xFF8093, 0xFFD0D2),
    Glove(0x40325F, 0x8E82B4, 0xBDB2D8, 0xE0D9EE, 0xF6F2FB, 0xFFFFFF, 0xFFFFFF),
    Steel(0x14102A, 0x262142, 0x39335C, 0x524C7C, 0x7A74A6, 0xADA8D2, 0xE4E1F6),
    Glass(0x090719, 0x0D0B28, 0x13123A, 0x1A1D53, 0x243073, 0x35499E, 0x6C8EE0),
    Glow(0x0A4468, 0x127FA6, 0x22B1DB, 0x58DCFF, 0x9DF1FF, 0xDDFCFF, 0xFFFFFF),
    Gem(0x082A56, 0x0C4F8E, 0x1685C8, 0x38C0F2, 0x86E6FF, 0xD6FAFF, 0xFFFFFF),
    GemGold(0x5A2A06, 0x94500A, 0xD08A10, 0xFFC02E, 0xFFDF70, 0xFFF6C8, 0xFFFFFF),
    GemRed(0x4A0618, 0x860C28, 0xC41C3A, 0xFF4A58, 0xFF8C8C, 0xFFD8D2, 0xFFFFFF),
    GemGrey(0x201D33, 0x3A3654, 0x57527A, 0x7C77A0, 0xA5A1C4, 0xD2CFE4, 0xF2F0FA),
    Blush(0x7A2350, 0xA83468, 0xD9507F, 0xFF7FA6, 0xFFA3BF, 0xFFC9D9, 0xFFFFFF),
}

/** A 2D shape in art units: [d] is the signed distance to its edge, negative inside. [w] x [h] about ([cx], [cy]) is its rough size. */
internal class CelShape(val cx: Float, val cy: Float, val w: Float, val h: Float, val d: (Float, Float) -> Float) {
    /** Turned by [deg], scaled and mirrored about the origin, then moved: a part drawn at (0, 0) lands anywhere. */
    fun at(x: Float, y: Float, deg: Float = 0f, scale: Float = 1f, flip: Boolean = false): CelShape {
        val a = Math.toRadians(deg.toDouble()); val c = cos(a).toFloat(); val s = sin(a).toFloat(); val m = if (flip) -1f else 1f
        val ox = cx * m * scale; val oy = cy * scale
        return CelShape(x + ox * c - oy * s, y + ox * s + oy * c, w * scale, h * scale) { px, py ->
            val dx = px - x; val dy = py - y
            d((dx * c + dy * s) / scale * m, (-dx * s + dy * c) / scale) * scale
        }
    }

    infix fun or(o: CelShape): CelShape {
        val x0 = min(cx - w / 2, o.cx - o.w / 2); val x1 = max(cx + w / 2, o.cx + o.w / 2)
        val y0 = min(cy - h / 2, o.cy - o.h / 2); val y1 = max(cy + h / 2, o.cy + o.h / 2)
        return CelShape((x0 + x1) / 2, (y0 + y1) / 2, x1 - x0, y1 - y0) { x, y -> min(d(x, y), o.d(x, y)) }
    }

    infix fun and(o: CelShape) = CelShape(cx, cy, w, h) { x, y -> max(d(x, y), o.d(x, y)) }
    operator fun minus(o: CelShape) = CelShape(cx, cy, w, h) { x, y -> max(d(x, y), -o.d(x, y)) }
    fun grown(by: Float) = CelShape(cx, cy, w + 2 * by, h + 2 * by) { x, y -> d(x, y) - by }

    companion object {
        /** A box with its corners cut at 45 degrees by [cut], then rounded by [round]: the cartridge shape. */
        fun box(x0: Float, y0: Float, x1: Float, y1: Float, cut: Float = 0f, round: Float = 0f): CelShape {
            if (cut <= 0f) {
                val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
                return CelShape(cx, cy, x1 - x0, y1 - y0) { x, y ->
                    val qx = abs(x - cx) - (x1 - x0) / 2 + round; val qy = abs(y - cy) - (y1 - y0) / 2 + round
                    hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - round
                }
            }
            return poly(x0 + cut, y0, x1 - cut, y0, x1, y0 + cut, x1, y1 - cut, x1 - cut, y1, x0 + cut, y1, x0, y1 - cut, x0, y0 + cut, round = round)
        }

        /** A thick line from one round end to the other, [ra] wide at the start and [rb] at the end. */
        fun limb(xa: Float, ya: Float, xb: Float, yb: Float, ra: Float, rb: Float = ra): CelShape {
            val bx = xb - xa; val by = yb - ya; val l2 = bx * bx + by * by
            return CelShape((xa + xb) / 2, (ya + yb) / 2, abs(bx) + ra + rb, abs(by) + ra + rb) { x, y ->
                val t = if (l2 == 0f) 0f else (((x - xa) * bx + (y - ya) * by) / l2).coerceIn(0f, 1f)
                hypot(x - xa - bx * t, y - ya - by * t) - (ra + (rb - ra) * t)
            }
        }

        fun oval(cx: Float, cy: Float, rx: Float, ry: Float = rx) = CelShape(cx, cy, 2 * rx, 2 * ry) { x, y ->
            val k = hypot((x - cx) / rx, (y - cy) / ry)
            if (k == 0f) -min(rx, ry) else (k - 1f) * hypot(x - cx, y - cy) / k
        }

        /** A polygon from x, y pairs, its corners softened by [round] (the size stays the same). */
        fun poly(vararg p: Float, round: Float = 0f): CelShape {
            val n = p.size / 2
            val xs = FloatArray(n) { p[2 * it] }; val ys = FloatArray(n) { p[2 * it + 1] }
            fun raw(x: Float, y: Float): Float {
                var best = Float.MAX_VALUE; var sign = 1f; var j = n - 1
                for (i in 0 until n) {
                    val ex = xs[j] - xs[i]; val ey = ys[j] - ys[i]; val wx = x - xs[i]; val wy = y - ys[i]
                    val t = ((wx * ex + wy * ey) / (ex * ex + ey * ey)).coerceIn(0f, 1f)
                    val qx = wx - ex * t; val qy = wy - ey * t
                    best = min(best, qx * qx + qy * qy)
                    val a = y >= ys[i]; val b = y < ys[j]; val c = ex * wy > ey * wx
                    if ((a && b && c) || (!a && !b && !c)) sign = -sign
                    j = i
                }
                return sign * sqrt(best)
            }
            val w = xs.max() - xs.min(); val h = ys.max() - ys.min()
            return CelShape((xs.max() + xs.min()) / 2, (ys.max() + ys.min()) / 2, w, h) { x, y ->
                if (round == 0f) raw(x, y) else {
                    // Round by eroding: sample the inset field so corners bend and straight sides stay put.
                    val d = raw(x, y)
                    if (d < -2.5f * round) d else cornerRound(::raw, x, y, d, round)
                }
            }
        }

        private fun cornerRound(raw: (Float, Float) -> Float, x: Float, y: Float, d: Float, r: Float): Float {
            // The nearest point of the inset polygon lies down the gradient; two steps are enough at this size.
            var qx = x; var qy = y
            repeat(3) {
                val v = raw(qx, qy) + r
                if (v <= 0f) return@repeat
                val gx = raw(qx + .25f, qy) - raw(qx - .25f, qy); val gy = raw(qx, qy + .25f) - raw(qx, qy - .25f)
                val l = hypot(gx, gy); if (l < 1e-4f) return@repeat
                qx -= gx / l * v; qy -= gy / l * v
            }
            val travelled = hypot(x - qx, y - qy)
            return if (travelled < 1e-4f) d else max(d, travelled - r)
        }

        /** A star with [points] tips. */
        fun star(cx: Float, cy: Float, r: Float, inner: Float = r * .45f, points: Int = 5): CelShape = poly(
            *FloatArray(points * 4) { i ->
                val k = i / 2; val rr = if (k % 2 == 0) r else inner
                val a = Math.PI * k / points - Math.PI / 2
                (if (i % 2 == 0) cx + rr * cos(a) else cy + rr * sin(a)).toFloat()
            },
        )
    }
}

/**
 * A square pixel canvas that paints [CelShape]s as lit, outlined parts, back to front. Coordinates are always in [UNITS] art
 * units, so the same parts draw the full-size and the small Bitto. One light, from the top left, for everything.
 */
internal class Cel(val size: Int) {
    private val unit = size / UNITS
    private val mat = arrayOfNulls<Mat>(size * size)
    private val tone = IntArray(size * size)
    private val line = BooleanArray(size * size)
    private val fixed = BooleanArray(size * size) // hand-placed pixels the clean-up must not touch
    private val ground = IntArray(size * size)

    /** True on the full-size canvas: draw rivets, seams and other detail that would be noise on the small one. */
    val fine = size >= 80

    private inline fun each(s: CelShape, pad: Float = 1f, f: (i: Int, x: Float, y: Float) -> Unit) {
        val x0 = ((s.cx - s.w / 2 - pad) * unit).toInt().coerceIn(0, size); val x1 = ((s.cx + s.w / 2 + pad) * unit).toInt().plus(1).coerceIn(0, size)
        val y0 = ((s.cy - s.h / 2 - pad) * unit).toInt().coerceIn(0, size); val y1 = ((s.cy + s.h / 2 + pad) * unit).toInt().plus(1).coerceIn(0, size)
        for (y in y0 until y1) for (x in x0 until x1) f(y * size + x, (x + .5f) / unit, (y + .5f) / unit)
    }

    private fun mask(s: CelShape): BooleanArray = BooleanArray(size * size).also { m -> each(s, 2f) { i, x, y -> m[i] = s.d(x, y) < 0f } }

    /** Darkens what is already drawn below and right of [m] by one tone: the part's shadow on the parts behind it. */
    private fun castFrom(m: BooleanArray, dist: Float) {
        val dx = max(1, (dist * .6f * unit).roundToInt()); val dy = max(1, (dist * unit).roundToInt())
        for (y in size - 1 downTo 0) for (x in size - 1 downTo 0) {
            val i = y * size + x
            if (m[i] || line[i] || mat[i] == null || mat[i] == Mat.Glow || x < dx || y < dy) continue
            if (m[i - dx - dy * size]) tone[i] = max(1, tone[i] - 1)
        }
    }

    /**
     * Paints [s] in [m]. The outer [bevel] units curve away from the viewer (a bevel as wide as the part makes a tube or ball),
     * [grad] fades the face from light to dark across it, [lift] moves every tone. [metal] adds the dark band and bounce
     * light of polished metal; [cast] is how far its shadow falls on the parts behind.
     */
    fun paint(
        s: CelShape, m: Mat, bevel: Float = 3f, grad: Float = .55f, lift: Float = 0f, outline: Boolean = true,
        metal: Boolean = false, cast: Float = 2f, tune: ((Float, Float, Float) -> Float)? = null,
    ) {
        val inside = mask(s)
        if (cast > 0f) castFrom(inside, cast)
        each(s, 2f) { i, x, y ->
            if (!inside[i]) return@each
            mat[i] = m; fixed[i] = false
            val px = i % size; val py = i / size
            line[i] = outline && (fine || min(s.w, s.h) * unit >= SMALL_LINE) && (px == 0 || py == 0 || px == size - 1 || py == size - 1 || !inside[i - 1] || !inside[i + 1] || !inside[i - size] || !inside[i + size])
            val e = .6f
            var gx = s.d(x + e, y) - s.d(x - e, y); var gy = s.d(x, y + e) - s.d(x, y - e)
            val l = hypot(gx, gy).coerceAtLeast(1e-3f); gx /= l; gy /= l
            val edge = ((bevel + s.d(x, y)) / bevel).coerceIn(0f, 1f)
            val nz = sqrt(1f - min(.96f, edge * edge))
            val k = sqrt(1f - nz * nz)
            val lit = gx * k * LX + gy * k * LY + nz * LZ
            var t = 3.25f + (lit - LZ) * if (lit > LZ) 6.2f else 2.9f
            t -= ((x - s.cx) / s.w + (y - s.cy) / s.h) * 2f * grad
            if (metal) {
                if (lit in .30f..LZ - .06f) t -= .6f // the dark band
                if (gx * k * .5f + gy * k * .8f > .72f) t += 1.5f // light bounced up from the floor
            }
            t += lift
            if (tune != null) t = tune(x, y, t)
            tone[i] = t.roundToInt().coerceIn(1, 5)
        }
    }

    /** Flat pixels of one tone on top of what is there, without an outline: eyes, stripes, glints. */
    fun decal(s: CelShape, m: Mat, t: Int) = each(s) { i, x, y ->
        if (s.d(x, y) < 0f) { mat[i] = m; tone[i] = t; line[i] = t == 0; fixed[i] = true }
    }

    /**
     * A hand-placed stamp with its top left pixel at ([x], [y]): '0'..'6' are tones of [m], '.' is clear. Around it goes a one-pixel
     * ring of [ring] (lit from the top left) and then a dark line, like a stone in its setting; [glow] lights the parts behind by that many pixels.
     */
    fun stamp(x: Float, y: Float, rows: List<String>, m: Mat, ring: Mat? = null, dark: Boolean = true, glow: Int = 0) {
        val ox = (x * unit).roundToInt(); val oy = (y * unit).roundToInt()
        fun on(px: Int, py: Int) = rows.getOrNull(py)?.getOrNull(px)?.let { it != '.' } ?: false
        fun near(px: Int, py: Int, r: Int): Boolean { for (j in -r..r) for (i in -r..r) if (i * i + j * j <= r * r + 1 && on(px + i, py + j)) return true; return false }
        val w = rows.maxOf { it.length }; val edge = (if (ring != null) 1 else 0) + if (dark) 1 else 0
        for (py in -edge - glow until rows.size + edge + glow) for (px in -edge - glow until w + edge + glow) {
            val i = (oy + py) * size + ox + px
            if (ox + px !in 0 until size || oy + py !in 0 until size) continue
            when {
                on(px, py) -> { mat[i] = m; tone[i] = rows[py][px] - '0'; line[i] = false; fixed[i] = true }
                ring != null && near(px, py, 1) -> { mat[i] = ring; tone[i] = if (near(px + 1, py + 1, 0) || near(px, py + 1, 0) || near(px + 1, py, 0)) 5 else 2; line[i] = false; fixed[i] = true }
                dark && near(px, py, edge) -> { mat[i] = Mat.Plum; tone[i] = 0; line[i] = true; fixed[i] = true }
                glow > 0 && mat[i] != null && !line[i] && near(px, py, edge + glow) -> tone[i] = min(5, tone[i] + 1)
            }
        }
    }

    /** Changes the tone of what is already drawn inside [s] by [by]: shines, seams, glows, soft shadows. [only] limits it to one material. */
    fun shift(s: CelShape, by: Int, only: Mat? = null, cap: Int = 6) = each(s) { i, x, y ->
        if (s.d(x, y) < 0f && mat[i] != null && !line[i] && (only == null || mat[i] == only)) tone[i] = (tone[i] + by).coerceIn(1, maxOf(cap, tone[i]))
    }

    /** Draws only the line of [s] where it borders another material or nothing: joins a part to the ones under it. */
    fun edge(s: CelShape, m: Mat) {
        val inside = mask(s)
        each(s, 2f) { i, _, _ ->
            val px = i % size; val py = i / size
            if (inside[i] && px in 1 until size - 1 && py in 1 until size - 1 && intArrayOf(i - 1, i + 1, i - size, i + size).any { !inside[it] && mat[it] != m }) { line[i] = true }
        }
    }

    /** A cut line in a panel: dark, with a light lip on its lower right side. */
    fun seam(x0: Float, y0: Float, x1: Float, y1: Float, only: Mat? = null) {
        val o = 1f / unit
        shift(CelShape.limb(x0 + o * .7f, y0 + o, x1 + o * .7f, y1 + o, .5f / unit), 1, only)
        shift(CelShape.limb(x0, y0, x1, y1, .52f / unit), -2, only)
    }

    /** The soft shadow under the feet, in two see-through steps, only where nothing is drawn. */
    fun floorShadow(cx: Float, cy: Float, rx: Float, ry: Float) {
        for ((k, a) in listOf(1f to 0x2E, .72f to 0x55)) {
            val s = CelShape.oval(cx, cy, rx * k, ry * k)
            each(s) { i, x, y -> if (s.d(x, y) < 0f) ground[i] = (a shl 24) or INK }
        }
    }

    /** Flips stray single pixels to the tone around them. */
    private fun clean() {
        val old = tone.copyOf()
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            if (mat[i] == null || line[i] || fixed[i]) continue
            val near = intArrayOf(i - 1, i + 1, i - size, i + size).filter { mat[it] == mat[i] && !line[it] && !fixed[it] }
            if (near.size >= 3 && near.none { old[it] == old[i] }) tone[i] = near.map { old[it] }.sorted()[near.size / 2]
        }
    }

    /**
     * ARGB pixels, row by row; 0 is clear. The line around the whole figure is ink, lines inside it take their part's darkest tone.
     * On the small canvas the ink goes round the outside, so thin arms and fingers keep their colour.
     */
    fun argb(): Array<IntArray> {
        clean()
        fun empty(x: Int, y: Int) = x < 0 || y < 0 || x >= size || y >= size || mat[y * size + x] == null
        return Array(size) { y ->
            IntArray(size) { x ->
                val i = y * size + x
                val m = mat[i] ?: return@IntArray if (!fine && (!empty(x - 1, y) || !empty(x + 1, y) || !empty(x, y - 1) || !empty(x, y + 1))) SOLID or INK else ground[i]
                val rim = empty(x - 1, y) || empty(x + 1, y) || empty(x, y - 1) || empty(x, y + 1)
                SOLID or if (!line[i]) m.ramp[tone[i]] else if (!fine) m.ramp[if (rim) tone[i] else 1] else if (rim) INK else m.ramp[0]
            }
        }
    }

    companion object {
        const val UNITS = 96f
        const val INK = 0x160C26
        private const val SOLID = 0xFF shl 24
        private const val SMALL_LINE = 9f // parts thinner than this many pixels get no line of their own on the small canvas
        private const val LX = -.50f
        private const val LY = -.62f
        private const val LZ = .605f
    }
}
