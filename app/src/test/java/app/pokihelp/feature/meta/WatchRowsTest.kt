package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.feature.teams.Matchup
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Watchlist's order; the rule lives in the sheet behind "?", the team choice is a dropdown. */
class WatchRowsTest {
    private val data = RealData.data

    private fun row(id: String, rank: Int, answers: Int) = WatchRow(
        WatchCandidate(ThreatSet(mon(id, rank, 0.1), TeamSlot(id), id), null, 0.0), List(answers) { WatchAnswer(it, "x", Matchup.WINS) },
    )

    @Test fun whatNothingAnswersComesFirstThenByUsage() {
        val rows = listOf(row("kingambit", 3, 1), row("floettemega", 11, 0), row("salamencemega", 10, 1), row("sneasler", 1, 0))
        assertEquals(listOf("sneasler", "floettemega", "kingambit", "salamencemega"), watchOrder(rows).map { it.candidate.id })
    }

    @Test fun theRuleIsInTheSheet() {
        val src = File("src/main/java/app/pokihelp/feature/meta/WatchlistUi.kt").readText()
        assertTrue("listOf(WATCH_NOTE, WATCH_RULE)" in src)
        assertFalse("HonestyNote(WATCH_RULE" in src)
        for (s in listOf("New on list", "\"Fix\"", "\"Fix ", "No gaps found", "No team yet")) assertTrue(s, s in src)
    }

    @Test fun teamChoiceIsAlwaysADropdown() {
        val src = File("src/main/java/app/pokihelp/feature/teams/TeamPicker.kt").readText()
        assertFalse("PixelFilterChip" in src || "teamsFitAsChips" in src)
        assertTrue("Choose a team" in src)
    }
}
