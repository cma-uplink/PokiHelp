package app.pokihelp.feature.home

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.encodeLastCalc
import app.pokihelp.feature.calc.formatRange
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(
        teams: Flow<TeamsState> = emptyFlow(),
        recent: Flow<List<String>> = emptyFlow(),
        favorites: Flow<Set<String>> = emptyFlow(),
        lastCalc: Flow<String?> = emptyFlow(),
        format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
    ): HomeViewModel {
        val updates = UpdateController(false, { error("unused") }, { _, _ -> error("unused") }, {}, TestScope(dispatcher), dispatcher)
        return HomeViewModel(RealData.data, updates, teams, recent, favorites, lastCalc, format, epochDay = 20000)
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

    @Test fun toolsArriveWithTheOtherGroups() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("calc")
        assertEquals(emptyList<Any>(), vm.state.value.foundTools) // not before the debounce
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        var tries = 0
        while (vm.state.value.results == null && tries++ < 100) Thread.sleep(20).also { dispatcher.scheduler.runCurrent() }
        assertEquals(app.pokihelp.ui.Routes.CALC, vm.state.value.foundTools.first().route)
        vm.onQuery("")
        assertEquals(emptyList<Any>(), vm.state.value.foundTools)
    }

    @Test fun halfTypedFilterKeepsTheLastResults() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuery("char")
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        var tries = 0
        while (vm.state.value.results == null && tries++ < 100) Thread.sleep(20).also { dispatcher.scheduler.runCurrent() }
        val before = vm.state.value.results
        assertNotNull(before)
        vm.onQuery("spe >")
        advanceTimeBy(1000); dispatcher.scheduler.runCurrent()
        repeat(10) { Thread.sleep(20); dispatcher.scheduler.runCurrent() }
        assertEquals(before, vm.state.value.results)
    }

    @Test fun filteredCountShowsHowManyWereCut() {
        val r = app.pokihelp.core.domain.search("type:fire", RealData.data)
        assertEquals("Pokémon · 20 of ${r.speciesTotal}", speciesCountLabel(r))
        assertEquals("Pokémon · 1", speciesCountLabel(app.pokihelp.core.domain.search("garchomp", RealData.data).let { it.copy(species = it.species.take(1), speciesTotal = 1) }))
        // Only an unknown filter: no Pokémon, but the chip is still there to explain.
        val unknown = app.pokihelp.core.domain.search("move:zzzzz", RealData.data)
        assertEquals(true, unknown.isEmpty)
        assertEquals(1, unknown.filters.size)
    }

    @Test fun secondQuizAnswerIsIgnored() = runTest(dispatcher) {
        val vm = vm()
        vm.onQuizAnswer(2.0)
        vm.onQuizAnswer(0.5)
        assertEquals(2.0, vm.state.value.quizAnswer!!, 0.0)
    }

    @Test fun teamsLoadedShowsEveryTeamWithNames() = runTest(dispatcher) {
        val teams = (1..5).map { Team("t$it", "Team $it", List(6) { i -> TeamSlot(if (i == 0) "garchomp" else null) }) }
        val vm = vm(flowOf(TeamsState(teams)))
        assertEquals(HomeTeams.Loading, vm.state.value.teams)
        dispatcher.scheduler.runCurrent()
        val loaded = vm.state.value.teams as HomeTeams.Loaded
        assertEquals((1..5).map { "Team $it" }, loaded.teams.map { it.name })
        assertEquals("Garchomp", loaded.teams[0].members[0].name)
    }

    @Test fun recentsKeepOrderAndDropUnknownIds() = runTest(dispatcher) {
        val vm = vm(recent = flowOf(listOf("incineroar", "missingno", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Incineroar", "Garchomp"), vm.state.value.recent.map { it.name })
    }

    @Test fun favouritesAreSortedByDexNumber() = runTest(dispatcher) {
        val vm = vm(favorites = flowOf(setOf("incineroar", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Garchomp", "Incineroar"), vm.state.value.favorites.map { it.name })
    }

    private fun HomeUiState.summary() = (lastCalc as HomeLastCalc.Some).summary

    @Test fun lastCalcIsLoadingUntilTheFirstRead() = runTest(dispatcher) {
        assertEquals(HomeLastCalc.Loading, vm(lastCalc = flowOf(null)).state.value.lastCalc)
    }

    @Test fun emptyPreferenceBecomesNone() = runTest(dispatcher) {
        val vm = vm(lastCalc = flowOf(null))
        dispatcher.scheduler.runCurrent()
        assertEquals(HomeLastCalc.None, vm.state.value.lastCalc)
    }

    @Test fun lastCalcShowsRangeAndVerdict() = runTest(dispatcher) {
        val vm = vm(lastCalc = flowOf(encodeLastCalc(defaultInputs(RealData.data))))
        dispatcher.scheduler.runCurrent()
        val c = vm.state.value.summary()
        assertEquals("Garchomp", c.attacker.name)
        assertEquals("Earthquake", c.move)
        assertEquals("Incineroar", c.defender.name)
        assertEquals(formatRange(94 * 100.0 / 202, 112 * 100.0 / 202), c.range) // the handoff example: 94-112 of 202 HP
        assertEquals("7.8% 2HKO", c.badge)
        assertEquals(VerdictKind.CHANCE, c.kind)
    }

    @Test fun lastCalcFollowsTheCurrentFormat() = runTest(dispatcher) {
        val saved = defaultInputs(RealData.data) // saved in Doubles
        val json = encodeLastCalc(saved)
        val doubles = vm(lastCalc = flowOf(json)).also { dispatcher.scheduler.runCurrent() }.state.value.summary()
        val singles = vm(lastCalc = flowOf(json), format = flowOf(BattleFormat.SINGLES))
            .also { dispatcher.scheduler.runCurrent() }.state.value.summary()
        val expected = lastCalcSummary(saved.copy(field = saved.field.copy(doubles = false)), RealData.data)
        assertEquals(expected.range, singles.range)
        assertEquals(expected.badge, singles.badge)
        assertNotEquals(doubles.range, singles.range)
    }

    @Test fun unreadableLastCalcShowsTheStartCard() = runTest(dispatcher) {
        val vm = vm(lastCalc = flowOf("{oops"))
        dispatcher.scheduler.runCurrent()
        assertEquals(HomeLastCalc.None, vm.state.value.lastCalc)
    }

    @Test fun teamsEmptyIsLoadedWithNothing() = runTest(dispatcher) {
        val vm = vm(flowOf(TeamsState(emptyList())))
        dispatcher.scheduler.runCurrent()
        assertEquals(HomeTeams.Loaded(emptyList()), vm.state.value.teams)
    }

    @Test fun teamsFlowThrowingIsErrorNotACrash() = runTest(dispatcher) {
        val vm = vm(kotlinx.coroutines.flow.flow { throw IllegalStateException("boom") })
        dispatcher.scheduler.runCurrent()
        assertEquals(HomeTeams.Error, vm.state.value.teams)
    }

    @Test fun teamsStoreErrorIsErrorNotSampleData() = runTest(dispatcher) {
        val vm = vm(flowOf(TeamsState(emptyList(), error = true)))
        dispatcher.scheduler.runCurrent()
        assertEquals(HomeTeams.Error, vm.state.value.teams)
    }
}
