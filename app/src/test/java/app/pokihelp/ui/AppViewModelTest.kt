package app.pokihelp.ui

import app.pokihelp.TestData
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import app.pokihelp.releaseMain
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

    private lateinit var repo: DataRepository
    private var appChecks = 0

    private fun vm(fake: UpdateResult? = null): AppViewModel {
        repo = DataRepository(
            bundled = { json(100).byteInputStream() }, dir = tmp.newFolder("data"),
            fetcher = { served }, url = "https://example.test/champions.json",
            now = { 1_000_000_000L }, minLegal = 1, io = Dispatchers.Unconfined,
        )
        // Record the force flag the view model passes to the launch check.
        return AppViewModel(repo, dispatcher, { force -> forces += force; fake ?: repo.checkForUpdate(force) }, { appChecks++ })
    }

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { releaseMain() }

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
        assertEquals(200L, vm.state.first { it is DataState.Ready && it.data.dataVersion == 200L }.let { (it as DataState.Ready).data.dataVersion })
    }

    @Test fun nonUpdatedLaunchResultEmitsNoMessage() = runTest(dispatcher) {
        val vm = vm(UpdateResult.UP_TO_DATE)
        advanceUntilIdle()
        assertEquals(null, withTimeoutOrNull(100) { vm.messages.first() })
    }

    @Test fun updateFromOutsideTheViewModelReachesState() = runTest(dispatcher) {
        val vm = vm(UpdateResult.UP_TO_DATE)
        advanceUntilIdle()
        served = json(300)
        assertEquals(UpdateResult.UPDATED, repo.checkForUpdate(force = true))   // like the Settings button
        val ready = vm.state.first { it is DataState.Ready && it.data.dataVersion == 300L }
        assertEquals(300L, (ready as DataState.Ready).data.dataVersion)
    }

    @Test fun appUpdateCheckRunsOncePerLaunch() = runTest(dispatcher) {
        vm(UpdateResult.UP_TO_DATE)
        assertEquals(1, appChecks) // before the data is there
        advanceUntilIdle()
        assertEquals(1, appChecks)
    }
}
