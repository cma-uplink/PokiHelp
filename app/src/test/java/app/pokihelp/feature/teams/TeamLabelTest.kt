package app.pokihelp.feature.teams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Copied tournament teams lead with their placing, so a two-line cut never hides it; the picker folds when chips would wrap. */
class TeamLabelTest {
    @Test fun placingComesFirst() {
        assertEquals("1st · Intimidators Champions Challenge #59 REG M-D", teamLabel("Intimidators Champions Challenge #59 REG M-D · 1st"))
        assertEquals("Rain", teamLabel("Rain"))
        assertEquals("Untitled team", teamLabel(" "))
        assertEquals("Rain · fast", teamLabel("Rain · fast"))
    }

    @Test fun chipsOnlyWhenOneRowHoldsThem() {
        assertTrue(teamsFitAsChips(listOf("Rain", "Sun"), 300f, 1.3f))
        assertFalse(teamsFitAsChips(listOf("1st · Intimidators Champions Challenge #59 REG M-D"), 300f, 1f))
        assertFalse(teamsFitAsChips(listOf("Rain", "Sun", "Trick Room", "Tailwind"), 300f, 1.3f))
    }
}
