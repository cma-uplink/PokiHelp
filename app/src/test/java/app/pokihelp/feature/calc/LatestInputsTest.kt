package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.feature.speed.SpeedViewModel
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

/** 0.20 review fixes: a build still working never undoes newer input, and actions read the inputs, not a result still being worked out. */
@OptIn(ExperimentalCoroutinesApi::class)
class LatestInputsTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    @Test fun speedKeysTypedWhileTheListBuildsAreKept() = runTest(dispatcher) {
        val worker = ManualWorker()
        val vm = SpeedViewModel(data, work = worker)
        vm.onQuery("g")
        advanceTimeBy(200) // the pause after "g": the list starts building
        runCurrent()
        vm.onQuery("ga") // typed while that build is still working
        worker.drain()
        runCurrent() // the "g" build lands
        assertEquals("ga", vm.state.value.inputs.query)
        advanceTimeBy(200); runCurrent(); worker.drain(); runCurrent()
        assertEquals("ga", vm.state.value.inputs.query)
    }

    @Test fun calcUsageArrivingDuringTheFirstBuildIsUsed() = runTest(dispatcher) {
        val worker = ManualWorker()
        val best = MutableStateFlow<BestUsagePair?>(null)
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), usage = best, work = worker)
        runCurrent() // the first build is working, with no usage yet
        assertNull(vm.state.value)
        best.value = usage.asBestPair()
        runCurrent()
        repeat(3) { worker.drain(); runCurrent() }
        assertNotNull(vm.state.value!!.usage)
        assertNotNull(vm.state.value!!.meta)
    }

    @Test fun calcMoveAndHitsFollowTheNewAttackerBeforeItsResultLands() = runTest(dispatcher) {
        val worker = ManualWorker()
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = worker)
        runCurrent(); worker.drain(); runCurrent()
        val first = vm.state.value!!.inputs.attacker.speciesId
        // A Pokémon with a 2–5 hit move the first attacker doesn't learn.
        val (species, move) = Rosters.of(data).attackers.asSequence().flatMap { s -> moveOptions(data, s).asSequence().map { s to it } }
            .first { (s, m) -> m.supported && MULTI_HIT[m.move.id]?.let { it.min < it.max } == true && m.move.id !in data.speciesById.getValue(first).learnset && s.id != first }
        vm.onSpecies(CalcSide.ATTACKER, species.id)
        vm.onMove(move.move.id) // before the new attacker's move list has been worked out
        assertEquals(move.move.id, vm.state.value!!.inputs.attacker.moveId)
        val range = MULTI_HIT.getValue(move.move.id)
        vm.onHitsSet(range.max)
        assertEquals(range.max, vm.state.value!!.inputs.attacker.hits)
        vm.onHits(-1)
        assertEquals(range.max - 1, vm.state.value!!.inputs.attacker.hits)
        worker.drain(); runCurrent()
        assertEquals(range.max - 1, vm.state.value!!.inputs.attacker.hits)
    }

    @Test fun calcMetaSetIsTheNewPicksNotTheOldOnes() = runTest(dispatcher) {
        val worker = ManualWorker()
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), usage = flowOf(usage.asBestPair()), work = worker)
        runCurrent(); repeat(3) { worker.drain(); runCurrent() }
        val old = vm.state.value!!.inputs.defender.speciesId
        vm.onPasteSet(CalcSide.DEFENDER, "Rillaboom @ Choice Band\nAbility: Grassy Surge\nEVs: 32 Atk / 32 Spe\nAdamant Nature\n- Wood Hammer\n")
        assertEquals("rillaboom", vm.state.value!!.inputs.defender.speciesId)
        vm.onMetaSet(CalcSide.DEFENDER) // the result card still shows the old defender's meta set
        assertEquals("rillaboom", vm.state.value!!.inputs.defender.speciesId)
        repeat(3) { worker.drain(); runCurrent() }
        assertEquals("rillaboom", vm.state.value!!.inputs.defender.speciesId)
        assert(old != "rillaboom")
    }
}
