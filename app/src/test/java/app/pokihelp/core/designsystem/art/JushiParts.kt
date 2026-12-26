package app.pokihelp.core.designsystem.art

import app.pokihelp.core.designsystem.art.CelShape.Companion.box
import app.pokihelp.core.designsystem.art.CelShape.Companion.limb
import app.pokihelp.core.designsystem.art.CelShape.Companion.oval
import app.pokihelp.core.designsystem.art.CelShape.Companion.poly
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Jushi v3 (十四 "fourteen" / 重士 "heavy warrior"): a chibi guardian about 2.4 heads tall in white plate with gold trim over a
 * dark army-green gambeson, under a green cloth hood whose shadowed opening shows two gold eye glints. His kite shield, with the
 * lantern glyph, is slung on his back and shows over his left shoulder; a green strap crosses his chest. No weapon. A slight 3/4
 * turn to the viewer's left: the face opening sits left of centre, the near shoulder is bigger, the feet are staggered.
 * Drawn with the [Cel] engine on the 96-unit canvas, so it ships at 96 and 48 pixels. Idle pose only, for the owner's approval.
 */
internal fun jushiIdlePixels(size: Int, shut: Boolean = false): Pixels = Cel(size).apply { jushiIdle(shut) }.argb()

/** [s] turned [deg] about ([px], [py]), with its bounds grown to hold the turned corners. */
private fun turned(s: CelShape, px: Float, py: Float, deg: Float): CelShape {
    val a = Math.toRadians(deg.toDouble()); val c = cos(a).toFloat(); val sn = sin(a).toFloat()
    val cx = px + (s.cx - px) * c - (s.cy - py) * sn; val cy = py + (s.cx - px) * sn + (s.cy - py) * c
    return CelShape(cx, cy, abs(s.w * c) + abs(s.h * sn), abs(s.w * sn) + abs(s.h * c)) { x, y ->
        val dx = x - px; val dy = y - py
        s.d(px + dx * c + dy * sn, py - dx * sn + dy * c)
    }
}

private const val FX = 43.5f // centre of the face opening, left of the hood's centre for the 3/4 turn
private const val FY = 37.5f

internal fun Cel.jushiIdle(shut: Boolean = false, glow: Mat = Mat.GemGold) {
    floorShadow(46f, 92.5f, 30f, 3f)
    backShield(glow)
    boots()
    skirt()
    torso()
    arm(27f, 56f, 20f, 72.5f)
    arm(65f, 57f, 70f, 72f)
    mantle()
    pauldron(26.5f, 52f, 9.5f, 6.8f)
    pauldron(65f, 52.5f, 12f, 8f)
    hood(shut)
}

/** The kite shield slung on his back, tilted, its top and the lantern glyph showing over his left shoulder. */
private fun Cel.backShield(glow: Mat) {
    val px = 75f; val py = 44f; val deg = 10f
    fun t(s: CelShape) = turned(s, px, py, deg)
    val outer = poly(px - 14f, py - 25f, px + 14f, py - 25f, px + 14f, py + 8f, px, py + 26f, px - 14f, py + 8f, round = 3f)
    paint(t(outer), Mat.Gold, bevel = 2.2f, metal = true, cast = 0f)
    paint(t(outer.grown(-2.6f)), Mat.White, bevel = 4f, grad = .5f, metal = true, outline = false, cast = 0f)
    edge(t(outer.grown(-2.6f)), Mat.White)
    val gy = py - 11f
    paint(t(oval(px, gy - 11f, 2.4f) - oval(px, gy - 11f, 1f)), Mat.Gold, bevel = 1.4f, metal = true, outline = false, cast = 0f)
    paint(t(poly(px - 3.5f, gy - 8.5f, px + 3.5f, gy - 8.5f, px + 6f, gy - 5.5f, px - 6f, gy - 5.5f)), Mat.Gold, bevel = 1.6f, metal = true, cast = 0f)
    paint(t(box(px - 5f, gy - 5.5f, px + 5f, gy + 5f, round = 1f)), glow, bevel = 1.4f, grad = 0f, cast = 0f) { x, y, _ ->
        val r = kotlin.math.hypot((x - 76.9f) / 6f, (y - 33.2f) / 6f)
        4.7f - 2.2f * r * r
    }
    paint(t(box(px - 6f, gy + 5f, px + 6f, gy + 7.5f, round = .8f)), Mat.Gold, bevel = 1.4f, metal = true, cast = 0f)
}

/** White plate boots with a gold band at the ankle, staggered: the far one set back a little. */
private fun Cel.boots() {
    for ((x, y) in listOf(27f to 91.5f, 49f to 92.5f)) {
        paint(box(x + 1.5f, y - 11f, x + 13.5f, y - 2f, round = 2f), Mat.White, bevel = 3f, metal = true, lift = -.4f)
        paint(box(x, y - 6.5f, x + 15f, y, round = 3f), Mat.White, bevel = 2.6f, metal = true, cast = 1f)
        paint(box(x, y - 6.5f, x + 15f, y, round = 3f) and box(0f, y - 6.5f, 96f, y - 5f), Mat.Gold, bevel = 1f, metal = true, outline = false, cast = 0f)
    }
}

/** The green gambeson skirt, the white tassets over it, and the green tabard down the front with a gold hem. */
private fun Cel.skirt() {
    paint(poly(25f, 62f, 66f, 62f, 71f, 85f, 20f, 85f, round = 2.5f), Mat.Army, bevel = 4f, grad = .5f)
    if (fine) for (x in floatArrayOf(31f, 58f)) shift(limb(x, 75f, x - 1f, 84f, .8f), -1, Mat.Army)
    val tassets = poly(25f, 66f, 67f, 66f, 70f, 76f, 22f, 76f, round = 2f)
    paint(tassets, Mat.White, bevel = 3.2f, metal = true)
    paint(tassets and box(0f, 73.5f, 96f, 96f), Mat.Gold, bevel = 1.4f, metal = true, outline = false, cast = 0f)
    edge(tassets, Mat.White)
    val flap = box(38f, 66f, 48f, 89f, round = 1.5f)
    paint(flap, Mat.Army, bevel = 2.2f, grad = .4f, lift = .3f, cast = 1.2f)
    paint(flap and box(0f, 86.5f, 96f, 96f), Mat.Gold, bevel = 1.4f, metal = true, cast = 0f)
}

/** The white breastplate, the green belt with a gold buckle, and the shield's strap crossing the chest. */
private fun Cel.torso() {
    paint(poly(28f, 47f, 63f, 47f, 67f, 57f, 65f, 68f, 26f, 68f, 24f, 57f, round = 3f), Mat.White, bevel = 5f, grad = .55f, metal = true)
    if (fine) shift(limb(42f, 51f, 42f, 64f, .9f), 1, Mat.White)
    paint(box(24.5f, 63.5f, 66.5f, 68.5f, round = 1.5f), Mat.Army, bevel = 2f, lift = .3f, cast = 1f)
    paint(box(39.5f, 63f, 45.5f, 69f, round = 1f), Mat.Gold, bevel = 1.6f, metal = true, cast = 1f)
    paint(limb(31f, 48f, 63f, 65f, 2.3f), Mat.Army, bevel = 1.8f, lift = .2f, cast = 1.2f)
    paint(oval(47f, 56.5f, 2.6f, 2.4f), Mat.Gold, bevel = 1.8f, metal = true, cast = .8f)
}

/** A green sleeve from the shoulder at ([sx], [sy]) to a white gauntlet at ([hx], [hy]). */
private fun Cel.arm(sx: Float, sy: Float, hx: Float, hy: Float) {
    paint(limb(sx, sy, hx, hy - 2.5f, 5f, 4.2f), Mat.Army, bevel = 4.5f, grad = .3f)
    val fist = oval(hx, hy, 4.6f, 4.4f)
    paint(fist, Mat.White, bevel = 3.4f, metal = true, cast = 1.2f)
    paint(fist and box(0f, hy - 4.6f, 96f, hy - 2.8f), Mat.Gold, bevel = 1f, metal = true, outline = false, cast = 0f)
}

/** The hood's cloth gathered round the neck, a collar above the breastplate. */
private fun Cel.mantle() {
    paint(poly(27f, 45f, 65f, 45f, 66f, 50.5f, 26f, 50.5f, round = 2.5f), Mat.Army, bevel = 2.8f, grad = .45f, cast = 1.4f)
}

/** A layered white pauldron: a lower plate under a broad top plate with a gold trim along its lower edge. */
private fun Cel.pauldron(x: Float, y: Float, rx: Float, ry: Float) {
    paint(oval(x + (if (x > 46f) 1.5f else -1.5f), y + ry * .85f, rx * .82f, ry * .7f), Mat.White, bevel = 3.2f, metal = true, cast = 1.2f)
    val top = oval(x, y, rx, ry)
    paint(top, Mat.Gold, bevel = 2.2f, metal = true, cast = 1.6f)
    paint(top and oval(x, y - 1.7f, rx, ry), Mat.White, bevel = 4f, metal = true, outline = false, cast = 0f)
    edge(top, Mat.White)
}

/**
 * The green cloth hood: a soft dome with a short point falling back, its right side in shade for the turn, a gold hem round the
 * opening, and the face deep in shadow with two gold eye glints (the near one larger); [shut] makes them dashes for a blink.
 */
private fun Cel.hood(shut: Boolean) {
    val dome = poly(22f, 26f, 30f, 15f, 44f, 11f, 58f, 13f, 68f, 20f, 73f, 30f, 73f, 44f, 68f, 50f, 24f, 50f, 19f, 43f, 19f, 31f, round = 5f)
    val point = limb(54f, 14f, 66f, 12.5f, 6f, 3.5f) or limb(66f, 12.5f, 74f, 18f, 3.5f, 1.8f)
    paint(dome or point, Mat.Army, bevel = 6.5f, grad = .55f, cast = 2.2f)
    shift(poly(63f, 22f, 75f, 28f, 75f, 50f, 63f, 50f), -1, Mat.Army) // the side plane, turned away from the light
    if (fine) { shift(limb(30f, 20f, 26f, 40f, .8f), 1, Mat.Army); shift(limb(58f, 15f, 66f, 26f, .7f), -1, Mat.Army) } // folds
    val rim = oval(FX, FY + .5f, 16.5f, 14f)
    paint(rim, Mat.Gold, bevel = 1.6f, metal = true, outline = false, cast = 0f)
    paint(oval(FX, FY + .5f, 14.8f, 12.4f), Mat.Army, bevel = 3f, grad = -.4f, lift = -2.2f, outline = false, cast = 0f)
    decal(oval(FX + .5f, FY + 2f, 12f, 9.6f), Mat.Army, 0)
    for ((ex, w) in listOf(FX - 7f to 3.6f, FX + 6f to 5f)) {
        val top = FY - 1.5f
        if (shut) { decal(box(ex - w / 2, top + 3f, ex + w / 2, top + 4.6f), Mat.Gold, 4); continue }
        decal(box(ex - w / 2, top, ex + w / 2, top + 6f, round = 1.4f), Mat.Gold, 4)
        decal(box(ex - w / 2, top, ex + w / 2, top + 2.2f, round = 1f), Mat.Gold, 5)
        decal(box(ex - w / 2 + .5f, top + .5f, ex - w / 2 + 2f, top + 2.3f), Mat.Cream, 6) // the shine
    }
}
