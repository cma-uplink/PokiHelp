package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpeedViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = releaseMain()

    @Test fun teamModeForcesSpeedAndFollowsTheStore() {
        val teams = MutableStateFlow(TeamsState(emptyList()))
        val vm = SpeedViewModel(data, teams, work = kotlinx.coroutines.Dispatchers.Unconfined)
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

    /** Review M7: the Speed tool asks once per format, and only while its screen is open. */
    @Test fun theSetLoadIsAskedOncePerFormatWhileOpen() {
        val format = MutableStateFlow(app.pokihelp.core.data.BattleFormat.DOUBLES)
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val asked = mutableListOf<Boolean>()
        var stopped = 0
        val vm = SpeedViewModel(data, format = format, loadSets = { d ->
            asked += d
            try { gate.await() } catch (e: kotlinx.coroutines.CancellationException) { stopped++; throw e }
        }, work = kotlinx.coroutines.Dispatchers.Unconfined)
        assertEquals(listOf(true), asked)
        vm.onScreen(false)
        assertEquals(1, stopped)
        format.value = app.pokihelp.core.data.BattleFormat.SINGLES // switched elsewhere while away: waits for the screen
        assertEquals(listOf(true), asked)
        vm.onScreen(true)
        assertEquals(listOf(false, true, true), asked.sorted())
        gate.complete(Unit)
        format.value = app.pokihelp.core.data.BattleFormat.DOUBLES
        vm.onScreen(false); vm.onScreen(true)
        assertEquals(3, asked.size)
    }

    /** Review: My team hid the stat tabs, so the user was stuck on Speed. The tabs stay; another stat leaves My team (Speed only). */
    @Test fun anotherStatLeavesMyTeam() {
        val vm = SpeedViewModel(data, MutableStateFlow(TeamsState(listOf(teamOf(weavileSlot)))), work = kotlinx.coroutines.Dispatchers.Unconfined)
        vm.onPin("garchomp")
        vm.onTeamMode(true)
        vm.onPinMods(SpeedMods(scarf = true))
        vm.onKind(StatKind.SPE)
        assertTrue(vm.state.value.inputs.teamMode) // Speed is My team's own stat
        vm.onKind(StatKind.ATK)
        val i = vm.state.value.inputs
        assertEquals(StatKind.ATK, i.kind)
        assertFalse(i.teamMode)
        assertEquals(SpeedMods(), i.pin!!.mods) // as when My team is switched off: the pin is yours again
    }

    /** Review: in My team the pin is the opponent, so its row must not say "You". */
    @Test fun thePinIsLabelledByItsRole() {
        assertEquals(emptyList<String>(), tierBarActions(teamMode = true, pinned = true)) // no "yours" bar
        val screen = java.io.File("src/main/java/app/pokihelp/feature/speed/SpeedScreen.kt").readText()
        assertEquals(true, "\"Against\"" in screen.substringAfter("fun LazyListScope.teamRows(").substringBefore("fun PinPane("))
    }
}
