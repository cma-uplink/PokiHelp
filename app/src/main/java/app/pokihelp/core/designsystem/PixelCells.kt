package app.pokihelp.core.designsystem

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance

// Helpers the hero bands share; they lived with the tab backdrops, which are gone.
/** WCAG AA for body text. */
internal const val AA_CONTRAST = 4.5f

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Dither cell side in dp for the backdrop and the detail hero (HD spec H2 ruling 9); drawn at the nearest whole pixel. */
internal const val SCENERY_CELL_DP = 1f

/** Rows in one dithered join: 8 rows of 1dp cells, 8dp. */
internal const val JOIN_ROWS = 8

/** Of every 4 cells, how many show the next colour on each join row: 25%, 25%, 50% x4, 75%, 75% (spec ruling 10). */
private val JOIN_COUNTS = intArrayOf(1, 1, 2, 2, 2, 2, 3, 3)

/** Whether cell ([col], [row]) of an 8-row dithered join that starts at row [start] shows the next colour. */
internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean = ditherRowShows(col, row, JOIN_COUNTS[row - start])

/** A run of neighbouring cells with the same colour index; [to] is exclusive. */
internal data class CellRun(val index: Int, val from: Int, val to: Int)

/** Splits cells 0 until [cells] into runs of equal [indexAt], left to right, so each run is one rect. */
internal fun cellRuns(cells: Int, indexAt: (Int) -> Int): List<CellRun> {
    val runs = ArrayList<CellRun>()
    var i = 0
    while (i < cells) {
        val index = indexAt(i)
        var j = i + 1
        while (j < cells && indexAt(j) == index) j++
        runs += CellRun(index, i, j)
        i = j
    }
    return runs
}

/** Adds one row of whole-pixel cells at [top] to [paths], a rect per run; an index outside [paths] stays undrawn. */
internal fun List<Path>.addCellRow(cells: Int, cell: Float, top: Float, indexAt: (Int) -> Int) {
    for (r in cellRuns(cells, indexAt)) if (r.index in indices) this[r.index].addRect(Rect(r.from * cell, top, r.to * cell, top + cell))
}
