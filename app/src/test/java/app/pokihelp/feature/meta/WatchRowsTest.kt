package app.pokihelp.feature.meta

import app.pokihelp.core.data.meta.MetaFixtures.mon
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frame 53 (Q96, Q97): the watchlist row keeps rank and share, the rule lives in the sheet, the team choice is a dropdown. */
class WatchRowsTest {
    @Test fun smogonRowsKeepRankAndShare() = assertEquals("#1 · 41.4%", watchValueText(mon("garchomp", 1, 0.414), rankOnly = false))

    @Test fun liveRowsShowRankOnly() = assertEquals("#3", watchValueText(mon("garchomp", 3, 0.0), rankOnly = true))

    @Test fun theRuleMovedIntoTheSheet() {
        val src = File("src/main/java/app/pokihelp/feature/meta/WatchlistUi.kt").readText()
        assertEquals(2, Regex("notes = listOf\\(WATCH_RULE\\)").findAll(src).count())
        assertFalse("HonestyNote(WATCH_RULE" in src)
        for (s in listOf("New on list", "Find fixes", "\"Fixes\"", "Fixes for ", "WATCH_NOTE", "WATCH_EMPTY", "No gaps found", "Make a team to see its watchlist.", "to see its watchlist.", "Its usual set: ", "Find counters"))
            assertTrue(s, s in src)
    }

    @Test fun teamChoiceIsAlwaysADropdown() {
        val src = File("src/main/java/app/pokihelp/feature/teams/TeamPicker.kt").readText()
        assertFalse("PixelFilterChip" in src || "teamsFitAsChips" in src)
        assertTrue("Choose a team" in src)
    }

    // 72 dp is the design's floor; Pro mode's 48 dp must not undercut it (gate follow-up).
    @Test fun watchRowsKeepTheirFloorInProMode() {
        val src = File("src/main/java/app/pokihelp/feature/meta/WatchlistUi.kt").readText()
        assertTrue("heightIn(min = maxOf(56.dp, dense.spriteRowMin))" in src) // owner rule 2026-12-26: 56, not 72
        assertFalse("spriteRowMin == Dense.spriteRowMin" in src)
    }
}
