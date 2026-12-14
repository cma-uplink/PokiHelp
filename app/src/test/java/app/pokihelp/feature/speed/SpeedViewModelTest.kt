package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpeedViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun teamModeForcesSpeedAndFollowsTheStore() {
        val teams = MutableStateFlow(TeamsState(emptyList()))
        val vm = SpeedViewModel(data, teams)
        vm.onKind(StatKind.ATK)
        vm.onTeamMode(true)
        assertEquals(StatKind.SPE, vm.state.value.inputs.kind)
        assertTrue(vm.state.value.teams.isEmpty())
        teams.value = TeamsState(listOf(teamOf(weavileSlot), teamOf(weavileSlot).copy(id = "u", name = "Other")))
        vm.onPin("garchomp")
        vm.onTeam("u")
        assertEquals("u", vm.state.value.team!!.id)
        vm.onMyTailwind(true)
        assertEquals(listOf(388), vm.state.value.teamRows.map { it.speed })
    }
}
