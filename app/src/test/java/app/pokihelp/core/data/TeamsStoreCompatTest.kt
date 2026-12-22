package app.pokihelp.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class TeamsStoreCompatTest {
    private val key = stringPreferencesKey("teams_json")

    @Test fun teamsSavedBeforeNotesAndFoldersStillLoad() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        // Exactly what 0.9.0 wrote: no "note", no "folder".
        ds.edit {
            it[key] = """[{"id":"a","name":"Rain","slots":[{"speciesId":"garchomp","ability":"roughskin","item":null,"nature":"JOLLY",""" +
                """"sp":{"hp":0,"atk":32,"def":0,"spa":0,"spd":0,"spe":32},"moves":["earthquake",null,null,null]}]}]"""
        }
        val s = TeamsStore(ds).teams.first()
        assertEquals(0, s.unreadable)
        val team = s.teams.single()
        assertEquals("Rain", team.name)
        assertEquals("", team.note)
        assertNull(team.folder)
        assertEquals("garchomp", team.slots[0].speciesId)
    }

    @Test fun noteAndFolderRoundTrip() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        val store = TeamsStore(ds)
        assertTrue(store.update { listOf(Team("a", "Rain", note = "Lead Pelipper", folder = "VGC")) })
        val team = store.teams.first().teams.single()
        assertEquals("Lead Pelipper", team.note)
        assertEquals("VGC", team.folder)
    }

    @Test fun teamsSavedBeforeShinyAndKeepStillLoad() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        ds.edit {
            it[key] = """[{"id":"a","name":"Rain","slots":[{"speciesId":"garchomp","ability":"roughskin","item":null,"nature":"JOLLY",""" +
                """"sp":{"hp":0,"atk":32,"def":0,"spa":0,"spd":0,"spe":32},"moves":["earthquake",null,null,null]}]}]"""
        }
        val slot = TeamsStore(ds).teams.first().teams.single().slots[0]
        assertFalse(slot.shiny)
        assertEquals(emptySet<Int>(), slot.keep)
    }

    @Test fun shinyAndKeepRoundTrip() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore())
        val t = Team("a", "Rain", listOf(TeamSlot("garchomp", shiny = true, keep = setOf(0, 2))))
        assertTrue(store.update { listOf(t) })
        assertEquals(t, store.teams.first().teams.single())
    }
}
