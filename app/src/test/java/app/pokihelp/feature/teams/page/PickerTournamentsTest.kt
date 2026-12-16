package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.MetaFixtures.Row
import app.pokihelp.core.data.meta.MetaFixtures.teamListFile
import app.pokihelp.core.domain.teamListStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Made-up teams; letters stand for species ids. */
class PickerTournamentsTest {
    private val reg = "Reg M-D"
    private var filler = 0
    private fun six(vararg ids: String) = ids.toList() + List(6 - ids.size) { "z${filler++}" }

    @Test fun withTheseSaysHowManyTeamsItRestsOn() {
        val f = teamListFile(List(9) { Row(six("a", "b", "c"), 1, 1) } + List(3) { Row(six("a", "b", "d"), 1, 1) } + List(5) { Row(six("a", "e"), 1, 1) })
        val o = withTheseOrder(f, reg, listOf("a", "b"))!!
        assertEquals("Counted from 12 teams with both of your Pokémon.", o.basis)
        assertFalse(o.few)
        assertEquals(listOf("c", "d"), o.numbers.keys.take(2))
        assertEquals("75.0%", o.numbers.getValue("c").value)
        assertEquals("9 of 12 teams", o.numbers.getValue("c").notes.single().text)
        assertEquals("Counted from 12 teams with at least 2 of your 3 Pokémon.", withTheseOrder(f, reg, listOf("a", "c", "d"))!!.basis)
    }

    @Test fun fewTeamsAndNoTeams() {
        val f = teamListFile(List(7) { Row(six("a", "b"), 1, 1) })
        val o = withTheseOrder(f, reg, listOf("a"))!!
        assertTrue(o.few)
        assertEquals("Counted from 7 teams with your Pokémon.", o.basis)
        assertNull(withTheseOrder(f, reg, emptyList()))
        assertEquals("No tournament team has any of your Pokémon.", withTheseOrder(f, reg, listOf("q"))!!.basis)
    }

    @Test fun winRateNeedsEnoughTeamsAndMatchesAndComparesWithTheAverage() {
        // a: 25 teams, 4-1 each: 100 of 125 = 80%. b: 25 teams, 1-4 each: 20%. c: 5 teams. All: 130 of 260 = 50%.
        val f = teamListFile(List(25) { Row(six("a"), 4, 1) } + List(25) { Row(six("b"), 1, 4) } + List(5) { Row(six("c"), 1, 1) })
        val o = winRateOrder(teamListStats(f, reg))
        assertEquals(listOf("a", "b"), o.numbers.keys.toList())
        assertEquals(PickNumber("80.0%", o.numbers.getValue("a").notes), o.numbers.getValue("a"))
        assertEquals("30.0 above average, 25 teams", o.numbers.getValue("a").notes.single().text)
        assertEquals("30.0 below average, 25 teams", o.numbers.getValue("b").notes.single().text)
        assertTrue(o.basis.startsWith("Counted from 55 teams. They win 50.0% on average"))
        assertTrue(winRateOrder(teamListStats(null, reg)).numbers.isEmpty())
    }

    @Test fun theDifferenceMatchesThePercentsShown() {
        assertEquals("2.6 above average", averageText(0.5049, 0.4794)) // 50.5 and 47.9
        assertEquals("Average", averageText(0.4791, 0.4794))
        assertEquals("1.0 below average", averageText(0.469, 0.479))
    }

    @Test fun theSourceNamesTheDates() =
        assertEquals("Limitless, 1 Dec 2026 to 14 Dec 2026", tournamentSource(teamListFile(listOf(Row(six("a"), 1, 0)))))
}
