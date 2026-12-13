package app.pokihelp.ui

import app.pokihelp.TestData
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private var served: String? = null
    private val forces = mutableListOf<Boolean>()

    private fun json(version: Long) = GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = version))

    private fun vm(fake: UpdateResult? = null): AppViewModel {
        val repo = DataRepository(
            bundled = { json(100) }, dir = tmp.newFolder("data"),
            fetcher = { served }, url = "https://example.test/champions.json",
            now = { 1_000_000_000L }, minLegal = 1,
        )
        // Record the force flag the view model passes to the launch check.
        return AppViewModel(repo, dispatcher) { force -> forces += force; fake ?: repo.checkForUpdate(force) }
    }

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun loadingBecomesReady() = runTest(dispatcher) {
        val vm = vm(UpdateResult.UP_TO_DATE)
        assertTrue(vm.state.value is DataState.Loading)
        advanceUntilIdle()
        assertEquals(100L, (vm.state.value as DataState.Ready).data.dataVersion)
    }

    @Test fun launchCheckIsNotForced() = runTest(dispatcher) {
        vm(UpdateResult.UP_TO_DATE); advanceUntilIdle()
        assertEquals(listOf(false), forces)
    }

    @Test fun updatedEmitsOneShotMessage() = runTest(dispatcher) {
        served = json(200)
        val vm = vm()
        assertEquals("Data updated", vm.messages.first())
        assertEquals(200L, (vm.state.value as DataState.Ready).data.dataVersion)
    }
}
