package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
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
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun failedWritesSayCouldntSaveAndDoNotNavigate() = runBlocking {
        val flaky = FlakyStore(failWrites = 2)
        val store = TeamsStore(flaky)
        val vm = TeamsViewModel(RealData.data, store)
        var opened = false
        vm.create { opened = true }
        assertEquals(SAVE_FAILED_MESSAGE, withTimeout(5_000) { vm.messages.first() })
        vm.import("Garchomp\n- Earthquake") { opened = true }
        assertEquals(SAVE_FAILED_MESSAGE, withTimeout(5_000) { vm.messages.first() })
        assertFalse(opened)
        assertTrue(store.teams.first().teams.isEmpty())
        // The clipboard still has the paste: trying again works.
        val id = CompletableDeferred<String>()
        vm.import("Garchomp\n- Earthquake") { id.complete(it) }
        assertEquals(withTimeout(5_000) { id.await() }, store.teams.first().teams.single().id)
    }

    @Test fun undoAfterAFailedRestoreCanBeRetried() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        val vm = TeamsViewModel(RealData.data, store)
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
}
