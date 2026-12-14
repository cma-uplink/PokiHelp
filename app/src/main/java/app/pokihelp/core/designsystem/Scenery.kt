package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** WCAG AA for body text. */
internal const val AA_CONTRAST = 4.5f

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Dither cell side in dp for the backdrop and the detail hero (spec §1–2); drawn at a whole-pixel scale. */
internal const val SCENERY_CELL_DP = 2f

/**
 * Whether cell ([col], [row]) of an 8dp (4-cell) dithered join that starts at row [start] shows the next colour. The join's
 * rows take 1/8, 3/8, 5/8 and 7/8 of the shared Bayer levels; from an even [start] that is 1, 1, 3 and 3 of every 4 cells.
 */
internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean = ditherCellVisible(col, row, 2 * (row - start) + 1, 8)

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
        BackdropPalette(Color(0xFFD3E6EE), Color(0xFFD2E3B0), Color(0xFFBFD69A)),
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
        BackdropPalette(Color(0xFFD2EDDE), Color(0xFFEEE6D2), Color(0xFFDCD4BC)),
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
        BackdropPalette(Color(0xFFF8D9B8), Color(0xFFEADBBE), Color(0xFFDCC7A2)),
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
        BackdropPalette(Color(0xFFE3DAF0), Color(0xFFF2C9C0), Color(0xFFD9C8A4)),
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
        BackdropPalette(Color(0xFFFAE2A2), Color(0xFFE9DAB6), Color(0xFFD8C59C)),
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

/** Sky height in cells: four 8dp steps of 2dp cells (32dp). */
internal const val SKY_ROWS = 16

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
    val step = row / 4
    return if (joinShowsNext(col, row, 4 * step)) step + 1 else step
}
