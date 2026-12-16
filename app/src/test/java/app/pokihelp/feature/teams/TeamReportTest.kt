package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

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

    @Test fun variablePowerMovesCountAndFixedDamageMovesDoNot() {
        // champions.json gives both kinds power 0; only the weight, Speed and HP moves have a type that matters.
        fun only(vararg moves: String) = teamOf(TeamSlot(speciesId = "machamp", moves = moves.toList() + List(4 - moves.size) { null })).slots
        val lowKick = teamOffense(data, only("lowkick"))
        assertEquals(2.0, lowKick.single { it.type == "Normal" }.best, 0.0)
        for (id in listOf("grassknot", "heavyslam", "heatcrash", "gyroball", "electroball", "flail", "reversal", "crushgrip", "hardpress"))
            assertEquals(id, 18, teamOffense(data, only(id)).size)
        assertEquals(emptyList<OffenseCoverage>(), teamOffense(data, only("seismictoss", "nightshade", "superfang", "counter")))
    }
}
