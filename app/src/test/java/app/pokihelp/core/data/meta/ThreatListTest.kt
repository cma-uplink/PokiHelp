package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThreatListTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val lists = parseTeamListFile(File("src/main/assets/meta/team-lists.json").readText())
    private val tours = parseTournamentFile(File("src/main/assets/meta/tournaments.json").readText())
    private fun list(s: ThreatSettings, doubles: Boolean = true) = threatList(s, doubles, data, usage, lists, tours) { listOf("garchomp") }

    @Test fun ladderTakesTheChosenCountInRankOrder() {
        val ten = list(ThreatSettings(10))
        val thirty = list(ThreatSettings(30))
        assertEquals(10, ten.ids.size)
        assertEquals(30, thirty.ids.size)
        assertEquals(ten.ids, thirty.ids.take(10))
        assertTrue(ten.sets.isEmpty()) // ladder sets come from the usage file, as today
        assertEquals("Top 10 on the Smogon ladder, ${usage.doubles!!.month}", ten.header)
    }

    @Test fun tournamentsRankByTeamsThatCarryThemAndBringTheirTop8Sets() {
        val t = list(ThreatSettings(20, ThreatSource.TOURNAMENTS))
        assertEquals(20, t.ids.size)
        val counts = lists.species.indices.associate { i -> lists.species[i] to lists.teams.count { row -> i in row.take(6) } }
        assertEquals(t.ids, t.ids.sortedByDescending { counts[it] ?: 0 }) // most carried first
        t.sets.forEach { (id, slot) -> assertEquals(id, slot.speciesId) }
        assertTrue(t.header.startsWith("Top 20 in tournament teams, ${lists.from} to ${lists.to}"))
    }

    @Test fun singlesHasNoTournamentListSoItUsesTheLadder() {
        assertEquals(list(ThreatSettings(20), doubles = false).ids, list(ThreatSettings(20, ThreatSource.TOURNAMENTS), doubles = false).ids)
    }
}
