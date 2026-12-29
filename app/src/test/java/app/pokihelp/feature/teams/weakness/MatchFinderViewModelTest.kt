package app.pokihelp.feature.teams.weakness

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.RealData
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.releaseMain
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchFinderViewModelTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = releaseMain()

    private fun finder(saved: SavedStateHandle = SavedStateHandle(), games: kotlinx.coroutines.flow.Flow<GameData> = emptyFlow()) = MatchFinderViewModel(
        data, flowOf(emptySet()), emptyList(), null, null, sets = flowOf(usage to true), saved = saved, games = games, work = Dispatchers.Unconfined,
    )
    private fun TestScope.open(vm: MatchFinderViewModel) = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

    @Test fun closingTheTypePickerKeepsThePick() = runTest(UnconfinedTestDispatcher()) {
        val vm = finder(); open(vm)
        vm.onPick("sneasler")
        val before = vm.state.value!!.choice
        assertEquals("sneasler", before.pick!!.speciesId)
        assertEquals("the blank is empty beside a pick", emptyList<String>(), before.sentenceTypes)
        vm.onTypes(emptySet()) // closed, or an empty Done
        assertEquals(before, vm.state.value!!.choice)
        vm.onTypes(setOf("Fire"))
        assertNull(vm.state.value!!.choice.pick)
        assertEquals(listOf("Fire"), vm.state.value!!.choice.selected)
        vm.onTypes(setOf("Fire"))
        assertEquals(listOf("Fire"), vm.state.value!!.choice.selected)
        vm.onTypes(emptySet()) // "Clear", then Done
        assertEquals(emptyList<String>(), vm.state.value!!.choice.selected)
    }

    @Test fun theChoicesSurviveProcessDeath() = runTest(UnconfinedTestDispatcher()) {
        val handle = SavedStateHandle()
        val vm = finder(handle); open(vm)
        vm.onPick("sneasler"); vm.onOwnedFirst(false); vm.onAbilities(false)
        val again = finder(SavedStateHandle(mapOf("finder-choice" to handle.get<String>("finder-choice")))); open(again)
        assertEquals(vm.state.value!!.choice, again.state.value!!.choice)
        assertEquals("sneasler", again.state.value!!.choice.pick!!.speciesId)
        val broken = finder(SavedStateHandle(mapOf("finder-choice" to "{bad"))); open(broken)
        assertEquals(initialChoice(emptyList(), null, null), broken.state.value!!.choice)
    }

    @Test fun newGameDataKeepsTheChoicesAndDropsAPokemonItLost() = runTest(UnconfinedTestDispatcher()) {
        val games = MutableStateFlow(data)
        val vm = finder(games = games); open(vm)
        vm.onAbilities(false); vm.onPick("sneasler")
        games.value = data.copy(species = data.species.filter { it.id != "incineroar" })
        assertEquals("sneasler", vm.state.value!!.choice.pick!!.speciesId)
        assertTrue(vm.state.value!!.rows.none { it.species.id == "incineroar" })
        games.value = data.copy(species = data.species.filter { it.id != "sneasler" })
        assertNull(vm.state.value!!.choice.pick)
        assertEquals(false, vm.state.value!!.choice.abilities)
    }

    @Test fun theKnockOutsArriveForThePick() = runTest(UnconfinedTestDispatcher()) {
        val vm = finder(); open(vm)
        vm.onPick("sneasler")
        val row = vm.state.value!!.rows.firstOrNull { it.knocksOut != null }
        assertNotNull(row)
        vm.onTypes(setOf("Fire"))
        assertTrue(vm.state.value!!.rows.none { it.knocksOut != null })
    }
}
