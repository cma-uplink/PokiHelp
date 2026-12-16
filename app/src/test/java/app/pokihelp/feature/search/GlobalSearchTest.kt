package app.pokihelp.feature.search

import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    private val tools = searchTools()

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
        assertEquals(listOf("a"), matchTeams("rain", teams).map { it.id })
        assertEquals(listOf("b"), matchTeams("trick", teams).map { it.id })
        assertTrue(matchTeams(" ", teams).isEmpty())
    }

    @Test fun `train is found by what it holds`() {
        for (q in listOf("quiz", "drill", "practice", "train")) assertEquals(q, Routes.drills(), matchTools(q, tools).first().route)
    }
}
