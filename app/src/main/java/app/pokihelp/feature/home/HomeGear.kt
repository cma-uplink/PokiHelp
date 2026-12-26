package app.pokihelp.feature.home

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Home's Settings glyph (A3): a gear on the 32 grid, drawn like the bar's other HD glyphs (single colour, tinted at the call
 * site). The sliders glyph read as "filter", which is what it still means on the pickers.
 */
val SettingsGear: ImageVector by lazy { PixelArt.icon("settings-gear", gearRows(), PixelArt.ICON_GRID) }

/** The gear's mask, 28 by 28: a ring round a 4 px hole, four straight teeth and four diagonal ones. */
internal fun gearRows(): List<String> = List(GEAR) { y ->
    String(CharArray(GEAR) { x -> if (gearPixel(x, y)) '#' else '.' })
}

private const val GEAR = 28

private fun gearPixel(x: Int, y: Int): Boolean {
    val dx = x - (GEAR - 1) / 2f
    val dy = y - (GEAR - 1) / 2f
    val r = hypot(dx, dy)
    if (r < 4.2f) return false
    val ax = abs(dx)
    val ay = abs(dy)
    val ring = r <= 10.2f
    val straight = (ax <= 3f && ay <= 13.5f) || (ay <= 3f && ax <= 13.5f)
    val diagonal = abs(ax - ay) <= 4f && ax + ay <= 18f
    return ring || straight || diagonal
}
