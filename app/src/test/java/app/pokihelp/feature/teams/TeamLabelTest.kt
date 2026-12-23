package app.pokihelp.feature.teams

import org.junit.Assert.assertEquals
import org.junit.Test

/** Copied tournament teams lead with their placing, so a cut never hides it. */
class TeamLabelTest {
    @Test fun placingComesFirst() {
        assertEquals("1st · Intimidators Champions Challenge #59 REG M-D", teamLabel("Intimidators Champions Challenge #59 REG M-D · 1st"))
        assertEquals("Rain", teamLabel("Rain"))
        assertEquals("Untitled team", teamLabel(" "))
        assertEquals("Rain · fast", teamLabel("Rain · fast"))
    }
}
