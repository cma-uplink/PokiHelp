package app.pokihelp.feature.teams

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import app.pokihelp.feature.backup.BackupService
import app.pokihelp.feature.backup.restoreSentence

/** Back up on one phone, restore on another: the whole path but the file picker. */
@OptIn(ExperimentalCoroutinesApi::class)
class TeamBackupFlowTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private fun service(store: TeamsStore, mine: CollectionStore? = null, saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Default))) = BackupService(store, saver, mine, work = Dispatchers.Unconfined)
    private suspend fun BackupService.said(json: String) = restoreSentence(restore(json))

    @Test fun backupThenRestoreOnAnotherPhone() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("teams_json")] = """[{"id":"a","name":"Rain","folder":"VGC","note":"n"},{"id":"x","slots":[{"nature":"SPICY"}]}]""" }
        val phone = TeamsStore(ds)
        val b = service(phone).backupJson()
        assertEquals(1, b.unreadable)

        val other = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        other.update { listOf(Team("mine", "Mine")) }
        val vm = service(other)
        assertEquals("Restored 1 team.", vm.said(b.json))
        assertEquals(listOf(Team("mine", "Mine"), Team("a", "Rain", folder = "VGC", note = "n")), other.teams.first().teams)
        assertEquals("Nothing new to restore. 1 was already here.", vm.said(b.json))
        assertEquals(NOT_A_BACKUP, vm.said("garbage"))
        assertEquals(2, other.teams.first().teams.size)
    }

    @Test fun backupUsesUnsavedEditsButTheStoredFolder() = runBlocking<Unit> {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        store.update { listOf(Team("a", "Rain", folder = "New")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 500L }
        flaky.failWrites.set(Int.MAX_VALUE)
        saver.save(Team("a", "Rain", note = "unsaved", folder = "Old"))
        withTimeout(5_000) { saver.failing.first { "a" in it } }
        val t = (decodeBackup(service(store, saver = saver).backupJson().json) as BackupRead.Ok).teams.single()
        assertEquals("unsaved", t.note)
        assertEquals("New", t.folder)
    }

    @Test fun myPokemonTravelWithTheBackup() = runBlocking<Unit> {
        val mine = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        mine.update { listOf(OwnedEntry("garchomp", addedAt = 1), OwnedEntry("pelipper", addedAt = 2)) }
        val phone = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        phone.update { listOf(Team("a", "Rain")) }
        val b = service(phone, mine).backupJson()

        val theirs = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        theirs.update { listOf(OwnedEntry("garchomp", addedAt = 7)) }
        val other = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val vm = service(other, theirs)
        assertEquals("Restored 1 team. Added 1 Pokémon to My Pokémon.", vm.said(b.json))
        assertEquals(listOf(OwnedEntry("garchomp", addedAt = 7), OwnedEntry("pelipper", addedAt = 2)), theirs.state.first().entries)
    }
}
