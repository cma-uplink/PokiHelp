package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly
import app.pokihelp.core.designsystem.art.CelShape.Companion.star

/** Three idle poses for the owner to choose from (Champion Bitto spec, order step 1). Only the chosen one stays. */
internal enum class ChampionOption(val draw: Cel.() -> Unit) { A(Cel::compact), B(Cel::heroic), C(Cel::sleek) }

/** A: compact and cute. A big head, a small body, a wave, a round star medal. */
private fun Cel.compact() {
    floorShadow(47f, 92f, 29f, 3.4f)
    ribbon(floatArrayOf(34f, 64f, 24f, 67f, 15f, 62f, 5f, 67f), 8f, 11f)
    paint(limb(38f, 76f, 37f, 84f, 3.6f), Mat.Steel, bevel = 4f)
    paint(limb(55f, 76f, 56f, 84f, 3.6f), Mat.Steel, bevel = 4f)
    boot(37f, 92f, 17f, 9f, -1f)
    boot(56f, 92f, 17f, 9f, 1f)
    paint(poly(31f, 62f, 62f, 62f, 63f, 74f, 57f, 82f, 36f, 82f, 30f, 74f, round = 2f), Mat.Violet, bevel = 5f)
    arm(31f, 67f, 23f, 71f, 19f, 76f, 4.2f)
    hand(HandPose.Rest, 18f, 77f, .86f, 12f)
    head(16f, 21f, 72f, 60f, 5.5f, 6f, 5f)
    antenna(47f, 18f, 47f, 12f, 47f, 7f, 5f)
    hub(15f, 41f, 6f, 4f)
    hub(77f, 39f, 6f, 4f)
    screen(box(20f, 26f, 68f, 56f, 5.5f, 1.5f), box(23f, 29f, 65f, 53f, 4f, 1.5f))
    face(FacePose.Calm, 44f, 40f, 11f, 8f, 12f)
    collar(26f, 67f, 62f, 9f, 34f)
    knot(34f, 65f, 4.6f)
    medal(48f, 72f, 7f)
    arm(64f, 68f, 73f, 72f, 80f, 66f, 4.2f)
    hand(HandPose.Open, 82f, 65f, .9f, 8f)
}

/** B: heroic. Broad chest, a big wind-blown scarf, a fist on the hip and a thumbs up, a star shield. */
private fun Cel.heroic() {
    floorShadow(49f, 92f, 31f, 3.4f)
    ribbon(floatArrayOf(44f, 52f, 30f, 55f, 18f, 50f, 7f, 57f), 8f, 12f, lift = -.7f, phase = 1f)
    ribbon(floatArrayOf(44f, 50f, 29f, 52f, 19f, 41f, 16f, 28f, 8f, 16f), 10f, 14f)
    paint(limb(42f, 72f, 37f, 82f, 4f), Mat.Steel, bevel = 4f)
    paint(limb(56f, 72f, 61f, 82f, 4f), Mat.Steel, bevel = 4f)
    boot(35f, 92f, 19f, 14f, -1f)
    boot(63f, 92f, 19f, 14f, 1f)
    paint(poly(39f, 67f, 59f, 67f, 61f, 74f, 54f, 79f, 44f, 79f, 37f, 74f, round = 1.5f), Mat.Plum, bevel = 3f)
    paint(poly(28f, 50f, 70f, 50f, 71f, 57f, 61f, 70f, 37f, 70f, 27f, 57f, round = 2f), Mat.Violet, bevel = 5f)
    belt(37f, 61f, 70f, 4f)
    arm(28f, 56f, 17f, 64f, 27f, 70f, 4.6f)
    hand(HandPose.Hip, 33f, 71f, .9f)
    if (!bust) {
        arm(70f, 56f, 79f, 64f, 85f, 56f, 4.6f)
        hand(HandPose.ThumbUp, 86f, 54f, 1f, 0f, flip = true)
    }
    head(24f, 14f, 70f, 48f, 5f, 5.5f, 4.5f)
    antenna(50f, 12f, 50f, 8f, 53f, 5f, 4f)
    hub(23f, 32f, 6f, 4f)
    hub(75f, 30f, 6f, 4f)
    screen(box(28f, 18f, 66f, 44f, 5f, 1.2f), box(31f, 21f, 63f, 41f, 3.8f, 1.2f))
    face(FacePose.Determined, 47f, 30f, 9f, 8f, 12f)
    for (x in floatArrayOf(28f, 70f)) hub(x, 56f, 6.4f)
    collar(29f, 69f, 50f, 10f, 37f)
    knot(37f, 54f, 5f)
    shield(50f, 63f, 8f)
}

/** C: sleek. Slimmer and taller, a long antenna, a visor, armour trim on shoulders, forearms and knees, a gold scarf, a wink. */
private fun Cel.sleek() {
    floorShadow(47f, 92.5f, 26f, 3f)
    ribbon(floatArrayOf(44f, 50f, 57f, 57f, 67f, 67f, 79f, 66f, 88f, 78f), 7f, 10f, Mat.Gold, Mat.Scarf)
    for (d in intArrayOf(-1, 1)) {
        paint(limb(47f + d * 5f, 68f, 47f + d * 8f, 84f, 3.4f), Mat.Steel, bevel = 3.6f)
        boot(47f + d * 9f, 92f, 16f, 13f, d.toFloat(), Mat.Plum)
        paint(oval(47f + d * 7f, 76f, 4.6f, 4.2f), Mat.Violet, bevel = 4f)
    }
    paint(box(40f, 60f, 54f, 69f), Mat.Steel, bevel = 5f)
    if (fine) for (k in 0..1) seam(41f, 65f + k * 2f, 53f, 65f + k * 2f, Mat.Steel)
    paint(poly(37f, 67f, 57f, 67f, 58f, 71f, 51f, 73f, 47f, 78f, 43f, 73f, 36f, 71f, round = .6f), Mat.Plum, bevel = 2.4f)
    paint(box(37f, 66f, 57f, 70f, cut = 1f), Mat.Gold, bevel = 2f, metal = true, cast = 1f)
    paint(poly(31f, 48f, 63f, 48f, 62f, 56f, 55.5f, 65f, 38.5f, 65f, 32f, 56f, round = 1.5f), Mat.Plum, bevel = 4f)
    paint(poly(37f, 49f, 57f, 49f, 54f, 60f, 47f, 65f, 40f, 60f, round = 1f), Mat.Violet, bevel = 2.5f, cast = 0f)
    arm(31f, 54f, 24f, 60f, 21f, 69f, 3.8f)
    hand(HandPose.Rest, 20.5f, 70f, .82f, 8f)
    if (!bust) {
        arm(63f, 54f, 73f, 59f, 79f, 49f, 3.8f)
        hand(HandPose.Point, 80f, 47f, 1f, 0f, flip = true)
    }
    for (d in intArrayOf(-1, 1)) pauldron(47f + d * 17f, 52f)
    paint(box(41f, 42f, 53f, 50f), Mat.Steel, bevel = 4f)
    head(25f, 18f, 67f, 46f, 7.5f, 5f, 4f, Mat.Plum)
    crest(46f, 24f, 18f, 5f, 4f)
    antenna(51f, 15f, 55f, 10f, 63f, 5f, 4f)
    hub(24f, 32f, 6f, 4f)
    hub(72f, 30f, 6f, 4f)
    screen(poly(34f, 23f, 58f, 23f, 64f, 28f, 64f, 36f, 57f, 43f, 35f, 43f, 28f, 36f, 28f, 28f, round = 1f), poly(35.5f, 25.5f, 56.5f, 25.5f, 61.5f, 29.5f, 61.5f, 35f, 56f, 40.5f, 36f, 40.5f, 30.5f, 35f, 30.5f, 29.5f, round = 1f))
    face(FacePose.Wink, 46f, 32f, 9f, 8f, 10f)
    collar(33f, 62f, 49f, 7.4f, 43f, Mat.Gold)
    knot(43f, 52f, 3.8f, Mat.Gold)
    coreHex(48f, 60f, 5f)
}

/** The cartridge head: a block with gold rivets in three corners of its face. */
private fun Cel.head(x0: Float, y0: Float, x1: Float, y1: Float, cut: Float, dx: Float, dy: Float, m: Mat = Mat.Violet) {
    block(x0, y0, x1, y1, cut, dx, dy, m)
    if (fine) for ((x, y) in listOf(x0 + cut to y1 - cut, x1 - cut to y1 - cut, x1 - cut to y0 + cut)) {
        decal(box(x - 1f, y - 1f, x + 1f, y + 1f), Mat.Gold, 2)
        decal(box(x - 1f, y - 1f, x, y), Mat.Gold, 5)
    }
}

private fun Cel.belt(x0: Float, x1: Float, y: Float, h: Float) {
    paint(box(x0, y - h / 2, x1, y + h / 2, cut = .8f), Mat.Gold, bevel = 1.8f, metal = true, cast = 1f)
}

/** A round medal: the energy core is a glowing star. */
private fun Cel.medal(x: Float, y: Float, r: Float) {
    paint(oval(x, y, r), Mat.Gold, bevel = 2.4f, metal = true)
    decal(oval(x, y, r - 1.9f), Mat.Plum, 1)
    decal(star(x, y + .6f, r - 1.6f, r * .40f), Mat.Glow, 3)
    decal(star(x, y + .3f, r - 3.2f, r * .30f), Mat.Glow, 5)
}

/** A shield with a glowing B. */
private fun Cel.shield(x: Float, y: Float, r: Float) {
    fun s(k: Float) = poly(x - r * k, y - r * .9f * k, x, y - r * 1.1f * k, x + r * k, y - r * .9f * k, x + r * .95f * k, y + r * .35f * k, x, y + r * 1.2f * k, x - r * .95f * k, y + r * .35f * k, round = .6f)
    paint(s(1f), Mat.Gold, bevel = 2.2f, metal = true)
    decal(s(.74f), Mat.Plum, 1)
    if (!fine) return core(x, y, r * .45f)
    val b = listOf("#####.", "##..##", "##..##", "#####.", "##..##", "##..##", "#####.")
    b.forEachIndexed { j, row -> row.forEachIndexed { i, c -> if (c == '#') decal(box(x - 3f + i, y - 4f + j, x - 2f + i, y - 3f + j), Mat.Glow, if (j < 3) 5 else if (j < 5) 4 else 3) } }
}

private fun Cel.coreHex(x: Float, y: Float, r: Float) {
    fun s(k: Float) = poly(x - r * .6f * k, y - r * k, x + r * .6f * k, y - r * k, x + r * 1.15f * k, y, x + r * .6f * k, y + r * k, x - r * .6f * k, y + r * k, x - r * 1.15f * k, y)
    paint(s(1f), Mat.Gold, bevel = 1.8f, metal = true)
    paint(s(.66f), Mat.Glow, bevel = 2.4f, grad = 1f, cast = 0f, outline = false)
    decal(box(x - 2f, y - 2f, x - 1f, y - 1f), Mat.Glow, 6)
}

/** A racing stripe from the visor over the top of the head; the top edge of the front face is at [ridge], the top runs back by ([dx], [dy]). */
private fun Cel.crest(x: Float, visor: Float, ridge: Float, dx: Float, dy: Float) {
    paint(poly(x - 3f, visor, x - 5f, ridge, x - 5f + dx, ridge - dy + 1f, x + 5f + dx, ridge - dy + 1f, x + 5f, ridge, x + 3f, visor), Mat.Gold, bevel = 1.6f, metal = true, cast = 0f)
    shift(limb(x - 3.6f, ridge + .5f, x + 3.4f, ridge + .5f, .6f), 2, Mat.Gold)
}

/** A shoulder guard: a violet dome on a gold rim. */
private fun Cel.pauldron(x: Float, y: Float) {
    val dome = oval(x, y, 8f, 7f) and box(x - 12, y - 12, x + 12, y + 4f)
    paint(dome, Mat.Violet, bevel = 6f, lift = .2f)
    paint(box(x - 8f, y + 1f, x + 8f, y + 4.5f, cut = 1f), Mat.Gold, bevel = 1.8f, metal = true, cast = 1.4f)
}
