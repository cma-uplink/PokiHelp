package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Set builder follow-up 3: "Rebuild from scratch" with only a nature to change no longer shows an empty Moves heading. */
class TipsSectionsTest {
    @Test fun noMovesHeadingWithNothingUnderIt() {
        val natureOnly = SlotTips(emptyList(), null, Nature.CALM, null)
        assertFalse(showMovesSection(natureOnly, optionPlaces = 0))
        assertTrue(showMovesSection(natureOnly, optionPlaces = 2)) // a place's options sit under it
        assertTrue(showMovesSection(SlotTips(emptyList(), null, null, null), optionPlaces = 0)) // "already fits its job"
        assertFalse(showMovesSection(SlotTips(emptyList(), null, null, Stats(1, 0, 0, 0, 0, 0)), optionPlaces = 0))
    }
}
