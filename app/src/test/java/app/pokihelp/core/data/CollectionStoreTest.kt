package app.pokihelp.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionStoreTest {
    private val key = stringPreferencesKey("owned_json")

    @Test fun ownedKeyMapsMegasAndBattleFormesToTheBaseOnly() {
        val d = RealData.data
        fun key(id: String) = ownedKey(d.speciesById.getValue(id))
        assertEquals("garchomp", key("garchompmega"))
        assertEquals("aegislash", key("aegislashblade"))
        assertEquals("raichualola", key("raichualola")) // a regional form is its own Pokémon
        assertEquals("rotomwash", key("rotomwash"))
        assertEquals("garchomp", key("garchomp"))
        assertEquals("floetteeternal", key("floettemega")) // the data's base "floette" isn't a species
    }

    @Test fun entriesRoundTripWithBuilds() = runBlocking {
        val store = CollectionStore(MemoryPrefsStore())
        assertEquals(CollectionState(emptyList()), store.state.first())
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        val entry = OwnedEntry("garchomp", listOf(OwnedBuild("b1", "Scarf set", slot)), addedAt = 5L)
        assertTrue(store.update { it + entry + OwnedEntry("incineroar") })
        val s = store.state.first()
        assertEquals(listOf(entry, OwnedEntry("incineroar")), s.entries)
        assertEquals(setOf("garchomp", "incineroar"), s.ids)
    }

    @Test fun ownedSavedBeforeShinyStillLoads() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = """[{"speciesId":"garchomp","builds":[{"id":"1","slot":{"speciesId":"garchomp","item":"lifeorb"}}]}]""" }
        val e = CollectionStore(ds).state.first().entries.single()
        assertFalse(e.shiny)
        assertFalse(e.builds.single().slot.shiny)
        assertEquals(emptySet<Int>(), e.builds.single().slot.keep)
    }

    @Test fun oneBadEntryHidesOnlyItselfAndIsKeptOnWrite() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = """[{"speciesId":"garchomp"},{"speciesId":"x","builds":[{"id":"1","slot":{"nature":"SPICY"}}]}]""" }
        val store = CollectionStore(ds)
        val s = store.state.first()
        assertEquals(listOf("garchomp"), s.entries.map { it.speciesId })
        assertEquals(1, s.unreadable)
        assertTrue(store.update { it + OwnedEntry("incineroar") })
        assertEquals(listOf("garchomp", "incineroar"), store.state.first().entries.map { it.speciesId })
        assertTrue("bad entry written back unchanged", "\"SPICY\"" in ds.data.first()[key]!!)
    }

    @Test fun unreadableListIsAnErrorAndNeverOverwritten() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = "{not json" }
        val store = CollectionStore(ds)
        assertTrue(store.state.first().error)
        assertFalse(store.update { it + OwnedEntry("garchomp") })
        assertEquals("{not json", ds.data.first()[key])
    }

    @Test fun readOrWriteFailureIsReportedNotThrown() = runBlocking {
        assertTrue(CollectionStore(FlakyStore(failReads = true)).state.first().error)
        val store = CollectionStore(FlakyStore(failWrites = 1))
        assertFalse(store.update { it + OwnedEntry("garchomp") })
        assertTrue(store.update { it + OwnedEntry("garchomp") })
    }
}
