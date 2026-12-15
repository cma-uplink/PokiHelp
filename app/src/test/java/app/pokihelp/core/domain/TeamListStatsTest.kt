package app.pokihelp.core.domain

import app.pokihelp.core.data.meta.MetaFixtures.Row
import app.pokihelp.core.data.meta.MetaFixtures.teamListFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Made-up teams; letters stand for species ids. */
class TeamListStatsTest {
    private var filler = 0
    /** [ids] plus fillers seen on no other team, so only the named Pokémon repeat. */
    private fun six(vararg ids: String) = ids.toList() + List(6 - ids.size) { "z${filler++}" }

    @Test fun usageIsTheShareOfTeamsWithEachPokemon() {
        val f = teamListFile(listOf(Row(six("a", "b"), 5, 1), Row(six("a", "c"), 4, 2), Row(six("a"), 3, 3), Row(six("b"), 2, 4)))
        val u = teamUsage(f, "Reg M-D")
        assertEquals(4, u.teams)
        assertEquals(0, u.shared)
        assertEquals(SpeciesShare("a", 3, 0.75), u.species.first())
        assertEquals(SpeciesShare("b", 2, 0.5), u.species.first { it.speciesId == "b" })
        assertTrue(u.fewTeams)
    }

    @Test fun anotherRegulationOrNoFileGivesNothing() {
        val f = teamListFile(listOf(Row(six("a"), 1, 0)))
        listOf(teamUsage(f, "Reg M-C"), teamUsage(null, "Reg M-D"), teamUsage(f, "Reg M-C", listOf("a"))).forEach {
            assertEquals(0, it.teams)
            assertTrue(it.species.isEmpty())
        }
        assertEquals(WinRate(0, 0, 0, 0), winRate(f, "Reg M-C", "a"))
    }

    @Test fun withThesePartnersUsesTeamsSharingAllOfThemWhenThereAreEnough() {
        val f = teamListFile(List(10) { Row(six("a", "b", "c"), 1, 1) } + List(5) { Row(six("a", "d"), 1, 1) })
        val u = teamUsage(f, "Reg M-D", listOf("a", "b"))
        assertEquals(2, u.shared)
        assertEquals(10, u.teams)
        assertFalse(u.fewTeams)
        assertEquals(SpeciesShare("c", 10, 1.0), u.species.first())
        assertTrue("the partial team is not offered back", u.species.none { it.speciesId in setOf("a", "b") })
    }

    @Test fun tooFewTeamsFallBackToFewerSharedPokemonAndSayWhich() {
        val f = teamListFile(List(3) { Row(six("a", "b", "c"), 1, 1) } + List(9) { Row(six("a", "d"), 1, 1) } + List(4) { Row(six("e"), 1, 1) })
        val u = teamUsage(f, "Reg M-D", listOf("a", "b", "c"))
        assertEquals(1, u.shared)
        assertEquals(12, u.teams)
        assertEquals(SpeciesShare("d", 9, 0.75), u.species.first())
        val few = teamUsage(f, "Reg M-D", listOf("e", "b"))
        assertEquals(1, few.shared) // never falls back to the whole format
        assertEquals(7, few.teams) // 4 with e, 3 with b
        assertTrue(few.fewTeams)
        val asked = teamUsage(f, "Reg M-D", listOf("a", "b", "c"), shared = 1)
        assertEquals(1, asked.shared) // the caller may ask for fewer than all
        assertEquals(12, asked.teams)
    }

    @Test fun winRateCountsTiesAsHalfAndHidesTheRateUnderTwentyTeams() {
        val f = teamListFile(List(19) { Row(six("a"), 3, 1) } + Row(six("b"), 2, 1, 1))
        val a = winRate(f, "Reg M-D", "a")
        assertEquals(WinRate(57, 19, 0, 19), a)
        assertNull(a.rate)
        val g = teamListFile(List(20) { Row(six("a"), 3, 1) } + Row(six("a"), 0, 1, 2))
        assertEquals((60 + 1.0) / (60 + 21 + 2), winRate(g, "Reg M-D", "a").rate!!, 1e-9)
        assertEquals(WinRate(0, 0, 0, 0), winRate(g, "Reg M-D", "zzz"))
    }

    @Test fun theSourceNoteSaysWhereTheTeamsComeFrom() {
        assertTrue(TEAM_LIST_SOURCE_NOTE.contains("online"))
    }
}
