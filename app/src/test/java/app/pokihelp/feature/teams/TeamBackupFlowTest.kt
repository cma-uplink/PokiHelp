package app.pokihelp.feature.teams

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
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

/** Back up from one phone's view model, restore on another's: the whole path but the file picker. */
@OptIn(ExperimentalCoroutinesApi::class)
class TeamBackupFlowTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private fun vm(store: TeamsStore, saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Default))) = TeamsViewModel(RealData.data, store, saver, work = Dispatchers.Unconfined)

    @Test fun backupThenRestoreOnAnotherPhone() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("teams_json")] = """[{"id":"a","name":"Rain","folder":"VGC","note":"n"},{"id":"x","slots":[{"nature":"SPICY"}]}]""" }
        val phone = TeamsStore(ds)
        val b = vm(phone).backupJson()
        assertEquals(1, b.unreadable)

        val other = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        other.update { listOf(Team("mine", "Mine")) }
        val vm = vm(other)
        vm.restoreBackup(b.json)
        assertEquals("Restored 1 team.", withTimeout(5_000) { vm.messages.first() })
        assertEquals(listOf(Team("mine", "Mine"), Team("a", "Rain", folder = "VGC", note = "n")), other.teams.first().teams)
        vm.restoreBackup(b.json)
        assertEquals("Nothing new to restore. 1 was already here.", withTimeout(5_000) { vm.messages.first() })
        vm.restoreBackup("garbage")
        assertEquals(NOT_A_BACKUP, withTimeout(5_000) { vm.messages.first() })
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
        val t = (decodeBackup(vm(store, saver).backupJson().json) as BackupRead.Ok).teams.single()
        assertEquals("unsaved", t.note)
        assertEquals("New", t.folder)
    }

    @Test fun myPokemonTravelWithTheBackup() = runBlocking<Unit> {
        val mine = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        mine.update { listOf(OwnedEntry("garchomp", addedAt = 1), OwnedEntry("pelipper", addedAt = 2)) }
        val phone = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        phone.update { listOf(Team("a", "Rain")) }
        val b = TeamsViewModel(RealData.data, phone, TeamSaver(phone, CoroutineScope(Dispatchers.Default)), mine, work = Dispatchers.Unconfined).backupJson()

        val theirs = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        theirs.update { listOf(OwnedEntry("garchomp", addedAt = 7)) }
        val other = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val vm = TeamsViewModel(RealData.data, other, TeamSaver(other, CoroutineScope(Dispatchers.Default)), theirs, work = Dispatchers.Unconfined)
        vm.restoreBackup(b.json)
        assertEquals("Restored 1 team. Added 1 Pokémon to My Pokémon.", withTimeout(5_000) { vm.messages.first() })
        assertEquals(listOf(OwnedEntry("garchomp", addedAt = 7), OwnedEntry("pelipper", addedAt = 2)), theirs.state.first().entries)
    }
}
