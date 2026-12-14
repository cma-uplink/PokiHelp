package app.pokihelp.feature.dex

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesLayoutTest {
    // fixed 100px, three 40px columns = 220px; a long name needs 200px
    @Test fun oneLineWhenNameFits() = assertFalse(moveRowsTwoLine(420, 100, 40, 200))
    @Test fun twoLineWhenNameWouldNotFit() = assertTrue(moveRowsTwoLine(419, 100, 40, 200))
    @Test fun largerTextNeedsMoreRoom() = assertTrue(moveRowsTwoLine(420, 100, 55, 200))
    @Test fun longerMoveNameFlipsTheDecision() {
        assertFalse(moveRowsTwoLine(420, 100, 40, 200)) // "Earthquake"
        assertTrue(moveRowsTwoLine(420, 100, 40, 230)) // "Thunderclap" is wider
    }
    @Test fun noMovesNeverTwoLine() = assertFalse(moveRowsTwoLine(420, 100, 40, 0))
}
