package app.pokihelp.core.data.pro

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchLogTest {
    private val key = stringPreferencesKey("matches_json")
    private fun match(id: String, at: Long, result: MatchResult = MatchResult.WIN) = MatchRecord(id, at, BattleFormat.DOUBLES, result)

    @Test fun recordsRoundTripNewestFirst() = runBlocking {
        val store = MatchLogStore(MemoryPrefsStore())
        assertEquals(MatchLogState(emptyList()), store.state.first())
        val full = match("a", 100).copy(
            teamId = "t1", teamName = "Rain", teamHash = "abc", myBrought = listOf("pelipper"), oppPreview = listOf("garchomp"),
            reveals = listOf(Reveal("garchomp", item = "choicescarf", moves = listOf("earthquake"), speedMin = 150, speedMax = 169)),
            rating = 1500, note = "close", source = MatchSource.TRACKER, setId = "s1", game = 2, replayId = "gen9x-1",
        )
        assertTrue(store.update { it + full })
        assertTrue(store.update { it + match("b", 200, MatchResult.LOSS) })
        assertEquals(listOf("b", "a"), store.state.first().matches.map { it.id })
        assertEquals(full, store.state.first().matches.last())
    }

    @Test fun aLegacyReplayMatchStillLoadsAndRoundTrips() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = """[{"id":"r","at":5,"format":"DOUBLES","result":"WIN","source":"REPLAY","replayId":"gen9x-1"}]""" }
        val store = MatchLogStore(ds)
        val loaded = store.state.first().matches.single()
        assertEquals(MatchSource.REPLAY, loaded.source)
        assertEquals("gen9x-1", loaded.replayId)
        assertEquals(0, store.state.first().unreadable)
        assertTrue(store.update { it + match("b", 9) }) // written back with the legacy entry intact
        assertEquals(loaded, MatchLogStore(ds).state.first().matches.last())
    }

    /** A match exactly as 0.51 wrote it, every default in place: it loads whole, gets no made-up version, and is written back unchanged. */
    @Test fun aMatchSavedBeforeTheVersionKeySurvives() = runBlocking {
        val old = """{"id":"a","at":100,"format":"DOUBLES","result":"LOSS","teamId":"t1","teamName":"Rain","teamHash":"dde498fe7bfa","myBrought":["pelipper"],"myLeads":["pelipper"],""" +
            """"oppPreview":["garchomp"],"oppBrought":["garchomp"],"oppLeads":[],"reveals":[{"speciesId":"garchomp","item":"choicescarf"}],"rating":1500,"opponentName":"","note":"close","source":"TRACKER","setId":"s1","game":2,"replayId":null}"""
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = "[$old]" }
        val store = MatchLogStore(ds)
        assertEquals(0, store.state.first().unreadable)
        val loaded = store.state.first().matches.single()
        assertEquals("" to "dde498fe7bfa", loaded.versionKey to loaded.teamHash)
        assertEquals(listOf(1500, "close", "s1", 2), listOf(loaded.rating, loaded.note, loaded.setId, loaded.game))
        assertTrue(store.update { it + match("b", 200).copy(versionKey = "0123456789ab") })
        val both = MatchLogStore(ds).state.first().matches
        assertEquals(loaded, both.last())
        assertEquals("0123456789ab", both.first().versionKey)
    }

    @Test fun anUnreadableEntryIsKeptAndWrittenBack() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = """[{"id":"a","at":1,"format":"DOUBLES","result":"WIN"},{"id":"x","at":2,"format":"TRIPLES","result":"WIN"}]""" }
        val store = MatchLogStore(ds)
        assertEquals(1, store.state.first().unreadable)
        assertTrue(store.update { it + match("b", 3) })
        assertEquals(listOf("b", "a"), store.state.first().matches.map { it.id })
        assertTrue("\"TRIPLES\"" in ds.data.first()[key]!!)
    }

    @Test fun anUnreadableListIsAnErrorAndNeverOverwritten() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = "{not json" }
        val store = MatchLogStore(ds)
        assertTrue(store.state.first().error)
        assertFalse(store.update { it + match("b", 3) })
        assertEquals("{not json", ds.data.first()[key])
        assertTrue(MatchLogStore(FlakyStore(failReads = true)).state.first().error)
        assertFalse(MatchLogStore(FlakyStore(failWrites = 1)).update { it + match("a", 1) })
    }

    @Test fun aRecordOlderThanAllAtTheCapIsRefusedNotLost() = runBlocking {
        val store = MatchLogStore(MemoryPrefsStore())
        assertTrue(store.update { (1..MAX_MATCHES).map { match("m$it", 100L + it) } })
        assertFalse(store.update { it + match("old", 1) }) // the cap would drop it at once
        val ids = store.state.first().matches.map { it.id }
        assertEquals(MAX_MATCHES, ids.size)
        assertFalse("old" in ids)
    }

    @Test fun addingPastTheCapDropsTheOldest() = runBlocking {
        val store = MatchLogStore(MemoryPrefsStore())
        assertTrue(store.update { (1..MAX_MATCHES).map { match("m$it", it.toLong()) } })
        assertTrue(store.update { it + match("new", MAX_MATCHES + 1L) })
        val ids = store.state.first().matches.map { it.id }
        assertEquals(MAX_MATCHES, ids.size)
        assertEquals("new", ids.first())
        assertFalse("m1" in ids)
    }
}
