package app.pokihelp.feature.collection

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.releaseMain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelsTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    // stateIn and Eagerly collectors run on Main: cancel them while the test Main is still set.
    private val vms = mutableListOf<ViewModel>()
    private fun <T : ViewModel> T.tracked() = also { vms += it }
    @After fun tearDown() { vms.forEach { it.viewModelScope.cancel() }; releaseMain() }

    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, moves = listOf("earthquake", null, null, null))

    private fun collectionVm(store: CollectionStore, teams: TeamsStore, saver: TeamSaver = TeamSaver(teams, CoroutineScope(Dispatchers.Default))) =
        CollectionViewModel(data, store, teams, saver, flowOf(StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))), { 42L }, { "id" }, work = Dispatchers.Unconfined).tracked()

    @Test fun addFromTeamsUsesUnsavedEditorCopies() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val teams = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        teams.update { listOf(Team("a", "A")) }
        // A saver whose writer never runs: the copy stays unsaved, so the test always checks the editor-copy path (no race with the write).
        val saver = TeamSaver(teams, CoroutineScope(Job().apply { cancel() }))
        saver.save(Team("a", "A", listOf(chomp)))
        val vm = collectionVm(store, teams, saver)
        vm.addFromTeams()
        assertEquals("Added 1 Pokémon and 1 build from your teams.", withTimeout(5_000) { vm.messages.first() }.text)
        assertEquals(listOf(OwnedEntry("garchomp", listOf(OwnedBuild("id", slot = chomp)), 42L)), store.state.first().entries)
    }

    @Test fun deleteBuildOffersUndo() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val b = OwnedBuild("b", "Scarf", chomp)
        store.update { listOf(OwnedEntry("garchomp", listOf(OwnedBuild("a", slot = chomp.copy(item = null)), b))) }
        val vm = collectionVm(store, TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined))
        vm.deleteBuild("garchomp", b)
        val m = withTimeout(5_000) { vm.messages.first() }
        assertEquals("Deleted Scarf", m.text)
        assertEquals(listOf("a"), store.state.first().entries.single().builds.map { it.id })
        m.undo!!()
        withTimeout(5_000) { store.state.first { it.entries.single().builds.size == 2 } }
        assertEquals(listOf("a", "b"), store.state.first().entries.single().builds.map { it.id })
    }

    @Test fun failedSavesSaySo() = runBlocking<Unit> {
        val store = CollectionStore(FlakyStore(failWrites = 1), io = Dispatchers.Unconfined)
        val vm = collectionVm(store, TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined))
        vm.add("garchomp")
        assertEquals(COLLECTION_SAVE_FAILED, withTimeout(5_000) { vm.messages.first() }.text)
        vm.markAll(listOf("garchomp", "pelipper"))
        assertEquals("Added 2 Pokémon to My Pokémon.", withTimeout(5_000) { vm.messages.first() }.text)
        assertEquals(setOf("garchomp", "pelipper"), store.state.first().ids)
    }

    @Test fun strongPicksComeFromTheBrain() = runBlocking<Unit> {
        val vm = collectionVm(CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined))
        val picks = withTimeout(5_000) { vm.strongPicks.first { it != null } }!!
        assertEquals(10, picks.size)
        assertTrue(picks.none { it.candidate.owned })
    }

    @Test fun bulkAddSavesTheTicks() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(OwnedEntry("garchomp", addedAt = 1)) }
        val vm = BulkAddViewModel(data, store, SavedStateHandle()) { 9L }.tracked()
        withTimeout(5_000) { vm.ticked.first { it != null } }
        assertTrue(vm.roster.none { it.isUpcoming || it.isMega })
        vm.toggle("garchomp"); vm.tickAll(listOf("pelipper", "incineroar"))
        val done = CompletableDeferred<Unit>()
        vm.save { done.complete(Unit) }
        withTimeout(5_000) { done.await() } // the callback comes after the write, not with it
        withTimeout(5_000) { store.state.first { "pelipper" in it.ids } }
        assertEquals(listOf(OwnedEntry("incineroar", addedAt = 9), OwnedEntry("pelipper", addedAt = 9)), store.state.first().entries)
    }

    @Test fun bulkAddTicksSurviveProcessDeath() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(OwnedEntry("garchomp", addedAt = 1)) }
        val handle = SavedStateHandle()
        val vm = BulkAddViewModel(data, store, handle).tracked()
        withTimeout(5_000) { vm.ticked.first { it != null } }
        vm.toggle("garchomp"); vm.tickAll(listOf("pelipper", "incineroar")); vm.clearAll(listOf("incineroar"))
        // Android kills the app in the background: a new view model gets only what the handle saved.
        val restored = BulkAddViewModel(data, store, SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) })).tracked()
        assertEquals(setOf("pelipper"), withTimeout(5_000) { restored.ticked.first { it != null } })
        // Nothing ticked yet: the collection as it is now.
        assertEquals(setOf("garchomp"), withTimeout(5_000) { BulkAddViewModel(data, store, SavedStateHandle()).tracked().ticked.first { it != null } })
    }

    @Test fun aBuildIsWrittenOnSaveOnly() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val scope = CoroutineScope(Dispatchers.Default)
        val vm = OwnedBuildViewModel(data, store, "garchompmega", null, scope, SavedStateHandle(), { 5L }, { "new" }).tracked()
        val ready = withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready } } as OwnedBuildState.Ready
        assertEquals("garchomp", ready.build.slot.speciesId) // a Mega page builds for its base
        assertFalse(ready.changed)
        vm.onSp(Stat.SPE, 32); vm.onItem("choicescarf")
        assertTrue((vm.state.value as OwnedBuildState.Ready).changed)
        assertTrue(store.state.first().entries.isEmpty())
        val done = CompletableDeferred<Unit>()
        vm.save { done.complete(Unit) }
        withTimeout(5_000) { done.await() }
        val b = store.state.first().entries.single().builds.single()
        assertEquals("new", b.id); assertEquals(32, b.slot.sp.spe)
        assertEquals("", b.label) // no name was given, so none is stored
        assertFalse((vm.state.value as OwnedBuildState.Ready).changed); assertFalse(vm.saveFailed.value)
        // Changing it back to what was saved leaves nothing to save.
        vm.onSp(Stat.SPE, 0); vm.onSp(Stat.SPE, 32)
        assertFalse((vm.state.value as OwnedBuildState.Ready).changed)
        vm.onLabel("x".repeat(40))
        assertEquals(BUILD_LABEL_MAX, (vm.state.value as OwnedBuildState.Ready).build.label.length)
    }

    @Test fun aFailedSaveKeepsTheDraft() = runBlocking<Unit> {
        val vm = OwnedBuildViewModel(data, CollectionStore(FlakyStore(failWrites = 1), io = Dispatchers.Unconfined), "garchomp", null, CoroutineScope(Dispatchers.Default), SavedStateHandle(), { 5L }, { "new" }).tracked()
        withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready } }
        vm.onSp(Stat.SPE, 32); vm.save { throw AssertionError("not saved") }
        withTimeout(5_000) { vm.saveFailed.first { it } }
        val s = vm.state.value as OwnedBuildState.Ready
        assertTrue(s.changed); assertEquals(32, s.build.slot.sp.spe)
    }

    @Test fun anUnsavedBuildComesBackAsItselfAfterTheProcessIsKilled() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        val scope = CoroutineScope(Dispatchers.Default)
        val handle = SavedStateHandle() // outlives the process, like the route's buildId (still null)
        var n = 0
        val first = OwnedBuildViewModel(data, store, "garchomp", null, scope, handle, { 5L }, { "id${n++}" }).tracked()
        withTimeout(5_000) { first.state.first { it is OwnedBuildState.Ready } }
        first.onSp(Stat.SPE, 32)
        // A new screen after process death: the same draft, still unsaved, with the same id.
        val again = OwnedBuildViewModel(data, store, "garchomp", null, scope, handle, { 5L }, { "id${n++}" }).tracked()
        val ready = withTimeout(5_000) { again.state.first { it is OwnedBuildState.Ready } } as OwnedBuildState.Ready
        assertEquals(32, ready.build.slot.sp.spe); assertTrue(ready.changed); assertEquals(0, ready.index)
        repeat(2) { val done = CompletableDeferred<Unit>(); again.save { done.complete(Unit) }; withTimeout(5_000) { done.await() } }
        assertEquals(listOf("id0"), store.state.first().entries.single().builds.map { it.id }) // saved twice, one build
    }

    /** The data as an update could leave it: Garchomp without Rough Skin and Earthquake, no Choice Scarf, no Pelipper. */
    private val newer = data.copy(
        species = data.species.filter { it.id != "pelipper" }.map { s ->
            if (s.id != "garchomp") s else s.copy(learnset = s.learnset - "earthquake", abilities = s.abilities.copy(slot0 = "sandveil", slot1 = null, hidden = null))
        },
        items = data.items.filter { it.id != "choicescarf" },
    )

    @Test fun newDataKeepsTheDraftWithoutWhatIsGone() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(OwnedEntry("garchomp", listOf(OwnedBuild("a", "Mine", chomp)))) }
        val vm = OwnedBuildViewModel(data, store, "garchomp", "a", CoroutineScope(Dispatchers.Default), SavedStateHandle()).tracked()
        withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready } }
        vm.onSp(Stat.SPE, 32); vm.onMove(1, "dragonclaw")
        vm.onData(newer)
        val s = withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready && it.build.slot.item == null } } as OwnedBuildState.Ready
        assertTrue(s.changed); assertEquals("Mine", s.build.label); assertEquals(32, s.build.slot.sp.spe); assertEquals(Nature.JOLLY, s.build.slot.nature)
        assertEquals("sandveil", s.build.slot.ability); assertEquals(listOf(null, "dragonclaw", null, null), s.build.slot.moves)
        assertEquals("choicescarf", store.state.first().entries.single().builds.single().slot.item) // nothing is written unasked
        vm.onData(newer.copy(species = newer.species.filter { it.id != "garchomp" }))
        withTimeout(5_000) { vm.state.first { it == OwnedBuildState.Missing } }
        vm.onData(newer) // back again: so is the draft
        assertEquals(32, (withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready } } as OwnedBuildState.Ready).build.slot.sp.spe)
    }

    @Test fun newDataKeepsTheTicks() = runBlocking<Unit> {
        val store = CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(OwnedEntry("garchomp", addedAt = 1)) }
        val vm = BulkAddViewModel(data, store, SavedStateHandle()).tracked()
        withTimeout(5_000) { vm.ticked.first { it != null } }
        vm.tickAll(listOf("pelipper", "incineroar"))
        vm.onData(newer)
        assertEquals(setOf("garchomp", "incineroar"), vm.ticked.value)
        assertTrue(vm.roster.none { it.id == "pelipper" })
        vm.onData(newer.copy(species = newer.species.filter { it.id != "garchomp" }))
        assertEquals(setOf("garchomp", "incineroar"), vm.ticked.value) // owned, so saving never removes it
    }

    /** An edit made while the save is still being written stays, as a draft. */
    @Test fun anEditDuringASaveIsKept() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val memory = MemoryPrefsStore()
        val slow = object : DataStore<Preferences> by memory {
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences { gate.await(); return memory.updateData(transform) }
        }
        val store = CollectionStore(slow, io = Dispatchers.Unconfined)
        val vm = OwnedBuildViewModel(data, store, "garchomp", null, CoroutineScope(Dispatchers.Unconfined), SavedStateHandle(), { 5L }, { "new" }).tracked()
        withTimeout(5_000) { vm.state.first { it is OwnedBuildState.Ready } }
        vm.onSp(Stat.SPE, 32)
        var left = false
        vm.save { left = true }
        vm.onItem("lifeorb")
        gate.complete(Unit)
        withTimeout(5_000) { store.state.first { it.entries.isNotEmpty() } }
        val s = vm.state.value as OwnedBuildState.Ready
        assertEquals("lifeorb", s.build.slot.item); assertTrue(s.changed); assertFalse(left)
        assertEquals(null, store.state.first().entries.single().builds.single().slot.item)
    }

    @Test fun missingBuildAndUnreadableStore() = runBlocking<Unit> {
        val scope = CoroutineScope(Dispatchers.Default)
        val vm = OwnedBuildViewModel(data, CollectionStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), "garchomp", "gone", scope, SavedStateHandle()).tracked()
        assertEquals(OwnedBuildState.Missing, withTimeout(5_000) { vm.state.first { it != OwnedBuildState.Loading } })
        val bad = OwnedBuildViewModel(data, CollectionStore(FlakyStore(failReads = true), io = Dispatchers.Unconfined), "garchomp", null, scope, SavedStateHandle()).tracked()
        assertEquals(OwnedBuildState.Unreadable, withTimeout(5_000) { bad.state.first { it != OwnedBuildState.Loading } })
    }
}
