package app.pokihelp.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.core.domain.Nature
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class TeamsStoreTest {
    private fun dataStore() = PreferenceDataStoreFactory.create {
        File.createTempFile("teams", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
    }

    @Test fun teamsRoundTripThroughJson() = runBlocking {
        val store = TeamsStore(dataStore())
        assertEquals(emptyList<Team>(), store.teams.first())
        val team = Team("a", "Rain", List(6) { TeamSlot() }.toMutableList().also {
            it[0] = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        })
        store.update { it + team }
        assertEquals(listOf(team), store.teams.first())
    }

    @Test fun unreadableJsonIsNeverOverwritten() = runBlocking {
        val ds = dataStore()
        val key = stringPreferencesKey("teams_json")
        ds.edit { it[key] = "{not json" }
        val store = TeamsStore(ds)
        assertEquals(emptyList<Team>(), store.teams.first())
        store.update { it + Team("b", "New") }
        assertEquals("{not json", ds.data.first()[key])
    }
}
