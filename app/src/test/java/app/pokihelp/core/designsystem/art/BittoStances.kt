package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly

/** ARGB pixels of [s] on a [size] x [size] canvas: 96, or 48 for the sturdier small build. */
internal fun bittoPixels(s: Stance, size: Int, shut: Boolean = false): Pixels = Cel(size).apply { bitto(s, shut) }.argb()

/**
 * Everything that changes from pose to pose; the body stays the same. [glow] is the mood the lantern glows in, [lamp] where it is
 * held, and the hood's point bends at ([bendX], [bendY]) to its tassel at ([tipX], [tipY]).
 */
internal class Stance(
    val face: FacePose, val glow: Mat = Mat.GemGold, val lamp: Lamp = LAMP_HANG,
    val bendX: Float = 22f, val bendY: Float = 10f, val tipX: Float = 10f, val tipY: Float = 14f,
    val wave: Boolean = false, val behind: Cel.() -> Unit = {}, val front: Cel.() -> Unit = {},
)

private val LAMP_HANG = Lamp(84f, 73.5f, Hold.Hang)
private val LAMP_UP = Lamp(84f, 31.5f, Hold.Lift)
private const val UP_BEND_X = 38f
private const val UP_BEND_Y = 7f
private const val UP_TIP_X = 39.5f
private const val UP_TIP_Y = 3.5f

internal fun stance(pose: BittoPose): Stance = when (pose) {
    BittoPose.Idle -> Stance(FacePose.Calm)
    BittoPose.Happy -> Stance(
        FacePose.Happy, Mat.Lamp, LAMP_UP, UP_BEND_X, UP_BEND_Y, UP_TIP_X, UP_TIP_Y,
        behind = { twinkle(91f, 6f, 3.5f); twinkle(12f, 31f, 3.5f); decal(oval(91.5f, 49f, 1.4f), Mat.Lamp, 4); decal(oval(82f, 50f, 1.2f), Mat.Lamp, 4) },
    )
    BittoPose.Thinking -> Stance(FacePose.Ponder, Mat.Lamp, Lamp(80f, 28.5f, Hold.Lift), behind = { decal(oval(89f, 47f, 1.4f), Mat.Lamp, 4) })
    BittoPose.Sleeping -> Stance(FacePose.Asleep, Mat.GemGrey, Lamp(83f, 77.5f, Hold.Rest), 20f, 15f, 9f, 24f, behind = { zzz() })
    BittoPose.Error -> Stance(FacePose.Error, Mat.Blush, Lamp(81f, 81.5f, Hold.Hang), behind = { drop(13.5f, 30f) })
    BittoPose.Celebrating -> Stance(
        FacePose.Cheer, Mat.Lamp, LAMP_UP, UP_BEND_X, UP_BEND_Y, UP_TIP_X, UP_TIP_Y, wave = true, behind = { confetti() },
    )
    BittoPose.Searching -> Stance(
        FacePose.Look, Mat.Lamp, Lamp(84f, 46f, Hold.Hang),
        behind = { twinkle(68f, 10f, 2.6f, Mat.Lamp); decal(oval(92f, 22f, 1.4f), Mat.Lamp, 5); decal(oval(64f, 24f, 1.2f), Mat.Lamp, 4) },
    )
    BittoPose.NoResults -> Stance(FacePose.Worried, Mat.Blush, Lamp(83f, 78f, Hold.Hang), behind = { question(84f, 8f) })
    BittoPose.Offline -> Stance(FacePose.Dim, Mat.GemGrey, LAMP_HANG, 21f, 14f, 9f, 21f, behind = { cloud() })
    BittoPose.NoTeams -> Stance(FacePose.Happy, behind = { teamCard(71f, 8f) })
    // The 8 mascot moods borrow the closest stance until their own art comes in Task 2 (they are in UNDRAWN meanwhile).
    BittoPose.Wave -> stance(BittoPose.Happy)
    BittoPose.Surprised -> stance(BittoPose.Searching)
    BittoPose.Proud -> stance(BittoPose.Idle)
    BittoPose.Worried -> stance(BittoPose.NoResults)
    BittoPose.Cheering -> stance(BittoPose.Celebrating)
    BittoPose.Confused -> stance(BittoPose.Thinking)
    BittoPose.Yawn -> stance(BittoPose.Sleeping)
    BittoPose.Determined -> stance(BittoPose.Idle)
}

/** Moods with no art of their own yet, so they have no frames to ship or compare. Task 2 draws them and empties this set. */
internal val UNDRAWN = setOf(BittoPose.Wave, BittoPose.Surprised, BittoPose.Proud, BittoPose.Worried, BittoPose.Cheering, BittoPose.Confused, BittoPose.Yawn, BittoPose.Determined)

/** Wardeko in [s]; [shut] closes the eyes for a blink. */
internal fun Cel.bitto(s: Stance, shut: Boolean = false) {
    floorShadow(47f, 92.5f, 28f, 3f)
    s.behind(this)
    cloak()
    if (s.wave) sleeve(30f, 57f, 13f, 38f)
    hood(s.bendX, s.bendY, s.tipX, s.tipY)
    face(s.face, shut)
    paint(oval(48f, 55.5f, 3.4f, 2.6f), Mat.Gold, bevel = 2.4f, metal = true, cast = 1f)
    lantern(s.lamp, s.glow)
    s.front(this)
}

// Props -----------------------------------------------------------------------------------------------------------------------------

/** A worried drop by the hood. */
private fun Cel.drop(x: Float, y: Float) {
    paint(oval(x, y + 5f, 4.6f) or poly(x - 3.8f, y + 3f, x, y - 3f, x + 3.8f, y + 3f), Mat.Cream, bevel = 3f, lift = .4f, cast = 0f)
}

private fun Cel.zzz() {
    fun z(x: Float, y: Float, s: Float, r: Float) = inkLine(r, x, y, x + s, y, x, y + s, x + s, y + s, m = Mat.GemGrey, t = 4)
    if (fine) { z(72f, 18f, 4f, .7f); z(79f, 9f, 6f, .9f); z(87f, 1.5f, 7f, 1.1f) } else z(81f, 3f, 10f, 1.6f)
}

/** A cloud with a pink line through it. */
private fun Cel.cloud() {
    paint(oval(78f, 15f, 5f, 5f) or oval(85f, 10f, 7f, 7f) or oval(91f, 14f, 4.5f, 5.5f) or box(73f, 13f, 95f, 20f, round = 3f), Mat.Cream, bevel = 3f, grad = .3f, lift = -.3f, cast = 0f)
    paint(limb(76f, 22f, 92f, 3.5f, 1.9f), Mat.Blush, bevel = 1.6f, cast = 0f)
}

/** A gold question mark. */
private fun Cel.question(x: Float, y: Float) {
    val r = if (fine) 1.8f else 2.2f
    inkLine(r, x - 4f, y + 3f, x - 2.5f, y, x + 2.5f, y, x + 4f, y + 3f, x + 4f, y + 6f, x, y + 9f, x, y + 12f, m = Mat.Gold, t = 4)
    decal(oval(x, y + 16.5f, r + .4f), Mat.Gold, 4)
}

private fun Cel.confetti() {
    val bits = listOf(
        Triple(6f, 16f, Mat.Blush), Triple(16f, 7f, Mat.Gold), Triple(30f, 4f, Mat.Teal), Triple(3f, 28f, Mat.Teal), Triple(66f, 5f, Mat.Blush),
        Triple(91f, 52f, Mat.Gold), Triple(70f, 18f, Mat.Teal), Triple(12f, 22f, Mat.Gold), Triple(56f, 4f, Mat.Gold), Triple(4f, 40f, Mat.Blush),
    )
    bits.forEachIndexed { i, (x, y, m) ->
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
