package app.pokihelp.feature.ranked

import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun leavingAsksOnlyWhenTheDraftDiffersFromWhereItStarted() {
        val start = MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN)
        assertFalse(unsavedMatchEdit(null, null)) // still loading
        assertFalse(unsavedMatchEdit(start, start))
        assertTrue(unsavedMatchEdit(start.copy(note = "gg"), start))
        assertFalse(unsavedMatchEdit(start.copy(note = "gg").copy(note = ""), start)) // typed and cleared again
    }

    @Test fun leadsAreAlwaysAmongTheBrought() {
        assertEquals(listOf("a") to listOf("a"), pickLead(emptyList(), emptyList(), "a", 4, 2)) // a lead joins brought
        assertEquals(listOf("a", "b", "c", "d") to emptyList<String>(), pickLead(listOf("a", "b", "c", "d"), emptyList(), "e", 4, 2)) // brought full: refused
        assertEquals(listOf("a") to listOf("a"), pickLead(listOf("a"), listOf("a"), "b", 4, 1)) // leads full
        assertEquals(listOf("b") to emptyList<String>(), pickBrought(listOf("a", "b"), listOf("a"), "a", 4)) // unticked brought leaves leads
        val singles = MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN, myBrought = listOf("a", "b", "c", "d"), myLeads = listOf("d", "a"))
            .fitFormat(BattleFormat.SINGLES)
        assertEquals(listOf("a", "b", "c"), singles.myBrought)
        assertEquals(listOf("a"), singles.myLeads) // "d" left brought, so it left the leads
    }

    @Test fun theBringLineCounts() {
        assertEquals("Bring 4 of 4 · Lead 2 of 2", bringLine(4, 2, BattleFormat.DOUBLES))
        assertEquals("Bring 1 of 3 · Lead 0 of 1", bringLine(1, 0, BattleFormat.SINGLES))
    }

    @Test fun aPastedSixKeepsTheMarksThatStillFit() {
        val old = MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN, oppPreview = listOf("a", "b", "c"), oppBrought = listOf("a", "b"), oppLeads = listOf("a"))
        val now = withPastedSix(old, listOf("b", "b", "d", "e", "f", "g", "h", "i"))
        assertEquals(listOf("b", "d", "e", "f", "g", "h"), now.oppPreview)
        assertEquals(listOf("b"), now.oppBrought)
        assertEquals(emptyList<String>(), now.oppLeads)
    }

    @Test fun aZeroRatingIsNoRating() {
        assertNull(parseRating("00000"))
        assertNull(parseRating(""))
        assertEquals(1540, parseRating("1,540"))
        assertEquals(12345, parseRating("123456"))
    }

    @Test fun teamNameAndHashAreKeptFromTheTimeOfTheMatch() {
        val now = Team("t", "Rain v2", listOf(TeamSlot("kingdra")))
        val other = Team("u", "Sun", listOf(TeamSlot("charizard")))
        val old = MatchRecord("m", 1, BattleFormat.DOUBLES, MatchResult.WIN, teamId = "t", teamName = "Rain", teamHash = "aaaaaaaaaaaa", versionKey = "bbbbbbbbbbbb")

        assertEquals(old, withTeam(old.copy(note = "x"), old, now).copy(note = "")) // same team: name and hash at the time
        val moved = withTeam(old.copy(teamId = "u"), old, other)
        assertEquals("Sun", moved.teamName)
        assertEquals(teamHash(other.slots) to versionKey(other.slots), moved.teamHash to moved.versionKey)
        val none = withTeam(old.copy(teamId = null), old, null)
        assertEquals(listOf("", "", ""), listOf(none.teamName, none.teamHash, none.versionKey))
        val fresh = withTeam(MatchRecord("n", 2, BattleFormat.DOUBLES, MatchResult.LOSS, teamId = "t"), null, now)
        assertEquals("Rain v2" to teamHash(now.slots), fresh.teamName to fresh.teamHash)
        assertEquals(old, withTeam(old, old, null)) // a deleted team keeps what was stored
    }
}

class MatchCapTest {
    private fun m(id: String, at: Long) = MatchRecord(id, at, BattleFormat.DOUBLES, MatchResult.WIN)
    private val full = (1..5).map { m("m$it", it * 100L) } // a cap of 5 for the pure check

    @Test fun capOutcomeSaysWhatASaveWouldDo() {
        assertEquals(CapOutcome.FITS, capOutcome(full.take(4), 0, m("new", 50), cap = 5))
        assertEquals(CapOutcome.DROPS_OLDEST, capOutcome(full, 0, m("new", 600), cap = 5))
        assertEquals(CapOutcome.TOO_OLD, capOutcome(full, 0, m("new", 50), cap = 5)) // older than every saved match
        assertEquals(CapOutcome.FITS, capOutcome(full, 0, full[2].copy(note = "edited"), cap = 5))
        assertEquals(CapOutcome.FITS, capOutcome(full, 0, full[4].copy(at = 1), cap = 5)) // re-dating at the cap keeps it
        assertEquals(CapOutcome.DROPS_OLDEST, capOutcome(full.take(4), 1, m("new", 600), cap = 5)) // unreadable entries use room
        assertEquals(CapOutcome.TOO_OLD, capOutcome(full, 1, full[4].copy(at = 1), cap = 5)) // over the cap: re-dated would fall off
        assertEquals("1,234 of 3,000 matches. When the log is full, saving removes the oldest.", nearCapText(1_234))
    }

    @Test fun theStoreNeverDropsARecordTheChangeAddedOrEdited() = runBlocking {
        val ds = MemoryPrefsStore()
        val store = MatchLogStore(ds)
        assertTrue(store.update { (1..MAX_MATCHES).map { m("m$it", 1_000L + it) } })
        // An entry a newer app version wrote: the log is now one over the cap.
        val key = stringPreferencesKey("matches_json")
        ds.edit { p -> p[key] = p[key]!!.dropLast(1) + """,{"id":"x","at":0,"format":"TRIPLES","result":"WIN"}]""" }
        assertEquals(1, store.state.first().unreadable)

        // Re-dating m5 older than all would push it off the end: refused, and the match is still there unchanged.
        assertFalse(store.update { list -> list.map { if (it.id == "m5") it.copy(at = 1) else it } })
        assertEquals(1_005L, store.state.first().matches.single { it.id == "m5" }.at)

        // A plain edit drops only the oldest untouched match (the UI warned first).
        assertTrue(store.update { list -> list.map { if (it.id == "m9") it.copy(note = "x") else it } })
        val ids = store.state.first().matches.map { it.id }
        assertEquals(MAX_MATCHES - 1, ids.size)
        assertTrue("m1" !in ids && "m9" in ids)
    }
}
