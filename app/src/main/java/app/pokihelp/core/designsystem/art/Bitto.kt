package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly

/** Mascot poses. */
enum class BittoPose { Idle, Happy, Thinking, Sleeping, Error, Celebrating, Searching, NoResults, Offline, NoTeams }

/**
 * Bitto, the app's robot, drawn in code at two sizes: [SMALL] with a sturdier build for small boxes, and [FULL]. Callers use the
 * small frame; [HdTwins] swaps the full one in where it fits. Each frame is drawn the first time it is shown, then kept.
 */
object Bitto {
    internal const val SMALL = 48
    internal const val FULL = 96

    private class Frame(val pose: BittoPose, val shut: Boolean) {
        val id = "bitto_${pose.name}" + if (shut) "_blink" else ""
        val small by lazy { vector(id, pixels(stance(pose), SMALL, shut)) }
        val full by lazy { vector(id + "_full", pixels(stance(pose), FULL, shut)) }
    }

    private val open = BittoPose.entries.map { Frame(it, shut = false) }
    private val shut = listOf(BittoPose.Idle, BittoPose.Thinking, BittoPose.Searching).map { Frame(it, shut = true) }

    val idle: ImageVector get() = art(BittoPose.Idle)

    internal fun art(pose: BittoPose): ImageVector = open[pose.ordinal].small
    internal fun blink(pose: BittoPose): ImageVector? = shut.firstOrNull { it.pose == pose }?.small

    internal fun isFrame(art: ImageVector) = art.name.startsWith("bitto_")

    /** The full-size twin of the small frame [art]; null for any other art. */
    internal fun fullOf(art: ImageVector): ImageVector? = (open + shut).firstOrNull { it.id == art.name }?.full

    /** ARGB pixels of [s] on a [size] x [size] canvas. */
    internal fun pixels(s: Stance, size: Int, shut: Boolean = false): Array<IntArray> = Cel(size).apply { bitto(s, shut) }.argb()

    private fun vector(name: String, px: Array<IntArray>): ImageVector {
        val ids = HashMap<Int, Char>() // one private character per colour, for PixelArt's grid
        val rows = px.map { row -> String(CharArray(row.size) { x -> if (row[x] == 0) '.' else ids.getOrPut(row[x]) { '\uE000' + ids.size } }) }
        return PixelArt.grid(name, rows, ids.entries.associate { (argb, ch) -> ch to Color(argb) })
    }
}

val BittoPose.art: ImageVector get() = Bitto.art(this)

/** The 120ms blink frame of the poses with an open eye; null for the rest, which never blink. */
val BittoPose.blinkArt: ImageVector? get() = Bitto.blink(this)

/** Where an arm goes: elbow, wrist, then the hand. [front] draws the hand over the head and chest. */
internal class Reach(val ex: Float, val ey: Float, val hx: Float, val hy: Float, val hand: HandPose, val deg: Float = 0f, val front: Boolean = false)

/**
 * Everything that changes from pose to pose (and, later, from frame to frame); the body stays the same. [gem] is the mood the 14
 * glows in, [tip] the antenna's, at ([tipX], [tipY]) on the full-size canvas.
 */
internal class Stance(
    val face: FacePose, val left: Reach = REST_LEFT, val right: Reach = REST_RIGHT, val gem: Mat = Mat.Gem, val tip: Mat = gem,
    val tail: FloatArray = TAIL, val tipX: Float = 63f, val tipY: Float = 5f,
    val behind: Cel.() -> Unit = {}, val held: Cel.() -> Unit = {},
)

private val REST_LEFT = Reach(24f, 60f, 21f, 69f, HandPose.Rest, 8f)
private val REST_RIGHT = Reach(70f, 60f, 73f, 69f, HandPose.Rest, -8f)
private val HIP_LEFT = Reach(18f, 60f, 26f, 67f, HandPose.Hip, front = true)
private val TAIL = floatArrayOf(44f, 50f, 57f, 57f, 67f, 67f, 79f, 66f, 88f, 78f)
private val TAIL_LEFT = floatArrayOf(44f, 50f, 34f, 57f, 25f, 66f, 14f, 65f, 6f, 76f)
private val TAIL_DOWN = floatArrayOf(52f, 50f, 63f, 58f, 69f, 70f, 70f, 84f)

internal fun stance(pose: BittoPose): Stance = when (pose) {
    BittoPose.Idle -> Stance(FacePose.Wink, right = Reach(73f, 59f, 79f, 49f, HandPose.Point))
    BittoPose.Happy -> Stance(FacePose.Happy, left = HIP_LEFT, right = Reach(74f, 61f, 81f, 54f, HandPose.ThumbUp))
    BittoPose.Thinking -> Stance(
        FacePose.Ponder, left = HIP_LEFT, right = Reach(77f, 64f, 69f, 54f, HandPose.Fist, -30f, front = true),
        behind = { if (fine) bead(75f, 13f, 2f); bead(82f, 9f, 2.6f); bead(90f, 5f, 3.6f) },
    )
    BittoPose.Sleeping -> Stance(FacePose.Asleep, tip = Mat.GemGrey, tail = TAIL_DOWN, behind = { zzz() })
    BittoPose.Error -> Stance(
        FacePose.Error, gem = Mat.GemRed,
        left = Reach(23f, 64f, 16f, 59f, HandPose.Open, -24f), right = Reach(71f, 64f, 78f, 59f, HandPose.Open, 24f),
    )
    BittoPose.Celebrating -> Stance(
        FacePose.Cheer, gem = Mat.GemGold,
        left = Reach(19f, 57f, 12f, 47f, HandPose.Open, -6f), right = Reach(75f, 57f, 82f, 47f, HandPose.Open, 6f),
        tail = floatArrayOf(46f, 50f, 60f, 58f, 70f, 66f, 81f, 62f, 91f, 70f), behind = { confetti() },
    )
    BittoPose.Searching -> Stance(FacePose.Look, left = HIP_LEFT, right = Reach(73f, 61f, 81f, 56f, HandPose.Fist), behind = { magnifier(81f, 50f, 82f, 31f, 9f) })
    BittoPose.NoResults -> Stance(FacePose.Worried, left = Reach(23f, 61f, 18f, 67f, HandPose.Rest, 6f), behind = { magnifier(18f, 70f, 12f, 83f, 8f) })
    BittoPose.Offline -> Stance(FacePose.Dim, gem = Mat.GemGrey, tail = TAIL_DOWN, behind = { cloud() })
    BittoPose.NoTeams -> Stance(FacePose.Happy, tail = TAIL_LEFT, right = Reach(71f, 63f, 77f, 66f, HandPose.Fist, front = true), held = { teamCard(69f, 34f) })
}

/** Bitto in [s]; [shut] closes his eyes for a blink. The small canvas gets a sturdier build: bigger head and eyes, thicker limbs, less trim. */
internal fun Cel.bitto(s: Stance, shut: Boolean = false) {
    floorShadow(47f, 92.5f, 26f, 3f)
    s.behind(this)
    if (fine) ribbon(s.tail, 7f, 10f, Mat.Gold, Mat.Scarf) else ribbon(s.tail, 8f, 9f, Mat.Gold, trim = false, notch = 1f)
    legs()
    arm(31f, 54f, s.left.ex, s.left.ey, s.left.hx, s.left.hy, if (fine) 3.8f else 4.6f)
    arm(63f, 54f, s.right.ex, s.right.ey, s.right.hx, s.right.hy, if (fine) 3.8f else 4.6f)
    if (!s.left.front) reach(s.left, false)
    if (!s.right.front) reach(s.right, true)
    chest(s.gem)
    head(s, shut)
    s.held(this)
    if (s.left.front) reach(s.left, false)
    if (s.right.front) reach(s.right, true)
}

private fun Cel.reach(r: Reach, right: Boolean) {
    val scale = when (r.hand) { HandPose.Rest -> .82f; HandPose.Hip -> .86f; HandPose.Open -> .86f; else -> .95f } * if (fine) 1f else 1.12f
    val up = r.hand != HandPose.Rest && r.hand != HandPose.Hip
    hand(r.hand, if (r.hand == HandPose.Hip) r.hx + 5f else r.hx, if (up) r.hy - 1.5f else r.hy + 1f, scale, r.deg, flip = right)
}

private fun Cel.legs() {
    for (d in intArrayOf(-1, 1)) {
        val k = d.toFloat()
        if (fine) paint(limb(47f + k * 5f, 71f, 47f + k * 8f, 84f, 3.4f), Mat.Steel, bevel = 3.6f)
        boot(47f + k * 9f, 92f, if (fine) 16f else 18f, if (fine) 11f else 12f, k, Mat.Plum)
        paint(oval(47f + k * 7f, 78f, if (fine) 4.6f else 5.4f, 4.2f), Mat.Violet, bevel = 4f)
    }
    paint(poly(37f, 69f, 57f, 69f, 58f, 73f, 51f, 75f, 47f, 80f, 43f, 75f, 36f, 73f, round = .6f), Mat.Plum, bevel = 2.4f)
}

/** The chest with the crystal 14 behind its gold-rimmed window, the belt and the shoulder guards. */
private fun Cel.chest(gem: Mat) {
    paint(poly(30f, 47f, 64f, 47f, 63f, 58f, 60f, 70f, 34f, 70f, 31f, 58f, round = 1.5f), Mat.Plum, bevel = 4f)
    if (fine) paint(box(36f, 68f, 58f, 72f, cut = 1f), Mat.Gold, bevel = 2f, metal = true, cast = 1f)
    val window = poly(34f, 49f, 60f, 49f, 60f, 65f, 57f, 69f, 37f, 69f, 34f, 65f, round = 1f)
    if (fine) {
        paint(window, Mat.Gold, bevel = 2f, metal = true, cast = 0f)
        paint(window.grown(-1.8f), Mat.Glass, bevel = 1f, grad = 0f, cast = 0f) { _, y, _ -> 2f + (y - 50f) / 18f }
    }
    for (d in intArrayOf(-1, 1)) if (fine) pauldron(47f + d * 17f, 52f) else paint(oval(47f + d * 18f, 53f, 7f, 6f), Mat.Violet, bevel = 6f, lift = .2f)
    fourteen(47f, if (fine) 55f else 56f, gem)
}

private fun Cel.head(s: Stance, shut: Boolean) {
    if (fine) {
        paint(box(41f, 42f, 53f, 50f), Mat.Steel, bevel = 4f)
        block(25f, 18f, 67f, 46f, 7.5f, 5f, 4f, Mat.Plum)
        crest(46f, 24f, 18f, 5f, 4f)
        antenna(51f, 15f, 51f + (s.tipX - 51f) * .35f, 15f - (15f - s.tipY) * .5f, s.tipX, s.tipY, 4f, s.tip)
        hub(24f, 32f, 6f, 4f); hub(72f, 30f, 6f, 4f)
        screen(
            poly(34f, 23f, 58f, 23f, 64f, 28f, 64f, 36f, 57f, 43f, 35f, 43f, 28f, 36f, 28f, 28f, round = 1f),
            poly(35.5f, 25.5f, 56.5f, 25.5f, 61.5f, 29.5f, 61.5f, 35f, 56f, 40.5f, 36f, 40.5f, 30.5f, 35f, 30.5f, 29.5f, round = 1f),
        )
        face(s.face, 46f, 32f, 9f, 8f, 10f, shut)
        collar(33f, 62f, 48f, 6.4f, 37f, Mat.Gold)
        knot(37f, 50f, 3.4f, Mat.Gold)
    } else {
        block(20f, 18f, 70f, 50f, 8f, 4f, 2f, Mat.Plum)
        antenna(50f, 16f, 54f, 11f, 62f, 6f, 4f, s.tip)
        paint(box(18f, 28f, 22f, 40f, round = 1f), Mat.Gold, bevel = 2f, cast = 0f); paint(box(72f, 28f, 76f, 40f, round = 1f), Mat.Gold, bevel = 2f, cast = 0f)
        screen(box(24f, 21f, 68f, 47f, cut = 6f), box(26f, 23f, 66f, 45f, cut = 5f))
        face(s.face, 46f, 33f, 10f, 10f, 12f, shut)
        paint(box(34f, 49f, 62f, 55f, round = 2.5f), Mat.Gold, bevel = 3.4f, grad = .6f)
    }
}

// Props -----------------------------------------------------------------------------------------------------------------------------

private fun Cel.bead(x: Float, y: Float, r: Float) = paint(oval(x, y, r + .4f), Mat.Gold, bevel = r, metal = true, cast = 0f)

/** From the grip at ([x], [y]) to a lens of radius [r] at ([lx], [ly]): gold rim, pale glass with a glint. */
private fun Cel.magnifier(x: Float, y: Float, lx: Float, ly: Float, r: Float) {
    paint(limb(x, y, lx, ly, 2.2f), Mat.Steel, bevel = 2.2f)
    paint(oval(lx, ly, r), Mat.Gold, bevel = 2.2f, metal = true)
    paint(oval(lx, ly, r - 2f), Mat.Gem, bevel = 2f, grad = -.9f, lift = .4f, cast = 0f)
    decal(limb(lx - r * .34f, ly - r * .05f, lx - r * .05f, ly - r * .34f, 1f), Mat.Gem, 6)
}

private fun Cel.zzz() {
    fun z(x: Float, y: Float, s: Float, w: Float) { for (p in listOf(floatArrayOf(x, y, x + s, y), floatArrayOf(x + s, y, x, y + s), floatArrayOf(x, y + s, x + s, y + s))) glowLine(w, 3, *p, m = Mat.Gem) }
    if (fine) z(75.5f, 17.5f, 3f, .6f)
    z(80.5f, if (fine) 9.5f else 13.5f, 5f, .8f); z(87.5f, 1.5f, 6f, 1.1f)
}

private fun Cel.cloud() {
    paint(oval(76f, 15f, 5f, 5f) or oval(83f, 10f, 7f, 7f) or oval(90f, 14f, 5f, 6f) or box(71f, 13f, 95f, 20f, round = 3f), Mat.Glove, bevel = 3f, grad = .3f, lift = .1f, cast = 0f)
    paint(limb(75f, 22f, 91f, 4f, 1.9f), Mat.GemRed, bevel = 1.6f, cast = 0f)
}

private fun Cel.confetti() {
    val bits = listOf(
        Triple(6f, 16f, Mat.Blush), Triple(16f, 7f, Mat.Gold), Triple(30f, 5f, Mat.Gem), Triple(3f, 24f, Mat.Gem), Triple(76f, 6f, Mat.Blush),
        Triple(88f, 12f, Mat.Gold), Triple(91f, 20f, Mat.Violet), Triple(15f, 20f, Mat.Violet), Triple(80f, 18f, Mat.Gem), Triple(42f, 8f, Mat.Gold),
    )
    bits.forEachIndexed { i, (x, y, m) ->
        val (w, h) = if (i % 3 == 0) 2f to 4f else if (i % 3 == 1) 4f to 2f else 3f to 3f
        decal(box(x, y, x + w, y + h), m, 3); decal(box(x, y, x + w, y + 1f), m, 5)
    }
}

/** An empty team card: six dashed places and a plus. */
private fun Cel.teamCard(x: Float, y: Float) {
    paint(box(x, y, x + 24f, y + 33f, cut = 2f), Mat.Violet, bevel = 1.6f, grad = .2f)
    paint(box(x + 2.5f, y + 2.5f, x + 21.5f, y + 30.5f, cut = 1f), Mat.Glove, bevel = 1f, grad = .2f, cast = 0f, outline = false)
    decal(box(x + 4f, y + 4f, x + 15f, y + 6f), Mat.Gold, 3)
    for (j in 0..2) for (i in 0..1) {
        val a = x + 4f + i * 9f; val b = y + 8f + j * 7f
        decal(box(a, b, a + 7f, b + 6f), Mat.Glove, 2); decal(box(a + 1f, b + 1f, a + 6f, b + 5f), Mat.Glove, 3)
        if (fine) { decal(box(a + 3f, b + 1f, a + 4f, b + 5f), Mat.Violet, 3); decal(box(a + 2f, b + 2f, a + 5f, b + 4f), Mat.Violet, 3) }
    }
}
