package app.pokihelp.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.ceil

/** Spec §2: the detail hero is four equal bands, top to bottom. */
internal const val HERO_BANDS = 4

/** The hero chip's deeper step (accent over tint) and the gentler steps tried when it would break onTint AA. */
private val RAMP_SHARES = floatArrayOf(0.25f, 0.2f, 0.15f, 0.1f, 0.05f)

private fun List<Color>.keepAa(onTint: Color) = all { contrastRatio(onTint, it) >= AA_CONTRAST }

/** Single type: the tint stepping to the accent at [RAMP_SHARES] over it, eased only as far as onTint AA needs. */
private fun singleTypeBands(c: TypeColor): List<Color> {
    for (share in RAMP_SHARES) {
        val bands = List(HERO_BANDS) { i -> c.accent.copy(alpha = share * i / (HERO_BANDS - 1)).compositeOver(c.tint) }
        if (bands.keepAa(c.onTint)) return bands
    }
    return List(HERO_BANDS) { c.tint } // tint/onTint is AA-tested for every type
}

/**
 * Spec §2: the hero's band colours, top first. One type: its tint stepping deeper. Two types: the first tint on the top
 * two bands, stepping into the second tint below. Run-time check: if the first type's onTint loses AA on any band, the
 * hero uses the first type's single-type ramp. The top band is always [first]'s tint, which the status-bar scrim matches.
 */
fun heroBandColors(first: TypeColor, second: TypeColor?): List<Color> {
    if (second == null) return singleTypeBands(first)
    val dual = listOf(first.tint, first.tint, second.tint.copy(alpha = 0.5f).compositeOver(first.tint), second.tint)
    return if (dual.keepAa(first.onTint)) dual else singleTypeBands(first)
}

/**
 * The band (0..3) that cell ([col], [row]) shows in a hero [rows] cells tall: four equal bands with an 8dp dithered join
 * centred on each edge. Edges round down to even rows, so every join starts on the same Bayer phase.
 */
internal fun heroBandAt(col: Int, row: Int, rows: Int): Int {
    val half = JOIN_ROWS / 2
    for (b in 1 until HERO_BANDS) {
        val edge = (rows * b / HERO_BANDS) and 1.inv()
        if (row < edge - half) return b - 1
        if (row < edge + half) return if (joinShowsNext(col, row, edge - half)) b else b - 1
    }
    return HERO_BANDS - 1
}

/** Fills [shape] with [colors] as dithered bands ([heroBandAt]) in whole-pixel 1dp cells. Behind content; never clips it. */
fun Modifier.heroBands(colors: List<Color>, shape: Shape): Modifier = drawWithCache {
    val cell = PixelArt.nearestScale(1, SCENERY_CELL_DP, density).toFloat()
    val rows = ceil(size.height / cell).toInt()
    val cols = ceil(size.width / cell).toInt()
    val paths = List(colors.size) { Path() }
    for (row in 0 until rows) paths.addCellRow(cols, cell, row * cell) { col -> heroBandAt(col, row, rows) }
    val clip = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawBehind { clipPath(clip) { paths.forEachIndexed { i, p -> drawPath(p, colors[i]) } } }
}
