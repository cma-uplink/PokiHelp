package app.pokihelp.feature.search

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.domain.search
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    private val tools = searchTools()

    @Test fun `an ability typed in full leads to the Pokémon that have it`() {
        val data = RealData.data
        val (ability, count) = abilityShortcut("Intimidate", search("Intimidate", data).abilities, data)!!
        assertEquals("intimidate", ability.id)
        assertEquals("ability:intimidate", abilityQuery(ability))
        // The count is what the search then lists for that filter.
        val holders = search(abilityQuery(ability), data)
        assertTrue(count > 0)
        assertEquals(holders.speciesTotal, count)
        assertTrue(holders.species.all { ability.id in listOf(it.abilities.slot0, it.abilities.slot1, it.abilities.hidden) })
        assertNull(abilityShortcut("intim", search("intim", data).abilities, data)) // half a name: only the ability row
    }

    @Test fun `tools match by name or extra words`() {
        assertEquals(Routes.CALC, matchTools("calc", tools).first().route)
        assertEquals(Routes.SPEED, matchTools("speed", tools).first().route)
        assertEquals(Routes.SETTINGS, matchTools("report", tools).first().route)
        assertTrue(matchTools("", tools).isEmpty())
    }

    @Test fun `every tool has a distinct route`() {
        assertEquals(tools.size, tools.map { it.route }.toSet().size)
    }

    @Test fun `teams match by name`() {
        val teams = listOf(TeamListItem("a", "Rain team", emptyList()), TeamListItem("b", "Trick Room", emptyList()))
        assertEquals(listOf("a"), matchTeams("rain", teams).map { it.team.id })
        assertEquals(listOf("b"), matchTeams("trick", teams).map { it.team.id })
        assertTrue(matchTeams(" ", teams).isEmpty())
    }

    @Test fun `teams match by a Pokémon on them, after the ones with the name`() {
        fun member(name: String) = TeamMember(name, "dragon", name)
        val teams = listOf(TeamListItem("a", "Rain", listOf(member("Garchomp"), member("Gastly"))), TeamListItem("b", "Ga team", emptyList()), TeamListItem("c", "Sun", listOf(member("Empty slot"))))
        assertEquals(listOf(FoundTeam(teams[1]), FoundTeam(teams[0], "Garchomp")), matchTeams("ga", teams))
        assertTrue(matchTeams("garchmop", teams).none { it.has != null }) // a typo never claims a member
        assertTrue(matchTeams("empty", teams).isEmpty())
    }

    @Test fun `train is found by what it holds`() {
        for (q in listOf("quiz", "drill", "practice", "train")) assertEquals(q, Routes.drills(), matchTools(q, tools).first().route)
    }
}
