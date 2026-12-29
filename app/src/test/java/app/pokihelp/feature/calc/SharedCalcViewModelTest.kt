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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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
        val tab = calcViewModelIn(app, CalcFeed(data), ::make)
        runCurrent()
        val pushed = calcViewModelIn(app, CalcFeed(data)) { error("the pushed Calc must reuse the tab's calc") }
        assertSame(tab, pushed)
        // Team page -> Open in calc fills the pushed copy; after Back the Calc tab shows the same set.
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        pushed.onAttackerSide(calcAttackerFromSlot(data, slot)!!)
        runCurrent()
        assertEquals("garchomp", tab.state.value!!.attacker.species.id)
        app.viewModelStore.clear()
    }

    /** New game data keeps the calc as it stands, worked out with that data; what the data no longer has starts from the defaults. */
    @Test fun newDataReachesTheSameCalc() = runTest(dispatcher) {
        val app = Owner()
        val loads = mutableListOf<String>()
        val old = calcViewModelIn(app, CalcFeed(data), ::make)
        runCurrent()
        old.onMove("dragonclaw")
        runCurrent()
        val inputs = old.state.value!!.inputs
        val stronger = data.copy(dataVersion = data.dataVersion + 1, moves = data.moves.map { if (it.id == "dragonclaw") it.copy(power = 100) else it })
        val before = old.state.value!!.result.max
        val newer = calcViewModelIn(app, CalcFeed(stronger, loadSets = { loads += "new" }), ::make)
        runCurrent()
        assertSame(old, newer)
        assertEquals(inputs, newer.state.value!!.inputs)
        assertTrue(newer.state.value!!.result.max > before)
        assertEquals(listOf("new"), loads)
        val without = data.copy(dataVersion = data.dataVersion + 2, moves = data.moves.filter { it.id != "dragonclaw" })
        calcViewModelIn(app, CalcFeed(without), ::make)
        runCurrent()
        assertEquals("earthquake", newer.state.value!!.inputs.attacker.moveId)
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
