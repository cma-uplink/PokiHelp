package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.PixelArt
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelCellsTest {
    /** Spec ruling 10: an 8dp join of 1dp rows covers 1, 1, 2, 2, 2, 2, 3, 3 of every 4 cells, from any start row. */
    @Test fun joinCoversAQuarterThenThreeQuarters() {
        for (start in listOf(0, 1, 2, 6, 40)) {
            val counts = (0 until JOIN_ROWS).map { j -> (0 until 16).count { col -> joinShowsNext(col, start + j, start) } }
            assertEquals("start=$start", listOf(4, 4, 8, 8, 8, 8, 12, 12), counts)
        }
    }

    @Test fun ditherRowShowsExactlyCountOfEveryFourCells() {
        for (row in 0 until 4) for (count in 0..4) assertEquals("row $row count $count", count, (0 until 4).count { ditherRowShows(it, row, count) })
    }

    /** The 50% rows of a join form a true checkerboard. */
    @Test fun halfRowsFormACheckerboard() {
        for (row in 0 until 8) for (col in 0 until 16) assertNotEquals("($col,$row)", ditherRowShows(col, row, 2), ditherRowShows(col, row + 1, 2))
    }

    /** Spec ruling 9: 1dp cells at the nearest whole pixel in the hero bands. */
    @Test fun cellsAreOneDpAtTheNearestWholePixel() {
        assertEquals(1f, SCENERY_CELL_DP)
        assertEquals(3, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2.625f))
        assertEquals(2, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2f))
        assertTrue(File("src/main/java/app/pokihelp/core/designsystem/HeroBands.kt").readText().contains("PixelArt.nearestScale(1, SCENERY_CELL_DP, density)"))
    }

    @Test fun contrastRatioMatchesWcag() {
        assertEquals(21f, contrastRatio(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.White), 0.01f)
        assertEquals(1f, contrastRatio(PokiLightColors.background, PokiLightColors.background), 0.0001f)
    }
}
