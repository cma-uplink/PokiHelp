package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The parts Bitto is built from (spec section 2). Poses, faces, outfits and movement reuse them with other numbers. */
internal enum class HandPose { Rest, Hip, Fist, ThumbUp, Open, Point }
internal enum class FacePose { Calm, Happy, Wink, Determined, Cheer, Look, Ponder, Worried, Asleep, Error, Dim }

/** A box seen a little from above and from the left: a bright top, a dark right side, then the front face. */
internal fun Cel.block(x0: Float, y0: Float, x1: Float, y1: Float, cut: Float, deepX: Float, deepY: Float, m: Mat, bevel: Float = 3f, round: Float = 1.2f) {
    val front = box(x0, y0, x1, y1, cut, round)
    // The hull of the front and the back outline, so the silhouette is one clean shape.
    val hull = poly(
        x0 + cut, y0, x0 + cut + deepX, y0 - deepY, x1 - cut + deepX, y0 - deepY, x1 + deepX, y0 + cut - deepY, x1 + deepX, y1 - cut - deepY,
        x1, y1 - cut, x1 - cut, y1, x0 + cut, y1, x0, y1 - cut, x0, y0 + cut, round = round,
    )
    paint(hull, m, bevel = 1f, grad = 0f) { x, y, _ ->
        val over = y0 - y; val past = x - x1
        when {
            over > 0f && x < x1 - cut + (over / deepY) * deepX -> if (over > deepY - 1.6f) 5f else 4f // the top
            past > -cut && y < y0 + cut -> 2.6f // the cut corner between top and side
            else -> if (y > y0 + (y1 - y0) * .35f) 1f else 2f // the side
        }
    }
    paint(front, m, bevel = bevel, cast = 0f, outline = false) { x, _, t -> if (x > x1 - 4f) maxOf(t, 2.6f) else t }
    edge(hull, m)
    // The two front ridges catch the light.
    shift(limb(x0 + cut, y0 + .6f, x1 - cut - 1f, y0 + .6f, .6f), 1, m)
    shift(limb(x1 - .6f, y0 + cut + 1f, x1 - .6f, y1 - cut, .6f), 2, m)
    shift(limb(x1 - cut, y0 + .6f, x1 - .6f, y0 + cut, .6f), 1, m)
}

/** A polished stud: the ear hubs, shoulder bolts and rivets. */
internal fun Cel.hub(x: Float, y: Float, r: Float, rx: Float = r, inner: Mat = Mat.Violet) {
    paint(oval(x, y, rx, r), Mat.Gold, bevel = r * .7f, metal = true, cast = 1f)
    if (r > 3.4f) paint(oval(x, y, rx * .52f, r * .52f), inner, bevel = r * .5f, cast = 0f)
}

/** The antenna: a gold foot, a steel rod with one bend and a lit tip. */
internal fun Cel.antenna(x: Float, y: Float, bendX: Float, bendY: Float, tipX: Float, tipY: Float, r: Float, m: Mat = Mat.Glow) {
    paint(limb(x, y, bendX, bendY, 1.9f, 1.7f), Mat.Steel, bevel = 2f, cast = 0f)
    paint(limb(bendX, bendY, tipX, tipY, 1.7f, 1.5f), Mat.Steel, bevel = 2f, cast = 0f)
    paint(box(x - 4.5f, y - 2f, x + 4.5f, y + 2f, cut = 1.2f), Mat.Gold, bevel = 2f, metal = true, cast = 1f)
    paint(oval(tipX, tipY, r), m, bevel = r, lift = .3f, cast = 0f)
    decal(oval(tipX - r * .32f, tipY - r * .36f, r * .34f), m, 6)
}

/** The screen: a gold frame, then curved glass that is brighter in the middle, with scan lines and a shine across the top left. */
internal fun Cel.screen(frame: CelShape, glass: CelShape) {
    paint(frame, Mat.Gold, bevel = 2.4f, grad = .9f, metal = true, cast = 1.6f, outline = fine)
    paint(glass, Mat.Glass, bevel = 1f, grad = 0f, cast = 0f) { x, y, _ ->
        val r = hypot((x - glass.cx) / (glass.w * .56f), (y - glass.cy - glass.h * .06f) / (glass.h * .60f))
        4.1f - 2.6f * r * r 
    }
    // The shade the frame throws on the glass, and the light caught along its lower right lip.
    shift(glass.grown(-.9f) - glass.grown(-.9f).at(1.2f, 1.8f), -1, Mat.Glass)
    val sheen = glass.grown(-1.8f)
    val x0 = glass.cx - glass.w / 2; val y0 = glass.cy - glass.h / 2; val h = glass.h
    shift(sheen and poly(x0 + h * .42f, y0, x0 + h * .78f, y0, x0 + h * .20f, y0 + h * .62f, x0, y0 + h * .62f, x0, y0 + h * .46f), 1, Mat.Glass)
    if (fine) shift(sheen and poly(x0 + h * .90f, y0, x0 + h * 1.0f, y0, x0 + h * .42f, y0 + h * .62f, x0 + h * .32f, y0 + h * .62f), 1, Mat.Glass)
}

/** A lit eye [w] x [h] with a bright top and a glint, over its glow on the glass; [lid] cuts it for an expression. */
private fun Cel.eye(x: Float, y: Float, w: Float, h: Float, lid: CelShape? = null, m: Mat = Mat.Glow) {
    fun part(k: Float, dy: Float = 0f): CelShape {
        val b = box(x - w / 2 + k, y - h / 2 + k + dy, x + w / 2 - k, y + h / 2 - k, round = (w / 2 - k).coerceAtMost(h / 2 - k) * .96f)
        return if (lid == null) b else b - lid
    }
    shift(part(-2.2f), 1, Mat.Glass, cap = 4)
    decal(part(0f), m, 2)
    decal(part(0f) and box(x - w, y - h, x + w, y + h * .30f), m, 3)
    decal(part(1f), m, 4)
    decal(part(1f) and box(x - w, y - h, x + w, y + h * .12f), m, 5)
    if (fine) {
        val drop = if (lid == null) 0f else h * .2f
        decal(part(1f) and box(x - w * .28f, y - h * .36f + drop, x + w * .02f, y - h * .10f + drop, round = .8f), m, 6)
        decal(part(1f) and box(x + w * .10f, y + h * .16f, x + w * .26f, y + h * .28f), m, 6)
    }
}

/** A lit line through x, y pairs: mouths and closed eyes. */
internal fun Cel.glowLine(w: Float, t: Int, vararg p: Float, m: Mat = Mat.Glow) {
    for (i in 0 until p.size / 2 - 1) decal(limb(p[2 * i], p[2 * i + 1], p[2 * i + 2], p[2 * i + 3], w), m, t)
}

/**
 * The face on a screen centred on ([x], [y]); [gap] is from the middle to each eye, [w] x [h] is the size of an eye. [shut] draws
 * the open eyes as lids: the blink.
 */
internal fun Cel.face(pose: FacePose, x: Float, y: Float, gap: Float, w: Float, h: Float, shut: Boolean = false) {
    val lw = if (fine) .75f else 1.1f
    val by = y + h * .5f // where the eyes end
    /** A straight lid over the eye at [ex]: [inner] and [outer] are how far below the top of the eye it sits. */
    fun lid(ex: Float, inner: Float, outer: Float): CelShape {
        val k = if (ex < x) 1f else -1f; val top = y - h / 2
        return poly(ex + k * w, top - 6f, ex + k * w, top + inner + (inner - outer) * .5f, ex - k * w, top + outer - (inner - outer) * .5f, ex - k * w, top - 6f)
    }
    fun open(ex: Float, ey: Float = y, l: CelShape? = null, m: Mat = Mat.Glow) =
        if (shut) decal(box(ex - w / 2, y - 1f, ex + w / 2, y + 1f), m, 5) else eye(ex, ey, w, h, l, m)
    fun arch(ex: Float, up: Float, t: Int = 5) = glowLine(if (fine) 1f else 1.1f, t, ex - w * .5f + .5f, y + up * .4f, ex - 1f, y - up * .6f, ex + 1f, y - up * .6f, ex + w * .5f - .5f, y + up * .4f)
    fun cheeks() { for (k in intArrayOf(-1, 1)) decal(box(x + k * (gap + w * .5f) - 2f, by - 1f, x + k * (gap + w * .5f) + 2f, by + 1f), Mat.Blush, 3) }
    fun smile(mx: Float = x) = glowLine(lw, 4, mx - 3.5f, by - 1.5f, mx - 1.6f, by + .5f, mx + 1.6f, by + .5f, mx + 3.5f, by - 1.5f)
    when (pose) {
        FacePose.Calm -> { open(x - gap); open(x + gap); smile() }
        FacePose.Happy -> { arch(x - gap, 3f); arch(x + gap, 3f); cheeks(); smile() }
        FacePose.Cheer -> {
            arch(x - gap, 3f); arch(x + gap, 3f); cheeks()
            decal(box(x - 3f, by - 3f, x + 3f, by + 2f, round = 2f) and box(x - 4f, by - 2f, x + 4f, by + 3f), Mat.Glow, 4)
            if (fine) decal(box(x - 1.5f, by, x + 1.5f, by + 1f), Mat.Blush, 2)
        }
        FacePose.Determined -> {
            for (k in intArrayOf(-1, 1)) open(x + k * gap, l = lid(x + k * gap, h * .38f, h * .05f))
            glowLine(lw, 4, x - 4f, by - .5f, x - 3f, by + .5f, x + 1f, by + .5f, x + 3f, by - 1.5f)
        }
        FacePose.Wink -> {
            open(x - gap, l = lid(x - gap, h * .34f, h * .18f)); arch(x + gap, 2.5f)
            glowLine(lw, 4, x - 3f, by + .5f, x, by + .5f, x + 2.5f, by - 1.5f)
        }
        FacePose.Look -> { open(x - gap + 3f); open(x + gap + 2f); glowLine(lw, 4, x, by + .5f, x + 3f, by + .5f) }
        FacePose.Ponder -> { open(x - gap + 2f, y - 1f); open(x + gap + 1f, y - 1f, lid(x + gap, h * .1f, h * .3f)); glowLine(lw, 4, x - 1f, by + .5f, x + 2f, by - .5f) }
        FacePose.Worried -> {
            for (k in intArrayOf(-1, 1)) open(x + k * gap, l = lid(x + k * gap, h * .02f, h * .36f))
            glowLine(lw, 4, x - 3f, by + 1f, x - 1.5f, by - .5f, x + 1.5f, by - .5f, x + 3f, by + 1f)
        }
        FacePose.Asleep -> { arch(x - gap, -3f, 4); arch(x + gap, -3f, 4); decal(oval(x, by - .5f, 1.5f), Mat.Glow, 3) }
        FacePose.Error -> {
            for (k in intArrayOf(-1, 1)) { val ex = x + k * gap; val r = w * .42f
                glowLine(1f, 3, ex - r, y - r, ex + r, y + r, m = Mat.GemRed); glowLine(1f, 3, ex + r, y - r, ex - r, y + r, m = Mat.GemRed) }
            glowLine(lw, 4, x - 4f, by + .5f, x - 2f, by - 1f, x, by + .5f, x + 2f, by - 1f, x + 4f, by + .5f, m = Mat.GemRed)
        }
        FacePose.Dim -> {
            for (k in intArrayOf(-1, 1)) open(x + k * gap, l = lid(x + k * gap, h * .5f, h * .5f), m = Mat.GemGrey)
            glowLine(lw, 3, x - 2.5f, by + .5f, x + 2.5f, by + .5f, m = Mat.GemGrey)
        }
    }
}

/**
 * Cloth along a smooth curve through [pts] (x, y pairs), from [w0] wide to [w1]. It is lit by the way it turns, so every wave has a
 * bright and a dark side. [trim] is the share of the length left for a stripe in [trimMat] before the end.
 */
internal fun Cel.ribbon(pts: FloatArray, w0: Float, w1: Float, m: Mat = Mat.Scarf, trimMat: Mat = Mat.Gold, trim: Boolean = true, lift: Float = 0f, notch: Float = 3f, phase: Float = 0f) {
    val n = pts.size / 2; val steps = 24; val total = (n - 1) * steps + 1
    val cx = FloatArray(total); val cy = FloatArray(total)
    fun p(i: Int, o: Int) = pts[2 * i.coerceIn(0, n - 1) + o]
    for (k in 0 until total) {
        val i = min(k / steps, n - 2); val t = (k - i * steps) / steps.toFloat()
        fun cr(o: Int): Float {
            val a = p(i - 1, o); val b = p(i, o); val c = p(i + 1, o); val d = p(i + 2, o)
            return .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
        }
        cx[k] = cr(0); cy[k] = cr(1)
    }
    fun nearest(x: Float, y: Float): Int {
        var best = 0; var bd = Float.MAX_VALUE
        for (k in 0 until total) { val d = (x - cx[k]) * (x - cx[k]) + (y - cy[k]) * (y - cy[k]); if (d < bd) { bd = d; best = k } }
        return best
    }
    fun width(k: Int) = (w0 + (w1 - w0) * k / (total - 1f)) / 2
    fun dir(k: Int): Pair<Float, Float> {
        val a = maxOf(0, k - 3); val b = minOf(total - 1, k + 3); val dx = cx[b] - cx[a]; val dy = cy[b] - cy[a]; val l = hypot(dx, dy).coerceAtLeast(1e-3f)
        return dx / l to dy / l
    }
    /** Along and across the cloth at a point: how far past the end, and the signed distance from the middle. */
    val shape = CelShape((cx.min() + cx.max()) / 2, (cy.min() + cy.max()) / 2, cx.max() - cx.min() + w0 + w1, cy.max() - cy.min() + w0 + w1) { x, y ->
        val k = nearest(x, y); val (dx, dy) = dir(k); val ox = x - cx[k]; val oy = y - cy[k]
        val along = ox * dx + oy * dy; val across = abs(-ox * dy + oy * dx)
        val side = across - width(k)
        when {
            k == total - 1 -> maxOf(side, along - (across / width(k)) * notch) // a swallow-tail end
            k == 0 -> hypot(ox, oy) - width(0)
            else -> side
        }
    }
    val end = cx[total - 1] to cy[total - 1]
    paint(shape, m, bevel = 1.6f, grad = 0f, cast = 1.8f) { x, y, t ->
        val k = nearest(x, y); val (dx, dy) = dir(k); val ox = x - cx[k]; val oy = y - cy[k]
        val s = (-ox * dy + oy * dx) / width(k)
        val lean = if (-dy * .5f + dx * .62f > 0) -1f else 1f // which edge is the lower right one
        // One fold per curve point: its crest faces the light, the next stretch turns away. The folds slant a little.
        val fold = sin((k.toFloat() / steps - .28f * s + phase) * Math.PI.toFloat())
        3.1f + lift + fold * 1.45f + lean * s * .45f + (t - 3.25f) * .3f
    }
    if (trim) for ((off, w) in listOf(3.6f to 1.15f)) {
        val (dx, dy) = dir(total - 1)
        val bx = end.first - dx * off; val by = end.second - dy * off; val hw = width(total - 1) - .2f
        val stripe = shape.grown(-1f / (size / Cel.UNITS)) and limb(bx + dy * hw, by - dx * hw, bx - dy * hw, by + dx * hw, w)
        decal(stripe, trimMat, 4)
    }
}

/** The scarf where it wraps the neck: a thick roll with folds that fan out from the knot at [knotX]. */
internal fun Cel.collar(x0: Float, x1: Float, y: Float, h: Float, knotX: Float, m: Mat = Mat.Scarf) {
    val sag = h * .25f
    val mid = (x0 + x1) / 2
    val roll = limb(x0 + h / 2, y, mid, y + sag, h / 2, h * .56f) or limb(mid, y + sag, x1 - h / 2, y, h * .56f, h / 2)
    paint(roll, m, bevel = h * .62f, grad = .25f, cast = 2.4f) { x, yy, t ->
        // broad folds leaning away from the knot
        val side = if (x < knotX) -1f else 1f
        t - .15f + .75f * sin((x - knotX) * .62f - side * (yy - y) * .55f)
    }
}

/** The knot: one tight fold of cloth. */
internal fun Cel.knot(x: Float, y: Float, r: Float, m: Mat = Mat.Scarf) {
    paint(box(x - r, y - r * 1.05f, x + r, y + r * 1.05f, cut = r * .45f, round = 1f), m, bevel = r * .9f, lift = .25f, cast = 1.6f)
    if (fine) shift(limb(x - r * .1f, y - r * .6f, x + r * .25f, y + r * .65f, .5f), -1, m)
}

/** A jointed arm: a dark upper arm, a gold elbow, an armoured forearm and a gold cuff. Draw the [hand] after it. */
internal fun Cel.arm(sx: Float, sy: Float, ex: Float, ey: Float, hx: Float, hy: Float, r: Float, m: Mat = Mat.Violet) {
    paint(limb(sx, sy, ex, ey, r * .72f), Mat.Steel, bevel = r * .8f, grad = .2f)
    if (fine) for (k in 1..2) { val t = k / 3f; val px = sx + (ex - sx) * t; val py = sy + (ey - sy) * t; shift(limb(px - (ey - sy) * .12f, py + (ex - sx) * .12f, px + (ey - sy) * .12f, py - (ex - sx) * .12f, .5f), -1, Mat.Steel) }
    paint(limb(ex, ey, hx, hy, r * .95f, r * 1.12f), m, bevel = r * 1.1f, grad = .3f)
    paint(oval(ex, ey, r * .78f), Mat.Gold, bevel = r * .8f, metal = true, cast = 1f)
    val l = hypot(hx - ex, hy - ey).coerceAtLeast(.1f); val dx = (hx - ex) / l; val dy = (hy - ey) / l
    paint(limb(hx + dy * r * .95f, hy - dx * r * .95f, hx - dy * r * .95f, hy + dx * r * .95f, 1.75f), Mat.Gold, bevel = 1.9f, metal = true, cast = 1f)
}

/** A gloved hand with its wrist at ([x], [y]), fingers pointing up before it is turned by [deg]. [flip] makes it the other hand. */
internal fun Cel.hand(pose: HandPose, x: Float, y: Float, s: Float, deg: Float = 0f, flip: Boolean = false, m: Mat = Mat.Glove) {
    fun CelShape.put() = at(x, y, deg, s, flip)
    fun part(a: CelShape, bevel: Float = 2.6f, lift: Float = 0f, cast: Float = 1f) = paint(a.put(), m, bevel = bevel * s, lift = lift, grad = .3f, cast = cast)
    fun crease(x0: Float, y0: Float, x1: Float, y1: Float) = shift(limb(x0, y0, x1, y1, .55f / s).put(), -2, m)
    when (pose) {
        HandPose.Rest -> { // hanging down, fingers loosely curled
            part(box(-5.4f, -1f, 5.4f, 10.6f, cut = 2.4f, round = 1.8f), 3.6f)
            for (k in 0..1) crease(-1.6f + k * 3f, 6.4f, -1.6f + k * 3f, 9.4f)
            part(limb(-4f, 2.4f, -3.4f, 6.6f, 2.4f, 2.1f), 2.2f, .2f)
        }
        HandPose.Hip -> { // the back of the hand, fingers wrapped round to the right
            part(box(-6f, -5f, 6.4f, 5.6f, cut = 2.4f, round = 1.6f), 3.6f)
            for (k in 0..1) crease(1.8f, -1.4f + k * 3f, 5.6f, -1.4f + k * 3f)
            part(limb(-2f, -4.4f, 3.4f, -6.2f, 2.3f, 2f), 2.2f, .2f)
        }
        HandPose.Fist -> {
            part(box(-6f, -11f, 6f, .6f, cut = 2.4f, round = 1.6f), 3.6f)
            for (k in -1..1) crease(k * 3f - .5f, -10f, k * 3f - .5f, -6.4f)
            part(box(-6f, -6f, 3f, -1f, round = 2.4f), 2.2f, .2f)
        }
        HandPose.ThumbUp -> {
            part(box(-6f, -17f, -1f, -6f, round = 2.4f), 2.6f, .2f)
            part(box(-6f, -11.4f, 6.6f, .6f, cut = 2.4f, round = 1.6f), 3.6f)
            for (k in 0..2) crease(.2f, -8.4f + k * 2.9f, 5.6f, -8.4f + k * 2.9f)
            crease(-.2f, -9.6f, -.2f, -1.6f)
        }
        HandPose.Open -> {
            part(limb(3.4f, -3.6f, 8.6f, -8.6f, 2.7f, 2.4f))
            for ((fx, tx, ty) in listOf(Triple(-4.4f, -8.2f, -13.4f), Triple(-1.6f, -2.8f, -16.4f), Triple(1.6f, 2.8f, -15.6f))) part(limb(fx, -7f, tx, ty, 2.75f, 2.5f), 2.5f)
            paint(box(-6.2f, -10f, 5.4f, .6f, cut = 2.6f, round = 1.6f).put(), m, bevel = 3.4f * s, grad = .3f, outline = false, cast = 0f)
            edge(box(-6.2f, -10f, 5.4f, .6f, cut = 2.6f, round = 1.6f).put(), m)
        }
        HandPose.Point -> {
            part(box(-6f, -20f, -1f, -6f, round = 2.4f), 2.6f, .2f)
            part(box(-6f, -11f, 6f, 1f, cut = 2.4f, round = 1.6f), 3.6f)
            for (k in 0..1) crease(-.5f + k * 3f, -10f, -.5f + k * 3f, -6f)
            part(box(-6f, -6f, 2f, -1f, round = 2.4f), 2.2f, .2f)
        }
    }
}

/** A chunky boot: gold cuff, violet shaft, a rounded foot with a gold toe cap, a dark sole. [toe] is where it points: -1 left, 1 right. */
internal fun Cel.boot(x: Float, floor: Float, w: Float, h: Float, toe: Float, m: Mat = Mat.Violet) {
    val fx = x + toe * w * .10f; val top = floor - h; val foot = 8.5f
    paint(box(x - w * .31f, top, x + w * .31f, floor - 3f, cut = 1f), m, bevel = 4f, grad = .35f)
    val dome = box(fx - w / 2, floor - foot, fx + w / 2, floor + 4f, round = foot * .62f) and box(fx - w, floor - 20, fx + w, floor - 1f)
    paint(dome, m, bevel = 4.5f, grad = .3f, cast = 0f)
    val cap = dome and oval(fx + toe * w * .16f, floor, w * .40f, foot * .78f)
    paint(cap, Mat.Gold, bevel = 3.4f, metal = true, cast = 1f)
    paint(box(fx - w / 2 - .5f, floor - 3f, fx + w / 2 + .5f, floor, cut = 1f), Mat.Steel, bevel = 1.6f, cast = 0f)
    paint(box(x - w * .39f, top - 2f, x + w * .39f, top + 2f, cut = 1.2f), Mat.Gold, bevel = 2f, metal = true, cast = 1.4f)
}

/** A shoulder guard: a violet dome on a gold rim. */
internal fun Cel.pauldron(x: Float, y: Float) {
    val dome = oval(x, y, 8f, 7f) and box(x - 12, y - 12, x + 12, y + 4f)
    paint(dome, Mat.Violet, bevel = 6f, lift = .2f)
    paint(box(x - 8f, y + 1f, x + 8f, y + 4.5f, cut = 1f), Mat.Gold, bevel = 1.8f, metal = true, cast = 1.4f)
}

/** A racing stripe from the visor over the top of the head; the top edge of the front face is at [ridge], the top runs back by ([dx], [dy]). */
internal fun Cel.crest(x: Float, visor: Float, ridge: Float, dx: Float, dy: Float) {
    paint(poly(x - 3f, visor, x - 5f, ridge, x - 5f + dx, ridge - dy + 1f, x + 5f + dx, ridge - dy + 1f, x + 5f, ridge, x + 3f, visor), Mat.Gold, bevel = 1.6f, metal = true, cast = 0f)
    shift(limb(x - 3.6f, ridge + .5f, x + 3.4f, ridge + .5f, .6f), 2, Mat.Gold)
}

/** The 14 cut from one long crystal per stroke: lit planes on the left, dark ones on the right, the cut shifting half way down. */
internal val FOURTEEN = listOf(
    "..6532......65321.",
    ".66431.....664321.",
    "665421....6654221.",
    "654321...655.4321.",
    "..4532..654..3532.",
    "..5542.654...5542.",
    "..6431.543...6431.",
    "..5431.66655665421",
    "..5321.55443354321",
    "..4321.32211132111",
    "..3521.......3521.",
    "..2211.......2211.",
)

/** The same stone on the small canvas, where each stroke is two pixels. */
internal val FOURTEEN_SMALL = listOf(
    ".54...64.",
    "654..654.",
    ".53.64.53",
    ".54.66554",
    ".43.43343",
    ".32....32",
)

/** The energy core: the crystal 14 in its dark setting, its middle top at ([x], [y]), glowing in [m]. */
internal fun Cel.fourteen(x: Float, y: Float, m: Mat) {
    val rows = if (fine) FOURTEEN else FOURTEEN_SMALL
    stamp(x - rows[0].length / 2 * Cel.UNITS / size, y, rows, m, glow = if (fine) 2 else 0)
}
