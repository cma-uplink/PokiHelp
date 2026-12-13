package app.pokihelp.feature.home

import app.pokihelp.RealData
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.data.update.UpdateController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(): HomeViewModel {
        val updates = UpdateController(false, { error("unused") }, { _, _ -> error("unused") }, {}, TestScope(dispatcher), dispatcher)
        return HomeViewModel(RealData.data, SampleRepository { File("src/main/assets/sample/$it").readText() }, updates, epochDay = 20000)
    }

    @Test fun emptyQueryClearsResultsAtOnce() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("char")
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        // Search itself runs on Dispatchers.Default; wait for it.
        var tries = 0
        while (vm.state.value.results == null && tries++ < 100) Thread.sleep(20).also { dispatcher.scheduler.runCurrent() }
        assertNotNull(vm.state.value.results)
        vm.onQuery("")
        assertNull(vm.state.value.results)
        assertEquals("", vm.state.value.query)
    }

    @Test fun secondQuizAnswerIsIgnored() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuizAnswer(2.0)
        vm.onQuizAnswer(0.5)
        assertEquals(2.0, vm.state.value.quizAnswer!!, 0.0)
    }
}
