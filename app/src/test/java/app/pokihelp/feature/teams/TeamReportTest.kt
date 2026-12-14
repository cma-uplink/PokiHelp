package app.pokihelp.feature.teams

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamReportTest {
    private val data = RealData.data

    @Test fun iceOnlyCoverage() {
        val report = teamOffense(data, teamOf(weavileSlot).slots) // Triple Axel and Ice Shard: Ice only
        assertEquals(18, report.size)
        assertEquals(setOf("Fire", "Water", "Ice", "Steel"), report.filter { it.resistsAll }.map { it.type }.toSet())
        val dragon = report.single { it.type == "Dragon" }
        assertEquals(2.0, dragon.best, 0.0)
        assertEquals(1, dragon.superEffective)
        assertFalse(dragon.gap)
        assertTrue(report.single { it.type == "Normal" }.let { it.gap && !it.resistsAll })
        assertTrue(report.first().gap) // gaps first
    }

    @Test fun statusMovesAndEmptyTeamsHaveNoCoverage() {
        assertEquals(emptyList<OffenseCoverage>(), teamOffense(data, teamOf(snorlaxSlot).slots))
        assertEquals(emptyList<OffenseCoverage>(), teamOffense(data, teamOf().slots))
    }

    @Test fun threatLevelsCountTheWinners() {
        val one = threatSummaries(data, teamOf(weavileSlot).slots, listOf("garchomp"), doubles = true).single()
        assertEquals(ThreatLevel.WATCH, one.level)
        assertEquals("One answer", threatLabel(one))
        val none = threatSummaries(data, teamOf(snorlaxSlot).slots, listOf("garchomp"), doubles = true).single()
        assertEquals(ThreatLevel.DANGER, none.level)
        val two = threatSummaries(data, teamOf(weavileSlot, weavileSlot).slots, listOf("garchomp", "notamon"), doubles = true).single()
        assertEquals("Handled, 2 answers", threatLabel(two))
        assertTrue(threatSummaries(data, teamOf().slots, listOf("garchomp"), doubles = true).isEmpty())
        assertEquals(MAX_META_THREATS, threatSummaries(data, teamOf(weavileSlot).slots, data.species.take(10).map { it.id }, true).size)
    }
}
