package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TEAM_FOE_COUNTS
import org.junit.Assert.assertEquals
import org.junit.Test

class FoeCountSheetTest {
    @Test fun theSheetShowsTheFiveSizesAfterATopLabel() = assertEquals(listOf("10", "20", "30", "40", "50"), foeCountLabels())

    @Test fun theSavedSizeIsSelected() {
        assertEquals(1, foeCountIndex(20))
        assertEquals(4, foeCountIndex(50))
        TEAM_FOE_COUNTS.forEachIndexed { i, n -> assertEquals(i, foeCountIndex(n)) }
    }

    @Test fun anUnknownSizeShowsTheDefault() = assertEquals(1, foeCountIndex(25))

    @Test fun thePickerReadsTheListItGot() {
        assertEquals("Top 50", foesShort(Foes.Top(List(50) { "p$it" })))
        assertEquals("Top 10", foesShort(Foes.Top(List(10) { "p$it" })))
    }
}
