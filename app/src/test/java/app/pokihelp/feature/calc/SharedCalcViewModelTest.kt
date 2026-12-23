package app.pokihelp.feature.calc

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

/**
 * Final review I1: a handoff from a sub-screen pushes a second Calc on top of it. That copy and the Calc tab must be one calc,
 * so the tab, Home's "continue calc" card and the prep tools never disagree.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedCalcViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private class Owner : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }

    private fun make() = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = Dispatchers.Unconfined)

    @Test fun theTabAndAPushedCopyShareOneCalc() = runTest(dispatcher) {
        val app = Owner()
        val tab = calcViewModelIn(app, data, ::make)
        runCurrent()
        val pushed = calcViewModelIn(app, data) { error("the pushed Calc must reuse the tab's calc") }
        assertSame(tab, pushed)
        // Team page -> Open in calc fills the pushed copy; after Back the Calc tab shows the same set.
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        pushed.onAttackerSide(calcAttackerFromSlot(data, slot)!!)
        runCurrent()
        assertEquals("garchomp", tab.state.value!!.attacker.species.id)
        app.viewModelStore.clear()
    }

    @Test fun aNewDataVersionStartsItsOwnCalc() = runTest(dispatcher) {
        val app = Owner()
        val old = calcViewModelIn(app, data, ::make)
        val newer = calcViewModelIn(app, data.copy(dataVersion = data.dataVersion + 1), ::make)
        assertNotSame(old, newer)
        app.viewModelStore.clear()
    }

    /** Two Calc screens can be started at once for a moment (one entering, one leaving): the first to stop must not close the other's. */
    @Test fun theSetLoadKeepsGoingWhileAnyCalcScreenIsOpen() = runTest(dispatcher) {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var started = 0
        var stopped = 0
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = Dispatchers.Unconfined, loadSets = {
            started++
            try { gate.await() } catch (e: kotlinx.coroutines.CancellationException) { stopped++; throw e }
        })
        runCurrent()
        assertEquals(1, started)
        vm.onScreen(true) // the Calc tab
        vm.onScreen(true) // the pushed copy, entering
        vm.onScreen(false) // the tab leaving
        runCurrent()
        assertEquals(0, stopped)
        vm.onScreen(false) // the copy leaving too
        runCurrent()
        assertEquals(1, stopped)
    }
}
