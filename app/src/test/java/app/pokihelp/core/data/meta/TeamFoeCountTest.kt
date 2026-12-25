package app.pokihelp.core.data.meta

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.teamFoeCountOf
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The team page's top list size: the saved choice, and the threat list reading it. */
class TeamFoeCountTest {
    private val data = RealData.data
    private val ids = data.speciesById.keys.sorted().take(60)

    @Test fun theChoicesAreTopTenToFiftyAndTwentyIsTheDefault() {
        assertEquals(listOf(10, 20, 30, 40, 50), TEAM_FOE_COUNTS)
        assertEquals(20, TEAM_FOE_COUNT_DEFAULT)
        assertEquals(20, teamFoeCountOf(null))
        assertEquals(20, teamFoeCountOf(25)) // not a choice: the default
        assertEquals(50, teamFoeCountOf(50))
    }

    @Test fun theCountIsSavedOnlyWhenItIsAChoice() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(20, p.teamFoeCount.first())
        assertTrue(p.setTeamFoeCount(50))
        assertEquals(50, p.teamFoeCount.first())
        assertFalse(p.setTeamFoeCount(60))
        assertFalse(p.setTeamFoeCount(0))
        assertEquals(50, p.teamFoeCount.first())
        assertTrue(p.setTeamFoeCount(10))
        assertEquals(10, p.teamFoeCount.first())
    }

    @Test fun liveThreatIdsTakeTheTopN() {
        val f = format(*ids.mapIndexed { i, id -> mon(id, i + 1, 0.0, null) }.toTypedArray())
        assertEquals(ids.take(50), liveThreatIds(f, data, 50))
        assertEquals(ids.take(TOP_THREATS), liveThreatIds(f, data))
        TEAM_FOE_COUNTS.forEach { n -> assertEquals(liveThreatIds(f, data, 50).take(n), liveThreatIds(f, data, n)) } // a smaller list is a prefix
    }

    @Test fun theLiveListOfFiftyWaitsForAllFiftySets() {
        val set = listOf(Share("protect", 0.5))
        // The top 30 have sets, the rest only a rank.
        val f = format(*ids.mapIndexed { i, id -> if (i < 30) mon(id, i + 1, 0.0, null, moves = set) else mon(id, i + 1, 0.0, null) }.toTypedArray()).copy(rankOnly = true)
        val live = LiveRankings(f, "2026-12-22", 0L)
        assertNotNull(liveUsage(live, null, data, 20))
        assertNotNull(liveUsage(live, null, data, 30))
        assertNull(liveUsage(live, null, data, 40)) // one list never mixes ladder and Smogon entries
        assertNull(liveUsage(live, null, data, 50))
    }
}
