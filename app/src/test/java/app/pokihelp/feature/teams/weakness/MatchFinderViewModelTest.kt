package app.pokihelp.feature.teams.weakness

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.RealData
import app.pokihelp.core.data.GameData
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchFinderViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = releaseMain()

    private fun finder(saved: SavedStateHandle = SavedStateHandle(), games: Flow<GameData> = emptyFlow()) =
        MatchFinderViewModel(data, flowOf(emptySet()), emptyList(), null, null, saved = saved, games = games, work = Dispatchers.Unconfined)
    private fun TestScope.open(vm: MatchFinderViewModel) = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

    @Test fun theTypePickerSetsAndClearsTheTypes() = runTest(UnconfinedTestDispatcher()) {
        val vm = finder(); open(vm)
        vm.onTypes(setOf("Water", "Fire"))
        assertEquals(listOf("Fire", "Water"), vm.state.value!!.choice.selected)
        assertTrue(vm.state.value!!.rows.isNotEmpty())
        vm.onToggle("Water")
        assertEquals(listOf("Fire"), vm.state.value!!.choice.selected)
        vm.onTypes(emptySet()) // "Clear", then Done
        assertEquals(emptyList<FinderRow>(), vm.state.value!!.rows)
    }

    @Test fun theChoicesSurviveProcessDeath() = runTest(UnconfinedTestDispatcher()) {
        val handle = SavedStateHandle()
        val vm = finder(handle); open(vm)
        vm.onTypes(setOf("Fire")); vm.onMode(FinderMode.WEAK); vm.onOwnedFirst(false); vm.onAbilities(false)
        val again = finder(SavedStateHandle(mapOf("finder-choice" to handle.get<String>("finder-choice")))); open(again)
        assertEquals(FinderChoice(FinderMode.WEAK, listOf("Fire"), abilities = false, ownedFirst = false), again.state.value!!.choice)
        val broken = finder(SavedStateHandle(mapOf("finder-choice" to "{bad"))); open(broken)
        assertEquals(initialChoice(emptyList(), null, null), broken.state.value!!.choice)
    }

    @Test fun newGameDataKeepsTheChoicesAndMakesTheListAgain() = runTest(UnconfinedTestDispatcher()) {
        val games = MutableStateFlow(data)
        val vm = finder(games = games); open(vm)
        vm.onAbilities(false); vm.onTypes(setOf("Fire"))
        assertTrue(vm.state.value!!.rows.any { it.species.id == "incineroar" })
        games.value = data.copy(species = data.species.filter { it.id != "incineroar" })
        assertTrue(vm.state.value!!.rows.none { it.species.id == "incineroar" })
        assertEquals(FinderChoice(FinderMode.RESIST, listOf("Fire"), abilities = false), vm.state.value!!.choice)
    }
}
