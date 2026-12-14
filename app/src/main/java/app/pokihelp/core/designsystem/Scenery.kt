package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.ceil

/** WCAG AA for body text. */
internal const val AA_CONTRAST = 4.5f

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Dither cell side in dp for the backdrop and the detail hero (HD spec H2 ruling 9); drawn at the nearest whole pixel. */
internal const val SCENERY_CELL_DP = 1f

/** The ground tile's cell until the tiles are redrawn at 1dp (Task 9 removes this). */
internal const val GROUND_CELL_DP = 2f

/** Rows in one dithered join: 8 rows of 1dp cells, 8dp. */
internal const val JOIN_ROWS = 8

/** Of every 4 cells, how many show the next colour on each join row: 25%, 25%, 50% x4, 75%, 75% (spec ruling 10). */
private val JOIN_COUNTS = intArrayOf(1, 1, 2, 2, 2, 2, 3, 3)

/** Whether cell ([col], [row]) of an 8-row dithered join that starts at row [start] shows the next colour. */
internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean = ditherRowShows(col, row, JOIN_COUNTS[row - start])

/** One scene's colours in one theme: its sky, and its ground tile's 'a' and 'b' colours. */
data class BackdropPalette(val sky: Color, val groundA: Color, val groundB: Color) {
    /** The sky's steps from the scene sky (step 0) toward [page]: step k is the page at k/4 over the sky. */
    fun skySteps(page: Color): List<Color> = List(SKY_STEPS) { k -> page.copy(alpha = k / SKY_STEPS.toFloat()).compositeOver(sky) }
}

/**
 * Spec §1: each tab's quiet scene, a gentle step off the page in each theme. [tile] is 16x8 art px: '.' clear,
 * 'a' and 'b' the palette's ground colours.
 */
enum class BackdropScene(val day: BackdropPalette, val night: BackdropPalette, val tile: List<String>) {
    /** Home: sky blue over grass tufts. */
    Meadow(
        BackdropPalette(Color(0xFFE5F0F5), Color(0xFFDDEAC2), Color(0xFFCADDAC)),
        BackdropPalette(Color(0xFF15284C), Color(0xFF172E2A), Color(0xFF1D3A33)),
        listOf(
            "................",
            "...a.......a....",
            "..aba..a..aba...",
            ".abbbaabaabbba.a",
            "aaaaaaaaaaaaaaaa",
            "aabaaaaaaabaaaaa",
            "aaaaaabaaaaaaaba",
            "aaaaaaaaaaaaaaaa",
        ),
    ),

    /** Dex: mint over checker floor tiles. */
    Lab(
        BackdropPalette(Color(0xFFE4F4EB), Color(0xFFF5F0E4), Color(0xFFE5DFCC)),
        BackdropPalette(Color(0xFF0F3036), Color(0xFF171B3E), Color(0xFF1F2450)),
        listOf(
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
        ),
    ),

    /** Calc: warm orange over a court line and gravel. */
    Arena(
        BackdropPalette(Color(0xFFFAE5CF), Color(0xFFF0E5D1), Color(0xFFE3D2B4)),
        BackdropPalette(Color(0xFF3A2318), Color(0xFF1F1A33), Color(0xFF2A2240)),
        listOf(
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "aabaaaaaabaaaaaa",
            "aaaaabaaaaaaabaa",
            "abaaaaaaaaabaaaa",
            "aaaaaaabaaaaaaab",
            "aaabaaaaaabaaaaa",
            "aaaaaaaaaaaaaaaa",
        ),
    ),

    /** Teams: lavender over pennant bunting on a rope. */
    Camp(
        BackdropPalette(Color(0xFFF0ECF7), Color(0xFFF6DBD5), Color(0xFFE0D3B6)),
        BackdropPalette(Color(0xFF281E4E), Color(0xFF3A2148), Color(0xFF2C2A58)),
        listOf(
            "................",
            "................",
            "bbbbbbbbbbbbbbbb",
            ".aaaaa...aaaaa..",
            "..aaa.....aaa...",
            "...a.......a....",
            "................",
            "................",
        ),
    ),

    /** Meta: gold over bleacher steps. */
    Stadium(
        BackdropPalette(Color(0xFFFBE9BA), Color(0xFFEFE4C9), Color(0xFFDFD0AE)),
        BackdropPalette(Color(0xFF38300F), Color(0xFF1E2148), Color(0xFF282C58)),
        listOf(
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "a.......a.......",
            "a.......a.......",
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "a.......a.......",
            "a.......a.......",
        ),
    );

    fun palette(dark: Boolean): BackdropPalette = if (dark) night else day
}

/** Sky steps; the page is step [SKY_STEPS] and is not drawn. */
internal const val SKY_STEPS = 4

/** Sky height in cells: four steps of one 8-row join each (32dp). */
internal const val SKY_ROWS = SKY_STEPS * JOIN_ROWS

internal const val TILE_W = 16
internal const val TILE_H = 8

/** Tile characters for the palette's ground colours, by index. */
internal const val GROUND_CHARS = "ab"

/**
 * The sky step that cell ([col], [row]) shows, counted in cells down from the top of the content area: 0 is the scene sky
 * and [SKY_STEPS] the page (not drawn). Each 8dp step is one dithered join into the next.
 */
internal fun skyStepAt(col: Int, row: Int): Int {
    if (row >= SKY_ROWS) return SKY_STEPS
    val step = row / JOIN_ROWS
    return if (joinShowsNext(col, row, JOIN_ROWS * step)) step + 1 else step
}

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

/**
 * Spec §1: [scene]'s sky band along the top of [content] and its ground tile along the bottom, the full width of this
 * node, still. [content] is the content area between the bars, in window px; nothing is drawn until it has been measured.
 * A null [scene] draws nothing.
 */
@Composable
fun Modifier.sceneBackdrop(scene: BackdropScene?, content: () -> Rect): Modifier {
    val page = MaterialTheme.colorScheme.background
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (scene == null) return this
    val palette = scene.palette(dark = page.luminance() < 0.5f)
    return onGloballyPositioned { origin = it.positionInWindow() }.drawWithCache {
        val area = content().translate(-origin)
        val cell = PixelArt.nearestScale(1, SCENERY_CELL_DP, density).toFloat()
        val groundCell = PixelArt.integerScale(1, GROUND_CELL_DP, density).toFloat()
        val cols = ceil(size.width / cell).toInt()
        val groundCols = ceil(size.width / groundCell).toInt()
        val sky = List(SKY_STEPS) { Path() }
        val ground = List(GROUND_CHARS.length) { Path() }
        if (area.height > 0f) {
            for (row in 0 until SKY_ROWS) sky.addCellRow(cols, cell, area.top + row * cell) { col -> skyStepAt(col, row) }
            val groundTop = area.bottom - TILE_H * groundCell
            scene.tile.forEachIndexed { r, line ->
                ground.addCellRow(groundCols, groundCell, groundTop + r * groundCell) { col -> GROUND_CHARS.indexOf(line[col % TILE_W]) }
            }
        }
        val steps = palette.skySteps(page)
        val groundColors = listOf(palette.groundA, palette.groundB)
        onDrawBehind {
            sky.forEachIndexed { i, p -> drawPath(p, steps[i]) }
            ground.forEachIndexed { i, p -> drawPath(p, groundColors[i]) }
        }
    }
}
