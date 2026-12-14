package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelDissolveTest {
    private val frames = PokiMotion.dissolveFrames

    @Test fun noCellBeforeTheFirstFrameEveryCellOnTheLast() {
        for (row in 0 until 9) for (col in 0 until 9) {
            assertFalse("$col,$row", ditherCellVisible(col, row, 0, frames))
            assertTrue("$col,$row", ditherCellVisible(col, row, frames, frames))
        }
    }

    @Test fun theVisibleSetOnlyGrows() {
        for (f in 0 until frames) for (row in 0 until 8) for (col in 0 until 8) {
            if (ditherCellVisible(col, row, f, frames)) assertTrue("$col,$row f=$f", ditherCellVisible(col, row, f + 1, frames))
        }
    }

    @Test fun eachFrameRevealsFourOfTheSixteenBayerLevels() {
        for (f in 0..frames) {
            val shown = (0 until 4).sumOf { row -> (0 until 4).count { col -> ditherCellVisible(col, row, f, frames) } }
            assertEquals("f=$f", 4 * f, shown)
        }
    }

    @Test fun theDissolveTakes160ms() = assertEquals(160, PokiMotion.dissolveFrames * PokiMotion.dissolveFrameMs)
}
