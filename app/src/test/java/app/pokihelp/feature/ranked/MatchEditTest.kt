package app.pokihelp.feature.ranked

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchEditTest {
    @Test fun chipsToggleUpToTheCap() {
        assertEquals(listOf("a"), toggleCapped(emptyList(), "a", 2))
        assertEquals(listOf("a", "b"), toggleCapped(listOf("a"), "b", 2))
        assertEquals(listOf("a", "b"), toggleCapped(listOf("a", "b"), "c", 2)) // full: unchanged
        assertEquals(listOf("b"), toggleCapped(listOf("a", "b"), "a", 2))
        assertEquals(4, broughtCap(BattleFormat.DOUBLES)); assertEquals(3, broughtCap(BattleFormat.SINGLES))
        assertEquals(2, leadCap(BattleFormat.DOUBLES)); assertEquals(1, leadCap(BattleFormat.SINGLES))
    }

    @Test fun teamNameAndHashAreKeptFromTheTimeOfTheMatch() {
        val now = Team("t", "Rain v2", listOf(TeamSlot("kingdra")))
        val other = Team("u", "Sun", listOf(TeamSlot("charizard")))
        val old = MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", teamHash = "aaaaaaaaaaaa")

        assertEquals(old, withTeam(old.copy(note = "x"), old, now).copy(note = "")) // same team: name and hash at the time
        val moved = withTeam(old.copy(teamId = "u"), old, other)
        assertEquals("Sun", moved.teamName)
        assertEquals(teamHash(other.slots), moved.teamHash)
        val none = withTeam(old.copy(teamId = null), old, null)
        assertEquals("" to "", none.teamName to none.teamHash)
        val fresh = withTeam(MatchRecord("n", 2, BattleFormat.DOUBLES, MatchResult.LOSS, teamId = "t"), null, now)
        assertEquals("Rain v2" to teamHash(now.slots), fresh.teamName to fresh.teamHash)
        assertEquals(old, withTeam(old, old, null)) // a deleted team keeps what was stored
    }
}
