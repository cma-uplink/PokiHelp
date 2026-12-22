package app.pokihelp.feature.home

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.encodeLastCalc
import app.pokihelp.feature.meta.MetaMessage
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonsState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.TopThreats
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(
        teams: Flow<TeamsState> = flowOf(TeamsState(emptyList())), editedAt: Flow<Map<String, Long>> = flowOf(emptyMap()), recent: Flow<List<String>> = flowOf(emptyList()),
        lastCalc: Flow<String?> = flowOf(null), usage: Flow<UsageFile?> = flowOf(null), tournaments: Flow<TournamentFile?> = flowOf(null),
        brains: Flow<TeamBrain> = flowOf(BrainFactory.create(BrainContext(RealData.data, true, emptyList(), emptyList()))),
        pending: Flow<Map<String, Team>> = flowOf(emptyMap()), store: MutableStateFlow<TeamsState>? = null,
        format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES), matches: List<MatchRecord> = emptyList(), seasons: List<Season> = emptyList(),
        threats: (Boolean) -> List<String> = { listOf("garchomp") }, liveThreats: suspend (Boolean) -> TopThreats? = { null }, liveMovers: suspend (Boolean) -> app.pokihelp.core.data.meta.LiveMovers? = { null }, shown: (Boolean) -> Flow<app.pokihelp.core.data.meta.ShownUsage?> = { flowOf(null) }, today: () -> LocalDate = { LocalDate.parse("2026-12-15") }, zone: () -> ZoneId = { ZoneOffset.UTC },
    ): HomeViewModel {
        val updates = UpdateController(false, { error("unused") }, TestScope(dispatcher))
        val from = HomeSources(
            store ?: teams, pending, editedAt, recent, lastCalc, format = format, brains = brains, threatIds = threats, liveThreats = liveThreats, liveMovers = liveMovers, usage = usage, tournaments = tournaments, shown = shown,
            matches = flowOf(MatchLogState(matches)), seasons = flowOf(SeasonsState(seasons)),
            save = { change -> store?.let { it.value = TeamsState(change(it.value.teams)) }; store != null },
        )
        return HomeViewModel(RealData.data, updates, from, work = dispatcher, today = today, zone = zone)
    }

    private fun team(id: String, vararg ids: String) = Team(id, "Team $id", List(6) { i -> TeamSlot(ids.getOrNull(i)) })
    private fun TestScope.page(vm: HomeViewModel): HomePage? {
        backgroundScope.launch { vm.page.collect { } }
        advanceTimeBy(10_000); runCurrent() // past the wait for a usage file that never comes
        return vm.page.value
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

    @Test fun nothingShowsUntilTheTeamsAreRead() = runTest(dispatcher) {
        assertNull(page(vm(teams = MutableSharedFlow())))
    }

    @Test fun noTeamsIsLoadedWithNothing() = runTest(dispatcher) {
        assertEquals(HomePage(HomeTeams.Loaded(emptyList())), page(vm())) // no meta data, no matches: no such cards either
    }

    @Test fun oneTeamGetsItsGlance() = runTest(dispatcher) {
        val p = page(vm(flowOf(TeamsState(listOf(team("a", "garchomp"))))))!!
        val t = (p.teams as HomeTeams.Loaded).teams.single()
        assertEquals("Garchomp", t.item.members[0].name)
        assertEquals("5 slots empty", p.glances.getValue(t).attention.last().text)
    }

    @Test fun sixTeamsComeEditedLastFirstAndOnlyTheFirstFiveAreWorkedOut() = runTest(dispatcher) {
        val p = page(vm(flowOf(TeamsState((1..6).map { team("$it", "garchomp") })), editedAt = flowOf(mapOf("6" to 2L, "3" to 1L))))!!
        assertEquals(listOf("6", "3", "1", "2", "4", "5"), (p.teams as HomeTeams.Loaded).teams.map { it.id })
        assertEquals(setOf("6", "3", "1", "2", "4"), p.glances.keys.map { it.id }.toSet())
    }

    @Test fun anUnsavedEditShowsAtOnce() = runTest(dispatcher) {
        val p = page(vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), pending = flowOf(mapOf("a" to team("a", "garchomp", "incineroar")))))!!
        val t = (p.teams as HomeTeams.Loaded).teams.single()
        assertEquals("incineroar", t.slots[1].speciesId)
        assertEquals(setOf(t), p.glances.keys)
    }

    @Test fun aBrokenTeamsStoreIsAnErrorNeverSampleData() = runTest(dispatcher) {
        assertEquals(HomeTeams.Error, page(vm(flowOf(TeamsState(emptyList(), error = true))))!!.teams)
        assertEquals(HomeTeams.Error, page(vm(flow { throw IllegalStateException("boom") }))!!.teams)
    }

    @Test fun aBrokenBrainLeavesTheTeamsUp() = runTest(dispatcher) {
        val p = page(vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), brains = flow { throw IllegalStateException("boom") }))!!
        assertEquals(1, (p.teams as HomeTeams.Loaded).teams.size)
        assertEquals(emptyMap<HomeTeam, TeamGlance>(), p.glances)
    }

    @Test fun theLastCalcBeatsTheLastPokemonAndABrokenOneIsSkipped() = runTest(dispatcher) {
        val recent = flowOf(listOf("missingno", "incineroar"))
        assertEquals(PickUpKind.CALC, page(vm(recent = recent, lastCalc = flowOf(encodeLastCalc(defaultInputs(RealData.data)))))!!.pickUp!!.kind)
        assertEquals("incineroar", page(vm(recent = recent, lastCalc = flowOf("{oops")))!!.pickUp!!.species!!.id)
    }

    @Test fun switchingTheFormatWorksEveryGlanceOutAgain() = runTest(dispatcher) {
        val format = MutableStateFlow(BattleFormat.DOUBLES)
        val vm = vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), format = format, threats = { doubles -> listOf(if (doubles) "kingambit" else "incineroar") })
        fun first() = vm.page.value!!.glances.values.single().attention.first().text
        page(vm)
        assertEquals("No answer to Kingambit", first()) // no moves, so nobody is answered
        format.value = BattleFormat.SINGLES
        advanceTimeBy(1_000); runCurrent()
        assertEquals("No answer to Incineroar", first())
        format.value = BattleFormat.DOUBLES
        runCurrent(); format.value = BattleFormat.SINGLES // changed back before it settles
        advanceTimeBy(1_000); runCurrent()
        assertEquals("No answer to Incineroar", first())
    }

    @Test fun cachedLiveThreatsReplaceTheSmogonOnesOnHome() = runTest(dispatcher) {
        val vm = vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), threats = { listOf("incineroar") }, liveThreats = { TopThreats(listOf("kingambit"), null, BATTLE_DATA_NAME, "2026-12-22") })
        page(vm)
        assertEquals("No answer to Kingambit", vm.page.value!!.glances.values.single().attention.first().text)
        // The glance names where its threats come from: live, their credit in full with the link to their site.
        val glance = vm.page.value!!.glances.values.single()
        assertEquals("Top 1 · $BATTLE_DATA_CREDIT · updated 22 Dec 2026", glance.source)
        assertEquals(BATTLE_DATA_SITE, glance.sourceUrl)
    }

    @Test fun theSmogonGlanceNamesItsSourceToo() = runTest(dispatcher) {
        val vm = vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), threats = { listOf("incineroar") }, usage = flowOf(MetaFixtures.usageFile()))
        page(vm)
        assertEquals("Top 1 · Smogon, Nov 2026", vm.page.value!!.glances.values.single().source)
        assertNull(vm.page.value!!.glances.values.single().sourceUrl)
    }

    /** Set merges re-emit the shown usage many times a day; the snapshot file is read again only for a new format or live day. */
    @Test fun liveMoversAreReadOncePerLiveDay() = runTest(dispatcher) {
        var reads = 0
        val shown = MutableStateFlow<app.pokihelp.core.data.meta.ShownUsage?>(app.pokihelp.core.data.meta.ShownUsage(null, live = true, updated = "2026-12-22"))
        val vm = vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), liveMovers = { reads++; null }, shown = { shown })
        page(vm)
        assertEquals(1, reads)
        repeat(5) { i ->
            shown.value = app.pokihelp.core.data.meta.ShownUsage(MetaFixtures.format(MetaFixtures.mon("garchomp", 1, 0.0, null), MetaFixtures.mon("mon$i", 2, 0.0, null)), live = true, updated = "2026-12-22")
            advanceTimeBy(1_000); runCurrent()
        }
        assertEquals(1, reads)
        shown.value = app.pokihelp.core.data.meta.ShownUsage(null, live = true, updated = "2026-12-23") // a new live day
        advanceTimeBy(1_000); runCurrent()
        assertEquals(2, reads)
    }

    @Test fun liveThreatsAreReadOnceAfterTheDebounce() = runTest(dispatcher) {
        var reads = 0
        val shown = MutableStateFlow<app.pokihelp.core.data.meta.ShownUsage?>(null)
        val vm = vm(flowOf(TeamsState(listOf(team("a", "garchomp")))), threats = { listOf("incineroar") }, liveThreats = { reads++; null }, shown = { shown })
        page(vm)
        val settled = reads
        repeat(5) { shown.value = app.pokihelp.core.data.meta.ShownUsage(null, live = true, updated = "2026-12-2$it") } // a burst of set merges
        advanceTimeBy(1_000); runCurrent()
        assertEquals(settled + 1, reads) // one read for the burst, after the debounce
    }

    @Test fun aDeletedTeamLeavesWithItsGlance() = runTest(dispatcher) {
        val store = MutableStateFlow(TeamsState(listOf(team("a", "garchomp"), team("b", "incineroar"))))
        val vm = vm(store = store)
        assertEquals(2, page(vm)!!.glances.size)
        store.value = TeamsState(store.value.teams.drop(1))
        advanceTimeBy(1_000); runCurrent()
        assertEquals(listOf("b"), (vm.page.value!!.teams as HomeTeams.Loaded).teams.map { it.id })
        assertEquals(listOf("b"), vm.page.value!!.glances.keys.map { it.id })
    }

    @Test fun theSeasonIsReadAgainOnReturn() = runTest(dispatcher) {
        var day = LocalDate.parse("2026-12-31")
        var zone: ZoneId = ZoneOffset.UTC
        val late = MatchRecord("m", Instant.parse("2026-11-30T23:30:00Z").toEpochMilli(), BattleFormat.DOUBLES, MatchResult.WIN)
        val vm = vm(matches = listOf(late), seasons = listOf(Season("s", "Dec", "2026-12-01", "2026-12-31")), today = { day }, zone = { zone })
        assertNull(page(vm)!!.season)
        zone = ZoneId.of("Asia/Tokyo"); vm.onResume(); runCurrent()
        assertEquals("Dec", vm.page.value!!.season!!.name)
        day = day.plusDays(1); vm.onResume(); runCurrent() // past midnight the season is over
        assertNull(vm.page.value!!.season)
    }

    @Test fun copyingTheWinnerAddsItAndOffersToOpenIt() = runTest(dispatcher) {
        val store = MutableStateFlow(TeamsState(listOf(team("a"))))
        val vm = vm(store = store, usage = flowOf(MetaFixtures.usageFile()), tournaments = flowOf(MetaFixtures.tournamentFile()))
        val said = mutableListOf<MetaMessage>()
        backgroundScope.launch { vm.messages.collect { said += it } }
        val (t, winner) = page(vm)!!.meta!!.winner!!
        vm.onCopy(t, winner)
        runCurrent()
        assertEquals(store.value.teams.first().id, said.single().openTeamId)
        assertEquals("Cup a · 1st", store.value.teams.first().name)
    }

    @Test fun recentsKeepOrderAndDropUnknownIds() = runTest(dispatcher) {
        val vm = vm(recent = flowOf(listOf("incineroar", "missingno", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Incineroar", "Garchomp"), vm.state.value.recent.map { it.name })
    }
}
