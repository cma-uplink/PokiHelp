package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly

/** ARGB pixels of [s] on a [size] x [size] canvas: 96, or 48 for the sturdier small build. */
internal fun bittoPixels(s: Stance, size: Int, shut: Boolean = false): Pixels = Cel(size).apply { bitto(s, shut) }.argb()

/**
 * Everything that changes from pose to pose and from frame to frame; the body stays the same. [glow] is the mood the lantern glows
 * in, [lamp] where it is held, and the hood's point bends at ([bendX], [bendY]) to its tassel at ([tipX], [tipY]). [left] puts the
 * left hand out at that x, y; [beat] is the step of the loop: lantern swing, flame, tassel bounce and hop.
 */
internal class Stance(
    val face: FacePose, val glow: Mat = Mat.GemGold, val lamp: Lamp = LAMP_HANG,
    val bendX: Float = 22f, val bendY: Float = 10f, val tipX: Float = 10f, val tipY: Float = 14f,
    val left: FloatArray? = null, val beat: Beat = Beat(), val mouth: Float = 1f,
    val behind: Cel.() -> Unit = {}, val front: Cel.() -> Unit = {},
)

/**
 * One step of a loop: the lantern swings [sway] units, its flame burns at [flame], the tassel drops [bob] units and the scout hops
 * [hop]. [feet] steps the boots (see [cloak]); null leaves them standing.
 */
internal class Beat(val sway: Float = 0f, val flame: Float = 1f, val bob: Float = 0f, val hop: Float = 0f, val feet: FloatArray? = null)

private val LAMP_HANG = Lamp(84f, 73.5f, Hold.Hang)
private val LAMP_UP = Lamp(84f, 31.5f, Hold.Lift)
private const val UP_BEND_X = 38f
private const val UP_BEND_Y = 7f
private const val UP_TIP_X = 39.5f
private const val UP_TIP_Y = 3.5f
private val ARM_UP = floatArrayOf(13f, 38f)

/** The resting loop: the lantern swings out and back while the flame flickers and the tassel bounces. Frame 0 is the still pose. */
private val SWAY = listOf(Beat(), Beat(2f, .85f, 2f), Beat(0f, 1.15f, -1.5f), Beat(-2f, .9f, 1f))

/** A short loop for lanterns held up or set down: the flame flickers and the tassel bounces. */
private val FLICKER = listOf(Beat(), Beat(0f, .8f, 2.5f), Beat(0f, 1.2f, -1f))

/**
 * A walk to the right: boots together with the lantern swung back, the left boot stepping up and forward as the body bobs up, boots
 * together with the lantern swung forward, then the right boot's step.
 */
private val WALK = listOf(
    Beat(-2.5f, 1f, 0f, 0f, floatArrayOf(-2f, 0f, 2f, 0f)),
    Beat(0f, 1.15f, 3f, 2f, floatArrayOf(1f, -5f, 0f, 0f)),
    Beat(2.5f, .9f, -1f, 0f, floatArrayOf(-2f, 0f, 2f, 0f)),
    Beat(0f, 1.15f, 3f, 2f, floatArrayOf(0f, 0f, 3f, -5f)),
)

/** A hop: up, up a little more with the tassel trailing, then down. */
private val HOP = listOf(Beat(), Beat(0f, 1.15f, 6f, 4f), Beat(1.5f, 1.25f, 9f, 6f), Beat(-1.5f, .9f, 2f, 2f))

internal fun stance(pose: BittoPose, frame: Int = 0): Stance {
    val f = frame
    return when (pose) {
        BittoPose.Idle -> Stance(FacePose.Calm, beat = SWAY[f])
        BittoPose.Happy -> Stance(
            FacePose.Happy, Mat.Lamp, LAMP_UP, UP_BEND_X, UP_BEND_Y, UP_TIP_X + if (f == 2) 2f else 0f, UP_TIP_Y, beat = FLICKER[f],
            behind = {
                // The twinkles trade places as they shine.
                if (f == 1) { twinkle(88f, 9f, 2.5f); twinkle(14f, 27f, 2.5f); twinkle(8f, 38f, 3f) } else { twinkle(91f, 6f, if (f == 2) 2.5f else 3.5f); twinkle(12f, 31f, 3.5f) }
                decal(oval(91.5f, 49f, 1.4f), Mat.Lamp, 4); decal(oval(82f, 50f, 1.2f), Mat.Lamp, 4)
            },
        )
        BittoPose.Thinking -> Stance(
            FacePose.Ponder, Mat.Lamp, Lamp(80f, 28.5f, Hold.Lift), beat = FLICKER[f],
            behind = { decal(oval(89f, 47f - f * 4f, 1.4f), Mat.Lamp, 4) },
        )
        BittoPose.Sleeping -> Stance(
            FacePose.Asleep, Mat.GemGrey, Lamp(83f, 77.5f, Hold.Rest), 20f, 15f, 9f, 24f, beat = Beat(bob = f * 2f), behind = { zzz(rise = f * 3f) },
        )
        BittoPose.Error -> Stance(
            FacePose.Error, Mat.Blush, Lamp(81f, 81.5f, Hold.Hang), beat = Beat(sway = -f * 2f, flame = 1f - f * .2f, bob = f * 2f),
            behind = { drop(13.5f, 30f + f * 4f) },
        )
        BittoPose.Celebrating -> Stance(
            FacePose.Cheer, Mat.Lamp, LAMP_UP, UP_BEND_X, UP_BEND_Y, UP_TIP_X, UP_TIP_Y, left = ARM_UP, beat = HOP[f], behind = { confetti(fall = f * 4f) },
        )
        BittoPose.Searching -> Stance(
            FacePose.Look, Mat.Lamp, Lamp(84f, 46f, Hold.Hang), beat = listOf(Beat(), Beat(2.5f, 1.1f, 2f), Beat(0f, .85f, -1f), Beat(-2.5f, 1.15f, 1f))[f],
            behind = {
                // The light sweeps: the bright spots move with the lantern.
                val dx = floatArrayOf(0f, 4f, 0f, -4f)[f]; val dy = if (f == 2) 4f else 0f
                twinkle(68f + dx, 10f + dy, 2.6f, Mat.Lamp); decal(oval(92f, 22f + dy, 1.4f), Mat.Lamp, 5); decal(oval(64f - dx, 24f, 1.2f), Mat.Lamp, 4)
            },
        )
        BittoPose.NoResults -> Stance(
            FacePose.Worried, Mat.Blush, Lamp(83f, 78f, Hold.Hang), beat = listOf(Beat(), Beat(1.5f, .85f, 2f), Beat(-1.5f, 1.1f, 1f))[f],
            behind = { question(84f + if (f == 2) -2f else 0f, 8f - if (f == 1) 3f else 0f) },
        )
        BittoPose.Offline -> Stance(
            FacePose.Dim, Mat.GemGrey, LAMP_HANG, 21f, 14f, 9f, 21f, beat = Beat(sway = f * 1.5f, bob = f * 2f), behind = { cloud(drift = f * -3f) },
        )
        BittoPose.NoTeams -> Stance(FacePose.Happy, beat = listOf(Beat(), Beat(0f, 1.15f, 2.5f))[f], behind = { teamCard(71f, 8f - f * 3f) })
        BittoPose.Wave -> Stance(
            FacePose.Hello, left = listOf(ARM_UP, floatArrayOf(16f, 30f), ARM_UP, floatArrayOf(7f, 40f))[f],
            beat = listOf(Beat(), Beat(1.5f, .9f, 2f), Beat(0f, 1.15f, -1f), Beat(-1.5f, .9f, 1.5f))[f],
        )
        BittoPose.Surprised -> Stance(
            FacePose.Surprised, Mat.Lamp, Lamp(84f, 66f, Hold.Hang), 26f, 7f, 22f, 4f, mouth = if (f == 1) 1.25f else 1f,
            beat = listOf(Beat(), Beat(0f, 1.3f, 2f, 2f))[f],
            behind = {
                // The flash: rays round the glass, and a gold "!" over the hood.
                val r = if (f == 0) 3.5f else 2.5f
                twinkle(92f, 47f, r); twinkle(76f, 43f - f, r - .5f); twinkle(93f, 83f + f, r - .5f)
                bang(80f, 4f + f * 2f)
            },
        )
        BittoPose.Proud -> Stance(
            FacePose.Proud, left = floatArrayOf(23f, 66f), bendX = 24f, bendY = 8f, tipX = 12f, tipY = 8f, beat = FLICKER[f],
            front = { if (f != 1) twinkle(66f, 22f, if (f == 0) 3f else 2.2f) },
            behind = { if (f == 1) twinkle(78f, 12f, 3.5f) else twinkle(84f, 18f, 2.5f) },
        )
        BittoPose.Worried -> Stance(
            FacePose.Worried, Mat.Blush, Lamp(67f, 61f, Hold.Lift), left = floatArrayOf(54f, 72f),
            beat = listOf(Beat(flame = .85f), Beat(-1.5f, .7f, 2f))[f],
            behind = { drop(13.5f, 26f + f * 3f) },
        )
        BittoPose.Cheering -> Stance(
            FacePose.Cheer, Mat.Lamp, Lamp(84f, 29f, Hold.Lift), UP_BEND_X, UP_BEND_Y, UP_TIP_X, UP_TIP_Y + 2f,
            left = listOf(floatArrayOf(14f, 34f), floatArrayOf(12f, 30f), floatArrayOf(16f, 28f), floatArrayOf(13f, 33f))[f], beat = HOP[f],
            behind = {
                val big = f % 2 == 0
                twinkle(68f, 10f, if (big) 3.5f else 2.5f); twinkle(6f, 20f, if (big) 2.5f else 3.5f); twinkle(92f, 52f, 2.5f)
            },
        )
        BittoPose.Confused -> Stance(
            FacePose.Confused, lamp = Lamp(85f, 62f, Hold.Hang), left = floatArrayOf(11f, 50f), bendX = 20f, bendY = 11f, tipX = 8f, tipY = 17f,
            beat = listOf(Beat(), Beat(1.5f, .85f, 2f), Beat(-1.5f, 1.1f, -1f))[f],
            behind = { question(82f + if (f == 2) 2f else 0f, 6f + if (f == 1) 2f else 0f) },
        )
        BittoPose.Yawn -> Stance(
            FacePose.Yawn, Mat.GemGrey, Lamp(83f, 76f, Hold.Hang), 22f, 11f, 10f, 17f,
            left = listOf(floatArrayOf(11f, 34f), floatArrayOf(9f, 30f), floatArrayOf(13f, 38f))[f], mouth = floatArrayOf(1f, 1.2f, .6f)[f],
            beat = listOf(Beat(), Beat(1f, bob = 1.5f), Beat(-1f, bob = 3f))[f],
        )
        BittoPose.Determined -> Stance(
            FacePose.Determined, lamp = Lamp(84f, 24f, Hold.Lift), left = floatArrayOf(34f, 64f), bendX = 20f, bendY = 9f, tipX = 7f, tipY = 11f,
            beat = listOf(Beat(flame = 1.3f), Beat(0f, 1.45f, 3f), Beat(1f, 1.15f, -1f))[f],
            behind = {
                val r = if (f == 1) 3.5f else 2.5f
                twinkle(72f, 10f, r); twinkle(93f, 44f + f, if (f == 1) 2.5f else 3f)
            },
        )
        // Eyes on the way ahead, the lantern lighting it and the tassel streaming back.
        BittoPose.Walking -> Stance(FacePose.Look, Mat.Lamp, Lamp(84f, 60f, Hold.Hang), 20f, 11f, 7f, 14f, beat = WALK[f])
    }
}

/** Moods with no art of their own yet, so they have no frames to ship or compare. Every mood is drawn now; a new one starts here. */
internal val UNDRAWN = emptySet<BittoPose>()

/** Wardeko in [s]; [shut] closes the eyes for a blink. A hop lifts everything but the floor shadow and the props behind. */
internal fun Cel.bitto(s: Stance, shut: Boolean = false) {
    val b = s.beat
    floorShadow(47f, 92.5f, 28f - b.hop, 3f)
    s.behind(this)
    rise = b.hop
    cloak(b.feet)
    s.left?.let { (x, y) -> sleeve(30f, 57f, x, y) }
    hood(s.bendX, s.bendY, s.tipX, s.tipY + b.bob)
    face(s.face, shut, s.mouth)
    paint(oval(48f, 55.5f, 3.4f, 2.6f), Mat.Gold, bevel = 2.4f, metal = true, cast = 1f)
    lantern(s.lamp, s.glow, b.sway, b.flame)
    s.front(this)
    rise = 0f
}

// Props -----------------------------------------------------------------------------------------------------------------------------

/** A worried drop by the hood. */
private fun Cel.drop(x: Float, y: Float) {
    paint(oval(x, y + 5f, 4.6f) or poly(x - 3.8f, y + 3f, x, y - 3f, x + 3.8f, y + 3f), Mat.Cream, bevel = 3f, lift = .4f, cast = 0f)
}

/** A gold "!" with its top at ([x], [y]). */
private fun Cel.bang(x: Float, y: Float) {
    val r = if (fine) 1.8f else 2.2f
    inkLine(r, x, y, x, y + 9f, m = Mat.Gold, t = 4)
    decal(oval(x, y + 14f, r + .4f), Mat.Gold, 4)
}

/** The sleeper's Zs, [rise] units higher as they float up. */
private fun Cel.zzz(rise: Float = 0f) {
    fun z(x: Float, y: Float, s: Float, r: Float) = inkLine(r, x, y - rise, x + s, y - rise, x, y + s - rise, x + s, y + s - rise, m = Mat.GemGrey, t = 4)
    if (fine) { z(72f, 18f, 4f, .7f); z(79f, 9f, 6f, .9f); z(87f, 1.5f, 7f, 1.1f) } else z(81f, 3f, 10f, 1.6f)
}

/** A cloud with a pink line through it, [drift] units to the right. */
private fun Cel.cloud(drift: Float = 0f) {
    val d = drift
    paint(oval(78f + d, 15f, 5f, 5f) or oval(85f + d, 10f, 7f, 7f) or oval(91f + d, 14f, 4.5f, 5.5f) or box(73f + d, 13f, 95f + d, 20f, round = 3f), Mat.Cream, bevel = 3f, grad = .3f, lift = -.3f, cast = 0f)
    paint(limb(76f + d, 22f, 92f + d, 3.5f, 1.9f), Mat.Blush, bevel = 1.6f, cast = 0f)
}

/** A gold question mark. */
private fun Cel.question(x: Float, y: Float) {
    val r = if (fine) 1.8f else 2.2f
    inkLine(r, x - 4f, y + 3f, x - 2.5f, y, x + 2.5f, y, x + 4f, y + 3f, x + 4f, y + 6f, x, y + 9f, x, y + 12f, m = Mat.Gold, t = 4)
    decal(oval(x, y + 16.5f, r + .4f), Mat.Gold, 4)
}

/** Confetti, [fall] units further down; pieces that fall past the shoulders start again at the top. */
private fun Cel.confetti(fall: Float = 0f) {
    val bits = listOf(
        Triple(6f, 16f, Mat.Blush), Triple(16f, 7f, Mat.Gold), Triple(30f, 4f, Mat.Teal), Triple(3f, 28f, Mat.Teal), Triple(66f, 5f, Mat.Blush),
        Triple(91f, 52f, Mat.Gold), Triple(70f, 18f, Mat.Teal), Triple(12f, 22f, Mat.Gold), Triple(56f, 4f, Mat.Gold), Triple(4f, 40f, Mat.Blush),
    )
    bits.forEachIndexed { i, (x, y0, m) ->
        val y = if (fall == 0f) y0 else (y0 + fall * (1 + i % 2)).let { if (it > 54f) it - 52f else it }
        val (w, h) = if (i % 3 == 0) 2f to 4f else if (i % 3 == 1) 4f to 2f else 3f to 3f
        decal(box(x, y, x + w, y + h), m, 3); decal(box(x, y, x + w, y + 1f), m, 5)
    }
}

/** An empty team card: six dashed places and a plus. */
private fun Cel.teamCard(x: Float, y: Float) {
    paint(box(x, y, x + 23f, y + 32f, cut = 2f), Mat.Cream, bevel = 1.6f, grad = .2f, lift = .3f)
    decal(box(x + 3f, y + 3f, x + 20f, y + 6f), Mat.Teal, 3)
    for (j in 0..2) for (i in 0..1) {
        val a = x + 3.5f + i * 8.5f; val b = y + 8.5f + j * 7.5f
        decal(box(a, b, a + 7f, b + 6f), Mat.Cream, 1); decal(box(a + 1f, b + 1f, a + 6f, b + 5f), Mat.Cream, 3)
        if (fine && i == 0 && j == 0) { decal(box(a + 3f, b + 1.5f, a + 4f, b + 4.5f), Mat.Teal, 3); decal(box(a + 2f, b + 2.5f, a + 5f, b + 3.5f), Mat.Teal, 3) }
    }
}
