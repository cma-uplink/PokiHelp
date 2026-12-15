package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamCardNameTest {
    private val name = "Intimidators Champions Challenge #59 REG M-D · 1st"

    @Test fun wholeWhenItFits() = assertEquals(name, shortenKeepingTail(name) { true })
    @Test fun thePlacingIsKeptAndTheNameShortened() {
        val shown = shortenKeepingTail(name) { it.length <= 30 }
        assertEquals("Intimidators Champions… · 1st", shown)
        assertTrue(shown.endsWith(" · 1st"))
    }
    @Test fun atLeastOneWord() = assertEquals("Intimidators… · 1st", shortenKeepingTail(name) { false })
    @Test fun noPlacingLeavesTheNameToTheEllipsis() = assertEquals("Rain Balance team", shortenKeepingTail("Rain Balance team") { false })
}
