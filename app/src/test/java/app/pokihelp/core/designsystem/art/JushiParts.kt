package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly
import kotlin.math.hypot

/**
 * Jushi (十四 "fourteen" / 重士 "heavy warrior"): a chibi guardian in heavy ink-navy armour, about 2.4 heads tall, with a rounded
 * great helm whose visor slit shows two gold eye glints, a short crimson plume, a crimson scarf, layered pauldrons, steel gauntlets
 * and sabatons, and a gold-rimmed kite shield as tall as his body bearing the lantern glyph (the Wardeko lantern). No weapon.
 * Drawn on the same 96-unit canvas as the old mascot, with the same [Cel] engine, so it ships at 96 and 48 pixels.
 *
 * Only the idle pose is drawn so far: the owner approves the look before the other poses are made.
 */
internal fun jushiIdlePixels(size: Int, shut: Boolean = false): Pixels = Cel(size).apply { jushiIdle(shut) }.argb()

private const val HX = 42f // the helm's centre line

/** The idle pose: shield planted on the floor at his left side, his left hand gripping its rim, the right arm at rest. */
internal fun Cel.jushiIdle(shut: Boolean = false, glow: Mat = Mat.GemGold) {
    floorShadow(47f, 92.5f, 33f, 3f)
    boots()
    tassets()
    torso()
    freeArm(19f, 73f)
    paint(limb(57f, 55f, 57.5f, 61f, 4.8f, 4.2f), Mat.Navy, bevel = 4f, grad = .3f) // the shield arm, behind the shield
    scarf()
    pauldron(24f, 51f, flip = false)
    pauldron(60f, 51f, flip = true)
    helm(shut)
    plume()
    shield(72f, 64f, glow)
    gauntlet(58.5f, 63.5f)
}

/** Heavy boots: a navy shaft and a polished steel sabaton over the toes. */
private fun Cel.boots() {
    for (x in floatArrayOf(26.5f, 43.5f)) {
        paint(box(x + 1f, 80f, x + 13f, 90f, round = 2f), Mat.Navy, bevel = 3f, lift = -.6f)
        paint(box(x - .5f, 85.5f, x + 14.5f, 92.5f, round = 3f), Mat.Steel, bevel = 2.6f, metal = true, cast = 1f)
    }
}

/** The armoured skirt below the belt, and the crimson tabard flap with its gold hem down the front. */
private fun Cel.tassets() {
    val skirt = poly(24f, 71f, 60f, 71f, 64f, 84f, 20f, 84f, round = 2f)
    paint(skirt, Mat.Navy, bevel = 3.4f, metal = true)
    if (fine) { seam(23f, 77.5f, 61.5f, 77.5f, Mat.Navy); seam(32f, 72f, 30.5f, 83.5f, Mat.Navy); seam(52f, 72f, 53.5f, 83.5f, Mat.Navy) }
    val flap = box(36.5f, 71f, 47.5f, 89f, round = 1.5f)
    paint(flap, Mat.Crimson, bevel = 2.2f, grad = .4f, cast = 1.2f)
    paint(flap and box(0f, 86.5f, 96f, 96f), Mat.Gold, bevel = 1.4f, metal = true, cast = 0f)
}

/** The breastplate, its centre ridge, and the gold belt with a steel buckle. */
private fun Cel.torso() {
    paint(poly(28f, 46.5f, 56f, 46.5f, 60f, 58f, 58f, 73f, 26f, 73f, 24f, 58f, round = 3f), Mat.Navy, bevel = 5f, grad = .5f, metal = true)
    if (fine) shift(limb(HX, 51f, HX, 68f, .9f), 1, Mat.Navy)
    paint(box(24.5f, 69f, 59.5f, 74.5f, round = 1.5f), Mat.Gold, bevel = 2f, metal = true, cast = 1f)
    paint(box(38.5f, 68.5f, 45.5f, 75f, round = 1f), Mat.Steel, bevel = 1.6f, metal = true, cast = 1f)
}

/** The right arm from under the pauldron down to a steel gauntlet at ([hx], [hy]). */
private fun Cel.freeArm(hx: Float, hy: Float) {
    val sx = 25f; val sy = 56f
    val l = hypot(hx - sx, hy - sy).coerceAtLeast(.1f); val dx = (hx - sx) / l; val dy = (hy - sy) / l
    paint(limb(sx, sy, hx - dx * 3f, hy - dy * 3f, 5f, 4.4f), Mat.Navy, bevel = 4.5f, grad = .3f)
    gauntlet(hx, hy)
}

/** A steel fist with a navy cuff line; on the full size canvas the knuckles show. */
private fun Cel.gauntlet(x: Float, y: Float) {
    paint(oval(x, y, 4.6f, 4.4f), Mat.Steel, bevel = 3.4f, metal = true, cast = 1.2f)
    if (fine) { seam(x - 3f, y - 1f, x + 3f, y - 1f, Mat.Steel); seam(x - 2.6f, y + 1.6f, x + 2.6f, y + 1.6f, Mat.Steel) }
}

/** A layered pauldron centred on ([x], [y]): a lower plate under a broad top plate with a gold trim along its lower edge. */
private fun Cel.pauldron(x: Float, y: Float, flip: Boolean) {
    val k = if (flip) 1f else -1f
    paint(oval(x + k * 1.5f, y + 6.5f, 9f, 5.2f), Mat.Navy, bevel = 3.4f, metal = true, cast = 1.2f)
    val top = oval(x, y, 11f, 7.4f)
    paint(top, Mat.Gold, bevel = 2.2f, metal = true, cast = 1.6f)
    paint(top and oval(x, y - 1.7f, 11f, 7.2f), Mat.Navy, bevel = 4f, metal = true, outline = false, cast = 0f)
    edge(top, Mat.Navy)
    if (fine) decal(oval(x - 3f, y - 3f, 1.1f), Mat.Steel, 5) // a rivet
}

/** The crimson scarf round the neck, knotted on his right. */
private fun Cel.scarf() {
    paint(poly(25f, 42.5f, 59f, 42.5f, 57.5f, 50f, 26.5f, 50f, round = 2.5f), Mat.Crimson, bevel = 3f, grad = .4f, cast = 1.4f)
    paint(oval(28.5f, 49f, 3.4f, 3f), Mat.Crimson, bevel = 2.4f, lift = .3f, cast = 1f)
}

/**
 * The rounded great helm: a gold brow band and lower trim, a dark visor slit with the face in it, and breathing holes under it.
 * The eyes are two gold glints with an anime shine; [shut] turns them into dashes for a blink.
 */
private fun Cel.helm(shut: Boolean) {
    val dome = oval(HX, 28f, 19.5f, 16.5f) or poly(22.5f, 26f, 61.5f, 26f, 61f, 40f, 57.5f, 45.5f, 26.5f, 45.5f, 23f, 40f, round = 3.5f)
    paint(dome, Mat.Navy, bevel = 6.5f, grad = .45f, metal = true, cast = 2.2f)
    if (fine) shift(limb(HX, 12.5f, HX, 25f, 1f), 1, Mat.Navy) // the ridge over the crown
    paint(dome and box(0f, 25f, 96f, 28.4f), Mat.Gold, bevel = 1.4f, metal = true, outline = false, cast = 0f)
    paint(dome and box(0f, 42f, 96f, 96f), Mat.Gold, bevel = 1.6f, metal = true, outline = false, cast = 0f)
    edge(dome, Mat.Navy)
    decal(box(27.5f, 30.5f, 56.5f, 37.5f, round = 2.5f), Mat.Navy, 0)
    if (fine) {
        shift(box(28.5f, 37.5f, 55.5f, 38.5f), 2, Mat.Navy) // the slit's lower lip catches the light
        for (dx in floatArrayOf(-6f, -2f, 2f, 6f)) decal(box(HX + dx - .6f, 39.5f, HX + dx + .6f, 41f), Mat.Navy, 1)
    }
    for (k in intArrayOf(-1, 1)) {
        val ex = HX + k * 7f
        if (shut) { decal(box(ex - 2.8f, 33.4f, ex + 2.8f, 35f), Mat.Gold, 4); continue }
        decal(box(ex - 2.6f, 31.5f, ex + 2.6f, 36.6f, round = 1.4f), Mat.Gold, 4)
        decal(box(ex - 2.6f, 31.5f, ex + 2.6f, 33.4f, round = 1f), Mat.Gold, 5)
        decal(box(ex - 2f, 32f, ex - .4f, 33.8f), Mat.Gold, 6) // the shine
    }
}

/** A short crimson plume in a gold holder on the crown, swept back; [bob] lifts or drops its tip. */
private fun Cel.plume(bob: Float = 0f) {
    paint(limb(HX, 10.5f, 34.5f, 7f, 3.4f, 2.6f) or limb(34.5f, 7f, 27f, 10f + bob, 2.6f, 1.4f), Mat.Crimson, bevel = 3f, grad = .3f, cast = 1.2f)
    if (fine) shift(limb(HX - 1f, 9f, 34f, 5.6f, .7f), 1, Mat.Crimson)
    paint(box(39f, 9f, 45f, 13f, round = 1.4f), Mat.Gold, bevel = 1.8f, metal = true, cast = 1f)
}

/**
 * The kite shield centred on ([cx], [cy]): flat top, straight sides, a point at the bottom, a gold rim round a navy face, and the
 * lantern glyph whose glass glows in [glow].
 */
private fun Cel.shield(cx: Float, cy: Float, glow: Mat) {
    val outer = poly(cx - 15f, cy - 27f, cx + 15f, cy - 27f, cx + 15f, cy + 9f, cx, cy + 28f, cx - 15f, cy + 9f, round = 3f)
    paint(outer, Mat.Gold, bevel = 2.2f, metal = true, cast = 2.4f)
    paint(outer.grown(-2.6f), Mat.Navy, bevel = 4.5f, grad = .5f, metal = true, outline = false, cast = 0f)
    edge(outer.grown(-2.6f), Mat.Navy)
    if (fine) for (x in floatArrayOf(cx - 10.5f, cx + 10.5f)) { decal(oval(x, cy - 22.5f, 1.4f), Mat.Steel, 4); decal(oval(x - .4f, cy - 22.9f, .6f), Mat.Steel, 6) }
    // The lantern glyph: a ring, a cap, the glowing glass and a base.
    val gy = cy - 6f
    paint(oval(cx, gy - 12f, 2.6f) - oval(cx, gy - 12f, 1.1f), Mat.Gold, bevel = 1.4f, metal = true, outline = false, cast = 0f)
    paint(poly(cx - 3.5f, gy - 9.5f, cx + 3.5f, gy - 9.5f, cx + 6.5f, gy - 6f, cx - 6.5f, gy - 6f, round = .6f), Mat.Gold, bevel = 1.6f, metal = true, cast = .8f)
    val glass = box(cx - 5.5f, gy - 6f, cx + 5.5f, gy + 6f, round = 1f)
    val lit = glow != Mat.GemGrey
    paint(glass, glow, bevel = 1.4f, grad = 0f, cast = 0f) { px, py, _ ->
        val r = hypot((px - cx) / 5.5f, (py - gy) / 6f)
        if (lit) 4.7f - 2.2f * r * r else 2.8f - .8f * r
    }
    if (lit) { decal(oval(cx, gy + .8f, 2f, 3f), glow, 5); decal(oval(cx, gy + 1.2f, 1f, 1.6f), glow, 6) }
    if (fine) for (k in intArrayOf(-1, 1)) decal(box(cx + k * 2.8f - .5f, gy - 5.5f, cx + k * 2.8f + .5f, gy + 5.5f), Mat.Gold, 2)
    paint(box(cx - 6.5f, gy + 5.5f, cx + 6.5f, gy + 8.5f, round = .8f), Mat.Gold, bevel = 1.4f, metal = true, cast = .8f)
    // A gold keel line from the glyph down to the point.
    if (fine) decal(limb(cx, gy + 11f, cx, cy + 20f, .8f), Mat.Gold, 3)
}
