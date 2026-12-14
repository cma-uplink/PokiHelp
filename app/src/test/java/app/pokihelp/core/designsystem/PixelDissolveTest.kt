package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun settledHasNoMaskAndTheEndsAreNothingAndEverything() {
        assertNull(dissolveMask(1f, frames))
        val enterStart = dissolveMask(0f, frames)!!
        val enterEnd = dissolveMask(0.999f, frames)!!
        val exitEnd = dissolveMask(2f, frames)!!
        assertEquals(0, enterStart.frame)
        assertEquals(frames, enterEnd.frame)
        for (row in 0 until 8) for (col in 0 until 8) {
            assertFalse("$col,$row", enterStart.shows(col, row, frames))
            assertTrue("$col,$row", enterEnd.shows(col, row, frames))
            assertFalse("$col,$row", exitEnd.shows(col, row, frames))
        }
    }

    @Test fun enteringAtPAndExitingAtOnePlusPTileTheScreen() {
        for (p in listOf(0.1f, 0.25f, 0.3f, 0.5f, 0.6f, 0.75f, 0.9f)) {
            val enter = dissolveMask(p, frames)!!
            val exit = dissolveMask(1f + p, frames)!!
            assertTrue("p=$p", enter.entering && !exit.entering)
            assertEquals("p=$p", enter.frame, exit.frame)
            for (row in 0 until 8) for (col in 0 until 8) {
                assertTrue("p=$p $col,$row", enter.shows(col, row, frames) != exit.shows(col, row, frames))
            }
        }
    }

    @Test fun theDissolveTakes160ms() = assertEquals(160, PokiMotion.dissolveFrames * PokiMotion.dissolveFrameMs)
}
