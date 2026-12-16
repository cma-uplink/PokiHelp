package app.pokihelp.feature.teams

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryRecorder
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Stat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamEditorViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined) // real dispatching: DataStore resumes on its own threads
    @After fun tearDown() = releaseMain()

    private suspend fun screen(vm: TeamEditorViewModel) = withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } }
    private suspend fun ready(vm: TeamEditorViewModel) = (screen(vm) as TeamEditorScreenState.Ready).ui

    private fun vm(store: TeamsStore, id: String = "a", saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }) =
        TeamEditorViewModel(data, store, saver, id, work = Dispatchers.Unconfined)

    @Test fun editsShowAtOnceRespectSpLimitsAndAreSaved() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "garchompmega") // Megas come from the stone, not the picker
        assertNull(ready(vm).team.slots[0].speciesId)
        vm.onSpecies(0, "garchomp")
        (0..32).forEach { vm.onSp(0, Stat.ATK, it) } // a slider drag
        vm.onSp(0, Stat.SPE, 40) // over the per-stat cap
        vm.onSp(0, Stat.HP, 32) // only 2 of 66 left
        vm.onMove(0, 0, "earthquake")
        vm.onMove(0, 1, "fakeout") // Garchomp can't learn it
        val slot = ready(vm).team.slots[0]
        assertEquals(Stats(2, 32, 0, 0, 0, 32), slot.sp)
        assertEquals(listOf("earthquake", null, null, null), slot.moves)
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().slots[0] == slot } }
        assertEquals(slot, saved.teams.single().slots[0])
    }

    @Test fun failedSaveIsShownAndRetriedUntilTheLatestEditIsSaved() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        flaky.failWrites.set(Int.MAX_VALUE) // disk full
        vm.onSpecies(0, "garchomp")
        withTimeout(5_000) { vm.saveFailed.first { it } }
        vm.onRename("Rain  ") // a newer edit while the old one is failing; trailing spaces are trimmed on save
        flaky.failWrites.set(0) // space freed
        withTimeout(5_000) { vm.saveFailed.first { !it } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().name == "Rain" } }.teams.single()
        assertEquals("garchomp", saved.slots[0].speciesId)
        assertEquals("Rain  ", ready(vm).team.name) // the field keeps what was typed
    }

    @Test fun missingTeamSaysSo() = runBlocking {
        assertEquals(TeamEditorScreenState.Missing, screen(vm(TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), "gone")))
    }

    @Test fun unreadableStoreSaysSo() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("teams_json")] = "{not json" }
        assertEquals(TeamEditorScreenState.Unreadable, screen(vm(TeamsStore(ds, io = Dispatchers.Unconfined))))
        assertEquals(TeamEditorScreenState.Unreadable, screen(vm(TeamsStore(FlakyStore(failReads = true), io = Dispatchers.Unconfined))))
    }

    @Test fun reopeningDuringFailingSavesShowsTheUnsavedCopyAndTheNewestEditWins() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val first = vm(store, saver = saver)
        ready(first)
        flaky.failWrites.set(Int.MAX_VALUE) // disk full
        first.onSpecies(0, "garchomp") // v1, not saved
        withTimeout(5_000) { first.saveFailed.first { it } }
        // The user leaves (first is abandoned) and opens the team again: the unsaved v1 is there, not the stored v0.
        val second = vm(store, saver = saver)
        assertEquals("garchomp", ready(second).team.slots[0].speciesId)
        assertEquals(true, second.saveFailed.value)
        second.onSpecies(1, "incineroar") // v2, built on v1
        flaky.failWrites.set(0) // space freed
        withTimeout(5_000) { second.saveFailed.first { !it } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().slots[1].speciesId != null } }.teams.single()
        assertEquals(listOf("garchomp", "incineroar"), saved.slots.take(2).map { it.speciesId })
        kotlinx.coroutines.delay(100) // no stale retry may land afterwards
        assertEquals(saved, store.teams.first().teams.single())
        assertEquals(emptyMap<String, Team>(), saver.pending.value)
    }

    @Test fun reportShowsCoverageAndMetaThreats() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", threatIds = listOf("garchomp"), format = flowOf(BattleFormat.SINGLES), work = Dispatchers.Unconfined)
        assertNull(vm.threats.value) // loading
        assertTrue(vm.hasThreats)
        assertEquals(18, ready(vm).offense.size)
        val threats = withTimeout(5_000) { vm.threats.first { !it.isNullOrEmpty() } }!!
        assertEquals(ThreatLevel.WATCH, threats.single().level)
        vm.onClearSlot(0)
        withTimeout(5_000) { vm.threats.first { it != null && it.isEmpty() } } // recomputed after the edit
    }

    @Test fun noKnownThreatIdsHideTheCard() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        assertFalse(TeamEditorViewModel(data, store, saver, "a", threatIds = listOf("notamon"), work = Dispatchers.Unconfined).hasThreats)
        assertFalse(TeamEditorViewModel(data, store, saver, "a", work = Dispatchers.Unconfined).hasThreats)
    }

    /** Waits for the editor's latest copy to be written, so no save lands after the test resets Dispatchers.Main. */
    private suspend fun saved(store: TeamsStore, vm: TeamEditorViewModel) {
        val t = ready(vm).team.let { it.copy(name = it.name.trim()) }
        withTimeout(5_000) { store.teams.first { s -> s.teams.any { it == t } } }
    }

    @Test fun applySlotReplacesTheWholeSlotAndRejectsNonTeamSpecies() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "garchomp")
        vm.onItem(0, "lifeorb")
        val build = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), listOf("fakeout", "flareblitz"))
        vm.onApplySlot(0, build)
        assertEquals(build.copy(moves = listOf("fakeout", "flareblitz", null, null)), ready(vm).team.slots[0]) // nothing kept from Garchomp
        vm.onApplySlot(1, TeamSlot("garchompmega"))
        assertNull(ready(vm).team.slots[1].speciesId)
        saved(store, vm)
    }

    @Test fun replaceTeamKeepsThisEditorsId() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onReplaceTeam(Team("other", "Restored", note = "old"))
        assertEquals(Team("a", "Restored", note = "old"), ready(vm).team)
        saved(store, vm)
    }

    @Test fun historyHearsTheFirstOpenAndEveryEdit() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val opened = mutableListOf<Team>()
        val edited = mutableListOf<Team>()
        val recorder = object : TeamHistoryRecorder {
            override fun onEdited(team: Team) { edited += team }
            override fun onOpened(team: Team) { opened += team }
        }
        val vm = TeamEditorViewModel(data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }, "a", history = recorder, work = Dispatchers.Unconfined)
        ready(vm)
        vm.onRename("Rain ")
        vm.onRename("Rain ") // no change, nothing recorded
        vm.onNote("Lead Pelipper")
        assertEquals(listOf(Team("a", "A")), opened)
        assertEquals(listOf("Rain", "Rain"), edited.map { it.name }) // recorded as saved: trimmed
        assertEquals("Lead Pelipper", edited.last().note)
        saved(store, vm)
    }

    @Test fun undoAndRedoGoThroughTheEditPath() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        assertFalse(vm.canUndo.value)
        vm.onRename("B")
        vm.onUndo()
        assertEquals("A", ready(vm).team.name)
        assertFalse(vm.canUndo.value)
        assertTrue(vm.canRedo.value)
        vm.onRedo()
        assertEquals("B", ready(vm).team.name)
        assertTrue(vm.canUndo.value)
        assertFalse(vm.canRedo.value)
        saved(store, vm)
    }
}
