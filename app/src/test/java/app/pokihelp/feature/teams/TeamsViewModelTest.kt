package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamsViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    @Test fun failedWritesSayCouldntSaveAndDoNotNavigate() = runBlocking {
        val flaky = FlakyStore(failWrites = 2)
        val store = TeamsStore(flaky)
        val vm = TeamsViewModel(RealData.data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)), work = Dispatchers.Unconfined)
        var opened = false
        vm.create { opened = true }
        assertEquals(SAVE_FAILED_MESSAGE, withTimeout(5_000) { vm.messages.first() })
        vm.create { opened = true }
        assertEquals(SAVE_FAILED_MESSAGE, withTimeout(5_000) { vm.messages.first() })
        assertFalse(opened)
        assertTrue(store.teams.first().teams.isEmpty())
        // Trying again works.
        val id = CompletableDeferred<String>()
        vm.create { id.complete(it) }
        assertEquals(withTimeout(5_000) { id.await() }, store.teams.first().teams.single().id)
    }

    @Test fun theSavedGradeShowsBeforeTheBrainIsThere() = runBlocking {
        val store = TeamsStore(FlakyStore())
        val slots = List(6) { app.pokihelp.core.data.TeamSlot(if (it == 0) "garchomp" else null) }
        store.update { listOf(app.pokihelp.core.data.Team("a", "A", slots)) }
        val scope = CoroutineScope(Dispatchers.IO)
        val saved = app.pokihelp.core.data.SavedResults(java.io.File.createTempFile("scores", ".json").apply { deleteOnExit() }, app.pokihelp.core.domain.brain.TeamScore.serializer(), scope)
        saved.put("a", slots, true, app.pokihelp.core.domain.brain.TeamScore(99.0, emptyList(), null, 1))
        val brains = kotlinx.coroutines.flow.MutableSharedFlow<app.pokihelp.core.domain.brain.TeamBrain>(replay = 1)
        val vm = TeamsViewModel(RealData.data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)), work = Dispatchers.Unconfined, brains = brains, saved = saved)
        val old = withTimeout(5_000) { vm.glances.first { it.isNotEmpty() } }.getValue("a").grade
        assertTrue("99" in old.headline)
        brains.emit(app.pokihelp.core.domain.brain.StubTeamBrain(app.pokihelp.core.domain.brain.BrainContext(RealData.data, true, emptyList(), emptyList())))
        withTimeout(5_000) { vm.glances.first { it["a"]?.grade != old } }
        assertFalse(saved.get("a", slots, true)!!.total == 99.0)
    }

    @Test fun undoAfterAFailedRestoreCanBeRetried() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        val vm = TeamsViewModel(RealData.data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)), work = Dispatchers.Unconfined)
        val created = CompletableDeferred<String>()
        vm.create { created.complete(it) }
        val removed = CompletableDeferred<RemovedTeam>()
        vm.delete(withTimeout(5_000) { created.await() }) { removed.complete(it) }
        val r = withTimeout(5_000) { removed.await() }
        flaky.failWrites.set(1)
        val failed = CompletableDeferred<Unit>()
        vm.restore(r) { failed.complete(Unit) }
        withTimeout(5_000) { failed.await() }
        assertTrue(store.teams.first().teams.isEmpty())
        vm.restore(r) {}
        assertEquals(listOf(r.team), withTimeout(5_000) { store.teams.first { it.teams.isNotEmpty() } }.teams)
    }

    /** Saves fail, so the editor's copy (old name, new species) stays pending in the saver. */
    private suspend fun pendingSetup(): Triple<FlakyStore, TeamsStore, TeamSaver> {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        store.update { listOf(Team("a", "Old")) }
        // A slow retry, so the list action below lands before the saver writes its older copy.
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 500L }
        flaky.failWrites.set(Int.MAX_VALUE)
        val stored = store.teams.first().teams.single()
        saver.save(stored.copy(slots = stored.slots.mapIndexed { i, s -> if (i == 0) s.copy(speciesId = "garchomp") else s }))
        withTimeout(5_000) { saver.failing.first { "a" in it } }
        return Triple(flaky, store, saver)
    }

    @Test fun listRenameIsNotUndoneByAnOlderPendingEditorCopy() = runBlocking {
        val (flaky, store, saver) = pendingSetup()
        flaky.failWrites.set(0) // disk recovers; the rename lands before the saver's next retry
        TeamsViewModel(RealData.data, store, saver, work = Dispatchers.Unconfined).rename("a", "New")
        withTimeout(5_000) { saver.pending.first { it.isEmpty() } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().slots[0].speciesId != null } }.teams.single()
        assertEquals("New", saved.name) // the rename stays
        assertEquals("garchomp", saved.slots[0].speciesId) // and so does the editor's edit
    }

    @Test fun undoAfterDeleteBringsBackTheUnsavedEdits() = runBlocking {
        val (flaky, store, saver) = pendingSetup()
        flaky.failWrites.set(0)
        val vm = TeamsViewModel(RealData.data, store, saver, work = Dispatchers.Unconfined)
        val removed = CompletableDeferred<RemovedTeam>()
        vm.delete("a") { removed.complete(it) }
        assertEquals("garchomp", withTimeout(5_000) { removed.await() }.team.slots[0].speciesId)
    }
}
