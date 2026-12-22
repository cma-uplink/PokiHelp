package app.pokihelp.feature.search

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.releaseMain
import app.pokihelp.ui.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(
        teams: Flow<TeamsState> = flowOf(TeamsState(emptyList())), recent: Flow<List<String>> = flowOf(emptyList()),
        pending: Flow<Map<String, Team>> = flowOf(emptyMap()),
    ) = SearchViewModel(RealData.data, SearchSources(teams, pending, recent), work = dispatcher)

    /** Past the debounce; search itself runs on Dispatchers.Default in some paths, so wait for it. */
    private fun TestScope.settle(vm: SearchViewModel) {
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        var tries = 0
        while (vm.state.value.results == null && tries++ < 100) Thread.sleep(20).also { dispatcher.scheduler.runCurrent() }
    }

    @Test fun emptyQueryClearsResultsAtOnce() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("char")
        settle(vm)
        assertNotNull(vm.state.value.results)
        vm.onQuery("")
        assertNull(vm.state.value.results)
        assertEquals("", vm.state.value.query)
    }

    @Test fun toolsArriveWithTheOtherGroups() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("calc")
        assertEquals(emptyList<Any>(), vm.state.value.foundTools) // not before the debounce
        settle(vm)
        assertEquals(Routes.CALC, vm.state.value.foundTools.first().route)
        vm.onQuery("")
        assertEquals(emptyList<Any>(), vm.state.value.foundTools)
    }

    @Test fun halfTypedFilterKeepsTheLastResults() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("char")
        settle(vm)
        val before = vm.state.value.results
        assertNotNull(before)
        vm.onQuery("spe >")
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        repeat(10) { Thread.sleep(20); dispatcher.scheduler.runCurrent() }
        assertEquals(before, vm.state.value.results)
    }

    @Test fun recentsKeepOrderAndDropUnknownIds() = runTest(dispatcher) {
        val vm = vm(recent = flowOf(listOf("incineroar", "missingno", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Incineroar", "Garchomp"), vm.state.value.recent.map { it.name })
    }

    @Test fun teamsAreFoundFromTheStoreWithoutHome() = runTest(dispatcher) {
        val vm = vm(teams = flowOf(TeamsState(listOf(Team("a", "Rain Balance"), Team("b", "Sun")))))
        vm.onQuery("rain"); settle(vm)
        assertEquals(listOf("Rain Balance"), vm.state.value.foundTeams.map { it.name })
    }

    @Test fun anUnsavedRenameIsFoundByItsNewName() = runTest(dispatcher) {
        val vm = vm(teams = flowOf(TeamsState(listOf(Team("a", "Old")))), pending = flowOf(mapOf("a" to Team("a", "Rain Balance"))))
        vm.onQuery("rain"); settle(vm)
        assertEquals(listOf("a"), vm.state.value.foundTeams.map { it.id })
    }

    @Test fun aBrokenTeamsStoreStillSearchesTheRest() = runTest(dispatcher) {
        for (teams in listOf(flowOf(TeamsState(emptyList(), error = true)), flow<TeamsState> { throw IllegalStateException("boom") })) {
            val vm = vm(teams = teams); vm.onQuery("calc"); settle(vm)
            assertEquals(Routes.CALC, vm.state.value.foundTools.first().route)
            assertEquals(emptyList<TeamListItem>(), vm.state.value.foundTeams)
        }
    }

    @Test fun aTeamsStoreThatFailsOnceIsReadAgain() = runTest(dispatcher) {
        var reads = 0
        val teams = flow { if (reads++ == 0) throw IllegalStateException("boom"); emit(TeamsState(listOf(Team("a", "Rain Balance")))) }
        val vm = vm(teams = teams)
        advanceTimeBy(TEAMS_RETRY_MS + 100); dispatcher.scheduler.runCurrent()
        vm.onQuery("rain"); settle(vm)
        assertEquals(listOf("a"), vm.state.value.foundTeams.map { it.id })
    }

    @Test fun aTeamsStoreThatAlwaysFailsStopsAfterFourRetries() = runTest(dispatcher) {
        var reads = 0
        val vm = vm(teams = flow<TeamsState> { reads++; throw IllegalStateException("boom") })
        // Retries wait 2, 4, 6 and 8 s (20 s in all); a minute of virtual time is well past the last one.
        advanceTimeBy(60_000); dispatcher.scheduler.runCurrent()
        assertEquals(5, reads) // the first read and 4 retries
        advanceTimeBy(600_000); dispatcher.scheduler.runCurrent()
        assertEquals(5, reads) // and never again: no endless loop
        vm.onQuery("calc"); settle(vm)
        assertEquals(Routes.CALC, vm.state.value.foundTools.first().route)
        assertEquals(emptyList<TeamListItem>(), vm.state.value.foundTeams)
    }
}
