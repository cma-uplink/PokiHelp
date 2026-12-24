package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.speed.SpeedViewModel
import app.pokihelp.feature.speed.buildSpeedState
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

/** Item 8: slider edits in Calc and Speed are worked out off the main thread, the input shows at once, and the last edit wins. */
@OptIn(ExperimentalCoroutinesApi::class)
class OffMainEditsTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    @Test fun calcSliderShowsAtOnceAndTheLastEditWins() = runTest(dispatcher) {
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        val before = vm.state.value!!.result
        for (sp in 0..32) vm.onSp(CalcSide.ATTACKER, Stat.ATK, sp)
        vm.onHp(CalcSide.DEFENDER, 60)
        // The thumbs follow each tick before the damage behind them is worked out.
        assertEquals(32, vm.state.value!!.inputs.attacker.sp.atk)
        assertEquals(60, vm.state.value!!.inputs.defender.hpPercent)
        assertEquals(before, vm.state.value!!.result)
        advanceUntilIdle()
        val s = vm.state.value!!
        assertEquals(buildState(s.inputs, data), s) // the result is the last input's, nothing older landed after it
        assertEquals(32, s.inputs.attacker.sp.atk)
        assertNotEquals(before, s.result)
    }

    @Test fun speedPinSliderShowsAtOnceAndTheLastEditWins() = runTest(dispatcher) {
        val vm = SpeedViewModel(data, work = StandardTestDispatcher(testScheduler))
        vm.onPin("garchomp")
        advanceUntilIdle()
        val before = vm.state.value.pinnedValue
        for (sp in 31 downTo 0) vm.onPinSp(sp) // a new pin starts at 32 SP
        assertEquals(0, vm.state.value.inputs.pin!!.sp)
        assertEquals(before, vm.state.value.pinnedValue)
        advanceUntilIdle()
        val s = vm.state.value
        assertEquals(buildSpeedState(data, s.inputs, Rosters.of(data).calc).pinnedValue, s.pinnedValue)
        assertNotEquals(before, s.pinnedValue)
    }
}
