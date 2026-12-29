package app.pokihelp.feature.teams.brainui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The words and the choice of lines every team engine shows its answer with. */
class EnginePartsTest {
    @Test fun theScoreShowsAChangeInWholePointsOrOneDecimal() {
        assertEquals("81" to "84", scorePair(80.8, 83.5))
        assertEquals("69.2" to "69.4", scorePair(69.2, 69.4))
        assertEquals("70" to "70", scorePair(70.0, 70.0))
        assertEquals("70" to "70", scorePair(70.0, 70.04))
    }

    /** A cost is as clear as a gain: it is never pushed out by more gains. */
    @Test fun aCostAlwaysShows() {
        val all = listOf(EngineReason("a", true), EngineReason("b", true), EngineReason("c", true), EngineReason("x", false), EngineReason("y", false))
        assertEquals(listOf("a", "x"), shownReasons(all).map { it.text })
        assertEquals(listOf("a", "b", "x"), shownReasons(all, gains = 2).map { it.text })
    }
}
