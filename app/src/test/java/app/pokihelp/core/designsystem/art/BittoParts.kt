package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly
import kotlin.math.hypot

/**
 * The parts Wardeko, the hooded lantern scout, is built from (docs/brand/src/mascots.txt, `@mascot wick`). One concept pixel is
 * three art units, so the parts trace the 32 x 32 concept on the 96-unit canvas. Poses reuse them with other numbers.
 */
internal enum class FacePose { Calm, Happy, Cheer, Look, Ponder, Worried, Asleep, Error, Dim, Hello, Surprised, Proud, Confused, Yawn, Determined }

/** How the lantern is held: by its ring at arm's length, lifted from below, or set down on the floor. */
internal enum class Hold { Hang, Lift, Rest }

/** The lantern with its glass centred on ([x], [y]). */
internal class Lamp(val x: Float, val y: Float, val hold: Hold)

internal const val FACE_X = 46.5f
internal const val FACE_Y = 40.5f
internal val FACE = oval(FACE_X, FACE_Y, 16.5f, 13.5f)
private val SHOULDER = floatArrayOf(63f, 57f)

/** A dark line through x, y pairs: eyes, mouths, brows. */
internal fun Cel.inkLine(r: Float, vararg p: Float, m: Mat = Mat.Navy, t: Int = 0) {
    for (i in 0 until p.size / 2 - 1) decal(limb(p[2 * i], p[2 * i + 1], p[2 * i + 2], p[2 * i + 3], r), m, t)
}

/**
 * The cloak: a bell of navy cloth with a gold hem, two folds and the two boots under it. [feet] steps the boots: the left boot's
 * x, y then the right one's, in art units from where they stand. Stepping boots stay on the floor when the scout bobs up.
 */
internal fun Cel.cloak(feet: FloatArray? = null) {
    if (feet == null) {
        for (x in floatArrayOf(28f, 53f)) paint(box(x, 82f, x + 15f, 92.5f, round = 3f), Mat.Navy, bevel = 3f, lift = -.8f)
    } else {
        val up = rise; rise = 0f
        for ((k, x) in floatArrayOf(28f, 53f).withIndex()) {
            val dx = feet[2 * k]; val dy = feet[2 * k + 1]
            paint(box(x + dx, 82f + dy, x + 15f + dx, 92.5f + dy, round = 3f), Mat.Navy, bevel = 3f, lift = -.8f)
        }
        rise = up
    }
    val bell = poly(25f, 50f, 68f, 50f, 71f, 62f, 74f, 86f, 17f, 86f, 21f, 62f, round = 2.5f)
    paint(bell, Mat.Navy, bevel = 4f, grad = .5f)
    paint(bell and box(0f, 81f, 96f, 96f), Mat.Gold, bevel = 2f, metal = true, cast = 0f)
    if (fine) for (x in floatArrayOf(37.5f, 58.5f)) shift(limb(x, 65f, x - .5f, 77f, .9f), -1, Mat.Navy)
}

/**
 * The hood: a round dome with its point ending at ([tipX], [tipY]) through a bend at ([bendX], [bendY]), a gold tassel on the
 * point and a deep shade inside the opening round the face.
 */
internal fun Cel.hood(bendX: Float, bendY: Float, tipX: Float, tipY: Float) {
    val dome = poly(21f, 24f, 30f, 13f, 45f, 11f, 60f, 13f, 69f, 21f, 75f, 30f, 75f, 45f, 70f, 54f, 23f, 54f, 18f, 45f, 18f, 30f, round = 4f)
    val point = limb(36f, 16f, bendX, bendY, 7f, 4.6f) or limb(bendX, bendY, tipX, tipY, 4.6f, 2.2f)
    paint(dome or point, Mat.Navy, bevel = 6f, grad = .45f)
    if (fine) shift(limb(40f, 15f, bendX, bendY, .8f) or limb(bendX, bendY, tipX, tipY, .7f), 1, Mat.Navy)
    paint(oval(FACE_X, 38f, 19.5f, 16.5f), Mat.Navy, bevel = 3f, grad = -.3f, lift = -1.7f, outline = false, cast = 0f)
    paint(oval(tipX, tipY, 3.8f), Mat.Gold, bevel = 3.4f, metal = true, cast = 1f)
}

/** The face in the hood; [shut] draws the open eyes as lids: the blink. [mouth] opens a surprised or yawning mouth wider. */
internal fun Cel.face(pose: FacePose, shut: Boolean = false, mouth: Float = 1f) {
    paint(FACE, Mat.Cream, bevel = 5f, grad = .35f, lift = .6f, cast = 1.4f)
    val lw = if (fine) 1.4f else 1.7f
    val x = FACE_X; val y = FACE_Y; val gap = 9f
    val w = if (fine) 6f else 7f; val h = if (fine) 9f else 10f
    fun open(ex: Float, ey: Float = y, hh: Float = h) {
        if (shut) return inkLine(lw, ex - w * .55f, y + 1.5f, ex + w * .55f, y + 1.5f)
        decal(box(ex - w / 2, ey - hh / 2, ex + w / 2, ey + hh / 2, round = w * .3f), Mat.Navy, 0)
        if (fine) decal(box(ex - w / 2 + 1f, ey - hh / 2 + 1f, ex - w / 2 + 2.5f, ey - hh / 2 + 3f), Mat.Cream, 6)
    }
    fun arch(ex: Float, up: Float) = inkLine(lw, ex - 3.6f, y + up * .5f, ex, y - up * .5f, ex + 3.6f, y + up * .5f)
    fun cheeks() { for (k in intArrayOf(-1, 1)) decal(box(x + k * 15f - 1.8f, 45f, x + k * 15f + 1.8f, 48f), Mat.Blush, 3) }
    fun mouth(mx: Float = x) = decal(box(mx - 3f, 48f, mx + 3f, 51f, round = .8f), Mat.Navy, 0)
    fun smile() = inkLine(lw, x - 4f, 47f, x - 1.6f, 49.8f, x + 1.6f, 49.8f, x + 4f, 47f)
    fun frown() = inkLine(lw, x - 3.6f, 50f, x - 1.4f, 47.6f, x + 1.4f, 47.6f, x + 3.6f, 50f)
    when (pose) {
        FacePose.Calm -> { open(x - gap); open(x + gap); cheeks(); mouth() }
        FacePose.Happy -> { arch(x - gap, 4f); arch(x + gap, 4f); cheeks(); smile() }
        FacePose.Cheer -> {
            arch(x - gap, 4f); arch(x + gap, 4f); cheeks()
            decal(box(x - 4f, 46f, x + 4f, 51.5f, round = 2.6f), Mat.Navy, 0)
            if (fine) decal(box(x - 2f, 49.5f, x + 2f, 51f, round = .8f), Mat.Blush, 3)
        }
        FacePose.Look -> { open(x - gap + 2.5f); open(x + gap + 2.5f); cheeks(); decal(oval(x + 2f, 49.5f, 2f), Mat.Navy, 0) }
        FacePose.Ponder -> {
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap + 1.5f
                decal(box(ex - w / 2 - 1f, y - h / 2 - 1f, ex + w / 2 + 1f, y - 1f), Mat.Navy, 2)
                if (shut) inkLine(lw, ex - w * .55f, y + 1.5f, ex + w * .55f, y + 1.5f) else open(ex, y + 1.8f, h * .6f)
            }
            mouth(x + 3f)
        }
        FacePose.Worried -> {
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap
                open(ex, y + 1f, h * .8f)
                inkLine(lw * .8f, ex - k * 3.5f, y - 8f, ex + k * 3f, y - 6f)
            }
            frown()
        }
        FacePose.Asleep -> { arch(x - gap, -3.5f); arch(x + gap, -3.5f); cheeks(); decal(oval(x, 50f, 1.8f), Mat.Navy, 0) }
        FacePose.Error -> {
            for (k in intArrayOf(-1, 1)) { val ex = x + k * gap; val r = 3.2f
                inkLine(lw, ex - r, y - r, ex + r, y + r); inkLine(lw, ex + r, y - r, ex - r, y + r) }
            frown()
        }
        FacePose.Dim -> {
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap
                decal(box(ex - w / 2 - 1f, y - h / 2 - 1f, ex + w / 2 + 1f, y + .5f), Mat.Navy, 2)
                decal(box(ex - w / 2, y + .5f, ex + w / 2, y + h / 2, round = w * .3f), Mat.Navy, 0)
            }
            inkLine(lw, x - 3.5f, 50f, x + 3.5f, 50f)
        }
        FacePose.Hello -> { open(x - gap); open(x + gap); cheeks(); smile() }
        FacePose.Surprised -> {
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap
                open(ex, y - .5f, h * 1.2f)
                inkLine(lw * .8f, ex - 3.2f, y - 8f, ex, y - 10f, ex + 3.2f, y - 8f)
            }
            decal(oval(x, 49.5f, 2.2f * mouth, 2.4f * mouth), Mat.Navy, 0)
        }
        FacePose.Proud -> {
            // Half-shut, pleased eyes: the lids of Dim with a smile under them.
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap
                decal(box(ex - w / 2 - 1f, y - h / 2 - 1f, ex + w / 2 + 1f, y + .5f), Mat.Navy, 2)
                decal(box(ex - w / 2, y + .5f, ex + w / 2, y + h / 2, round = w * .3f), Mat.Navy, 0)
            }
            cheeks(); smile()
        }
        FacePose.Confused -> {
            // One eye wide under a raised brow, the other squinting, and the mouth pulled to one side.
            open(x - gap)
            inkLine(lw * .8f, x - gap - 3.5f, y - 8f, x - gap, y - 10.5f, x - gap + 3.5f, y - 9f)
            open(x + gap, y + 1.5f, h * .5f)
            inkLine(lw * .8f, x + gap - 3.5f, y - 4.5f, x + gap + 3.5f, y - 5f)
            inkLine(lw, x - 1f, 49.6f, x + 2f, 48.8f, x + 4.5f, 47.4f)
        }
        FacePose.Yawn -> {
            for (k in intArrayOf(-1, 1)) { val ex = x + k * gap; inkLine(lw, ex - 3.6f, y + 1f, ex, y + 2.2f, ex + 3.6f, y + 1f) }
            val top = 52.5f - 8f * mouth
            decal(box(x - 3.8f, top, x + 3.8f, 52.5f, round = 3f), Mat.Navy, 0)
            if (fine) decal(box(x - 2.2f, 50.2f, x + 2.2f, 51.8f, round = .8f), Mat.Blush, 3)
        }
        FacePose.Determined -> {
            for (k in intArrayOf(-1, 1)) {
                val ex = x + k * gap
                open(ex, y + 1f, h * .85f)
                inkLine(lw, ex + k * 4f, y - 8.5f, ex - k * 3.5f, y - 5.5f)
            }
            inkLine(lw, x - 3.5f, 48.5f, x - 1f, 49.6f, x + 1.5f, 49.6f, x + 3.8f, 48f)
        }
    }
}

/** A sleeve from the shoulder at ([sx], [sy]) to a small cream hand at ([hx], [hy]). */
internal fun Cel.sleeve(sx: Float, sy: Float, hx: Float, hy: Float) {
    val l = hypot(hx - sx, hy - sy).coerceAtLeast(.1f); val dx = (hx - sx) / l; val dy = (hy - sy) / l
    paint(limb(sx, sy, hx - dx * 2.5f, hy - dy * 2.5f, 5f, 4.2f), Mat.Navy, bevel = 4.5f, grad = .3f)
    paint(oval(hx, hy, 3.6f), Mat.Cream, bevel = 3f, lift = .3f, cast = 1f)
}

/**
 * The hand lantern: a ring to carry it by, a navy cap and base, and glass that glows in [glow] (gold ready, cream good or scanning,
 * pink a problem, grey unlit). The arm that holds it comes from the right shoulder.
 */
internal fun Cel.lantern(lamp: Lamp, glow: Mat, swing: Float = 0f, flame: Float = 1f) {
    val hx = lamp.x; val y = lamp.y
    when (lamp.hold) {
        Hold.Hang -> sleeve(SHOULDER[0], SHOULDER[1], hx - 3.5f, y - 16.5f)
        Hold.Lift -> sleeve(SHOULDER[0], SHOULDER[1], hx - 3f, y + 14f)
        Hold.Rest -> sleeve(SHOULDER[0] - 1f, SHOULDER[1], 66f, 70f)
    }
    // A loop swings the lantern [swing] units from the hand that holds it, and the flame leans back against the swing.
    val x = hx + swing; val lean = -swing * .3f
    paint(oval(x, y - 17f, 4.2f) - oval(x, y - 17f, 1.9f), Mat.Navy, bevel = 2f, cast = 1f)
    paint(poly(x - 6f, y - 13.5f, x + 6f, y - 13.5f, x + 10.5f, y - 8f, x - 10.5f, y - 8f, round = .8f), Mat.Navy, bevel = 2.4f, lift = .4f)
    val glass = box(x - 9.5f, y - 9f, x + 9.5f, y + 8.5f, round = 1f)
    val lit = glow != Mat.GemGrey
    paint(glass, glow, bevel = 1.6f, grad = 0f, cast = 0f) { px, py, _ ->
        val r = hypot((px - x) / 9f, (py - y - .5f) / 9f)
        if (lit) 4.6f + (flame - 1f) * 1.5f - 2.4f * r * r else 2.8f - .8f * r
    }
    if (lit) {
        decal(oval(x + lean, y + .5f, 3.4f * flame, 4.8f * flame), glow, 5)
        decal(oval(x + lean, y + 1f, 1.7f * flame, 2.6f * flame), glow, 6)
    } else if (fine) {
        decal(limb(x - 6f, y - 4f, x - 3f, y - 7f, .7f), glow, 5)
    }
    if (fine) for (k in intArrayOf(-1, 1)) decal(box(x + k * 5f - 1f, y - 8.5f, x + k * 5f + 1f, y + 8f), Mat.Navy, 1)
    paint(box(x - 11f, y + 8f, x + 11f, y + 12.5f, round = 1.2f), Mat.Navy, bevel = 2f, lift = -.2f)
    if (lamp.hold == Hold.Hang) paint(oval(hx - 3.5f, y - 16.5f, 3.6f), Mat.Cream, bevel = 3f, lift = .3f, cast = 1f)
}

/** A four-point twinkle of radius [r]. */
internal fun Cel.twinkle(x: Float, y: Float, r: Float, m: Mat = Mat.Gold) {
    decal(limb(x - r, y, x + r, y, .9f) or limb(x, y - r, x, y + r, .9f), m, 4)
    decal(oval(x, y, 1.1f), m, 6)
}
