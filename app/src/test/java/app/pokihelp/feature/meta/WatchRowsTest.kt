package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.feature.teams.Matchup
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Watchlist's order and its Fix sheet's options; the rule lives in the sheet behind "?", the team choice is a dropdown. */
class WatchRowsTest {
    private val data = RealData.data

    private fun row(id: String, rank: Int, answers: Int) = WatchRow(
        WatchCandidate(ThreatSet(mon(id, rank, 0.1), TeamSlot(id), id), null, 0.0), List(answers) { WatchAnswer(it, "x", Matchup.WINS) },
    )

    @Test fun whatNothingAnswersComesFirstThenByUsage() {
        val rows = listOf(row("kingambit", 3, 1), row("floettemega", 11, 0), row("salamencemega", 10, 1), row("sneasler", 1, 0))
        assertEquals(listOf("sneasler", "floettemega", "kingambit", "salamencemega"), watchOrder(rows).map { it.candidate.id })
    }

    private val pelipper = TeamSlot("pelipper", "drizzle", "damprock", moves = listOf("hurricane", "weatherball", "tailwind", "protect"))
    private fun option(after: TeamSlot, gain: Double? = 0.9, cost: String? = null) = optionOf(null, data, listOf(pelipper), listOf(after), gain, "spoken", cost = cost) { null }

    @Test fun anOptionSaysWhatGoesWhatComesAndWhatItCosts() {
        val move = option(pelipper.copy(moves = listOf("hurricane", "weatherball", "tailwind", "icebeam")))!!
        assertEquals(listOf("Pelipper", "Protect", "Ice Beam", "Add", "You lose Protect"), listOf(move.name, move.before, move.after, move.button, move.cost))
        val item = option(pelipper.copy(item = "focussash"))!!
        assertEquals(listOf("Damp Rock", "Focus Sash", "Give"), listOf(item.before, item.after, item.button))
        val swap = option(TeamSlot("garchomp"))!!
        assertEquals(listOf("Garchomp", "Pelipper", "Garchomp", "Swap in"), listOf(swap.name, swap.before, swap.after, swap.button))
        assertEquals("Slower than Sneasler", option(pelipper.copy(item = "focussash"), cost = "Slower than Sneasler")!!.cost) // the engine's words win
        assertNull("nothing changed", option(pelipper))
    }

    @Test fun anEmptyPlaceGivesNothingUp() {
        val o = optionOf(null, data, listOf(TeamSlot()), listOf(pelipper), 1.0, "Add Pelipper") { null }!!
        assertEquals(listOf(null, "Pelipper", "Add", null), listOf(o.before, o.after, o.button, o.cost))
    }

    @Test fun aLateChangeTakesItsPlaceByGainAndIsNotListedTwice() {
        val sash = option(pelipper.copy(item = "focussash"), gain = 0.5)!!
        val swap = option(TeamSlot("garchomp"), gain = 0.9)!!
        val berry = option(pelipper.copy(item = "sitrusberry"), gain = 0.2)!!
        assertEquals(listOf(swap, sash, berry), withBest(listOf(swap, berry), sash))
        assertEquals(listOf(swap, sash), withBest(listOf(sash), swap))
        assertEquals(listOf(swap, sash), withBest(listOf(swap, sash), option(pelipper.copy(item = "focussash"), gain = 0.5)))
        assertEquals(listOf(swap), withBest(listOf(swap), null))
    }

    @Test fun gainsHaveASign() {
        assertEquals("+0.9" to true, gainText(0.94))
        assertEquals("−1.2" to false, gainText(-1.2))
        assertEquals("0.0" to null, gainText(0.04))
    }

    @Test fun theRuleIsInTheSheet() {
        val src = File("src/main/java/app/pokihelp/feature/meta/WatchlistUi.kt").readText()
        assertTrue("listOf(WATCH_NOTE, WATCH_RULE)" in src)
        assertFalse("HonestyNote(WATCH_RULE" in src)
        for (s in listOf("New on list", "\"Fix\"", "\"Fix ", "No gaps found", "No team yet", "Usual set", "Find counters")) assertTrue(s, s in src)
    }

    @Test fun teamChoiceIsAlwaysADropdown() {
        val src = File("src/main/java/app/pokihelp/feature/teams/TeamPicker.kt").readText()
        assertFalse("PixelFilterChip" in src || "teamsFitAsChips" in src)
        assertTrue("Choose a team" in src)
    }
}
