package app.pokihelp.feature.dex

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.Preferences
import app.pokihelp.feature.teams.page.TeamSlotRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Open" after a Pokémon was added to a team, and what the sheets put first: the teams and threats used last. */
class OpenOnAddedTest {
    @Test fun theSlotIsAskedOnceForItsTeamOnly() {
        TeamSlotRequest.request("a", 4, now = 0)
        assertNull(TeamSlotRequest.take("b", now = 10))
        assertEquals(4, TeamSlotRequest.take("a", now = 20))
        assertNull(TeamSlotRequest.take("a", now = 30))
        TeamSlotRequest.request("a", 4, now = 0)
        assertNull(TeamSlotRequest.take("a", now = TeamSlotRequest.TTL_MS + 1))
    }

    /** An open team page listens to the count, so "Open" works when that page is already on top. */
    @Test fun everyRequestIsAnnounced() {
        val before = TeamSlotRequest.asked.value
        TeamSlotRequest.request("a", 1); TeamSlotRequest.request("a", 1)
        assertEquals(before + 2, TeamSlotRequest.asked.value)
        assertEquals(1, TeamSlotRequest.take("a"))
    }

    @Test fun lastOpenedTeamsAndThreatsComeFirst() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        listOf("a", "b", "a").forEach { p.setTeamTab(it, "SUMMARY") }
        assertEquals(listOf("a", "b"), p.recentTeamIds.first())
        listOf("garchomp", "rillaboom", "garchomp", "sneasler", "pelipper").forEach { p.addRecentThreat(it) }
        assertEquals(listOf("pelipper", "sneasler", "garchomp"), p.recentThreats.first())
    }
}
