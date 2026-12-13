package app.pokihelp.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamsStoreTest {
    private val key = stringPreferencesKey("teams_json")

    @Test fun teamsRoundTripThroughJson() = runBlocking {
        val store = TeamsStore(tempPrefsStore())
        assertEquals(TeamsState(emptyList()), store.teams.first())
        val team = Team("a", "Rain", List(6) { TeamSlot() }.toMutableList().also {
            it[0] = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        })
        assertTrue(store.update { it + team })
        assertEquals(TeamsState(listOf(team)), store.teams.first())
    }

    @Test fun oneUnreadableTeamHidesOnlyItselfAndIsKeptOnWrite() = runBlocking {
        val ds = MemoryPrefsStore() // file stores flake on Windows when written right after a read (rename race)
        val bad = """{"id":"x","name":"From the future","slots":[{"nature":"SPICY"}]}"""
        ds.edit { it[key] = """[{"id":"a","name":"Rain"},$bad]""" }
        val store = TeamsStore(ds)
        val s = store.teams.first()
        assertEquals(listOf("Rain"), s.teams.map { it.name })
        assertEquals(1, s.unreadable)
        assertTrue(store.update { it + Team("b", "Sun") })
        assertEquals(listOf("Rain", "Sun"), store.teams.first().teams.map { it.name })
        assertTrue("bad entry written back unchanged", "\"SPICY\"" in ds.data.first()[key]!!)
    }

    @Test fun unreadableListIsAnErrorAndNeverOverwritten() = runBlocking {
        val ds = MemoryPrefsStore() // file stores flake on Windows when written right after a read (rename race)
        ds.edit { it[key] = "{not json" }
        val store = TeamsStore(ds)
        assertTrue(store.teams.first().error)
        assertFalse(store.update { it + Team("b", "New") })
        assertEquals("{not json", ds.data.first()[key])
    }

    @Test fun readFailureIsAnErrorNotACrash() = runBlocking {
        assertTrue(TeamsStore(FlakyStore(failReads = true)).teams.first().error)
    }

    @Test fun writeFailureReportsFalse() = runBlocking {
        val store = TeamsStore(FlakyStore(failWrites = 1))
        assertFalse(store.update { it + Team("a", "A") })
        assertTrue(store.update { it + Team("a", "A") })
    }
}
