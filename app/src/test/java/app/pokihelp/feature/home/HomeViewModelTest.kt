package app.pokihelp.feature.home

import app.pokihelp.feature.drills.QuizState
import app.pokihelp.feature.drills.QuizRecord
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.LiveMovers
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
import app.pokihelp.feature.tracker.GameLog
import app.pokihelp.feature.tracker.TrackerLoad
import app.pokihelp.feature.tracker.TrackerSession
import app.pokihelp.feature.tracker.TrackerStage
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(
        teams: Flow<TeamsState> = flowOf(TeamsState(emptyList())), editedAt: Flow<Map<String, Long>> = flowOf(emptyMap()), recent: Flow<List<String>> = flowOf(emptyList()),
        lastCalc: Flow<String?> = flowOf(null), battle: Flow<TrackerLoad> = flowOf(TrackerLoad(null)), usage: Flow<UsageFile?> = flowOf(null), tournaments: Flow<TournamentFile?> = flowOf(null),
        brains: Flow<TeamBrain> = flowOf(BrainFactory.create(BrainContext(RealData.data, true, emptyList(), emptyList()))),
        pending: Flow<Map<String, Team>> = flowOf(emptyMap()), store: MutableStateFlow<TeamsState>? = null,
        format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES), matches: List<MatchRecord> = emptyList(), seasons: List<Season> = emptyList(),
        threats: (Boolean) -> List<String> = { listOf("garchomp") }, liveThreats: suspend (Boolean) -> TopThreats? = { null }, liveMovers: suspend (Boolean) -> app.pokihelp.core.data.meta.LiveMovers? = { null }, quiz: Flow<QuizState?> = flowOf(null), topFoes: suspend (Boolean) -> TopThreats? = { null }, shown: (Boolean) -> Flow<app.pokihelp.core.data.meta.ShownUsage?> = { flowOf(null) }, saved: app.pokihelp.core.data.SavedResults<TeamGlance>? = null, today: () -> LocalDate = { LocalDate.parse("2026-12-15") }, zone: () -> ZoneId = { ZoneOffset.UTC },
    ): HomeViewModel {
        val updates = UpdateController(false, { error("unused") }, TestScope(dispatcher))
        val from = HomeSources(
            store ?: teams, pending, editedAt, recent, lastCalc, battle, format = format, brains = brains, threatIds = threats, liveThreats = liveThreats, liveMovers = liveMovers, usage = usage, tournaments = tournaments, shown = shown,
            matches = flowOf(MatchLogState(matches)), seasons = flowOf(SeasonsState(seasons)),
            saved = saved, quiz = quiz, topFoes = topFoes,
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

    @Test fun theSavedGlanceShowsWithoutTheBrainAndTheNewOneReplacesIt() = runTest(dispatcher) {
        val file = java.io.File.createTempFile("home", ".json").apply { delete(); deleteOnExit() }
        val a = team("a", "garchomp")
        val saved = app.pokihelp.core.data.SavedResults(file, TeamGlance.serializer(), backgroundScope)
        val old = TeamGlance(null, listOf(Attention("Saved", "")))
        saved.put("a", a.slots, true, old)
        val brain = MutableSharedFlow<TeamBrain>(replay = 1)
        val vm = vm(flowOf(TeamsState(listOf(a, team("b", "incineroar")))), brains = brain, saved = saved)
        assertEquals(mapOf("a" to old), page(vm)!!.glances.mapKeys { it.key.id }) // b has none, so it still waits
        brain.emit(BrainFactory.create(BrainContext(RealData.data, true, emptyList(), emptyList())))
        val now = page(vm)!!.glances.mapKeys { it.key.id }
        assertEquals(setOf("a", "b"), now.keys)
        assertEquals("5 slots empty", now.getValue("a").attention.last().text)
        assertEquals(now["a"], saved.get("a", a.slots, true))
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

    @Test fun tryAgainReadsTheTeamsAfresh() = runTest(dispatcher) {
        var broken = true
        val vm = vm(teams = flow { if (broken) throw IllegalStateException("boom") else emit(TeamsState(listOf(team("a", "garchomp")))) })
        assertEquals(HomeTeams.Error, page(vm)!!.teams)
        broken = false; vm.onRetryTeams(); advanceTimeBy(10_000); runCurrent()
        assertEquals(1, (vm.page.value!!.teams as HomeTeams.Loaded).teams.size)
    }

    @Test fun aBattleAndTheLastCalcBothShow() = runTest(dispatcher) {
        val session = TrackerSession("s", 0, BattleFormat.DOUBLES, stage = TrackerStage.BATTLE, games = listOf(GameLog(turns = listOf(emptyList()))))
        val p = page(vm(lastCalc = flowOf(encodeLastCalc(defaultInputs(RealData.data))), battle = flowOf(TrackerLoad(session))))!!
        assertEquals(PickUpKind.BATTLE, p.battle!!.kind); assertEquals(PickUpKind.CALC, p.pickUp!!.kind)
    }

    @Test fun metaNowKeepsItsPlaceUntilItsDataIsRead() = runTest(dispatcher) {
        val vm = vm(usage = flowOf(MetaFixtures.usageFile()), tournaments = flowOf(MetaFixtures.tournamentFile()))
        backgroundScope.launch { vm.page.collect { } }
        advanceTimeBy(300); runCurrent()
        assertTrue(vm.page.value!!.metaLoading); assertNull(vm.page.value!!.meta)
        advanceTimeBy(10_000); runCurrent()
        assertFalse(vm.page.value!!.metaLoading); assertNotNull(vm.page.value!!.meta)
    }

    @Test fun theQuizFollowsItsStoreAndThePhonesDay() = runTest(dispatcher) {
        var day = LocalDate.parse("2026-12-31")
        val quiz = MutableStateFlow<QuizState?>(null)
        val vm = vm(quiz = quiz, today = { day })
        assertNull(page(vm)!!.quiz) // not read yet
        quiz.value = QuizState(QuizRecord(day.toEpochDay(), 8, 3)); runCurrent()
        assertEquals(QuizNow(score = 8, streak = 3), vm.page.value!!.quiz)
        day = day.plusDays(1); vm.onResume(); runCurrent()
        assertEquals(QuizNow(streak = 3), vm.page.value!!.quiz)
        day = day.plusDays(1); vm.onResume(); runCurrent()
        assertEquals(QuizNow(), vm.page.value!!.quiz)
    }

    @Test fun theRiserComesBelowTheFoldAndLeavesWithItsTeam() = runTest(dispatcher) {
        val store = MutableStateFlow(TeamsState(listOf(team("a", "garchomp"), team("b", "incineroar"))))
        val up = MoverRow(MetaFixtures.mon("kingambit", 3, 0.0, null), Mover.RISING, 4.0, places = true)
        val vm = vm(
            store = store, shown = { flowOf(ShownUsage(null, live = true, updated = "2026-12-31")) }, liveMovers = { LiveMovers("2026-12-24", "2026-12-31", listOf(up)) },
            topFoes = { TopThreats(listOf("kingambit"), null, BATTLE_DATA_NAME, "2026-12-31") },
        )
        backgroundScope.launch { vm.page.collect { } }
        advanceTimeBy(300); runCurrent()
        assertNotNull(vm.page.value); assertNull(vm.page.value!!.riser)
        advanceTimeBy(10_000); runCurrent()
        assertEquals("a", vm.page.value!!.riser!!.team.id)
        assertEquals("Team a has no answer to it", vm.page.value!!.riser!!.caption)
        store.value = TeamsState(store.value.teams.drop(1)); runCurrent()
        assertNull(vm.page.value!!.riser) // never the old team's line
        advanceTimeBy(1_000); runCurrent()
        assertEquals("b", vm.page.value!!.riser!!.team.id)
    }

    @Test fun withoutLiveDataThereIsNoRiser() = runTest(dispatcher) {
        val teams = flowOf(TeamsState(listOf(team("a", "garchomp"))))
        assertNull(page(vm(teams, topFoes = { TopThreats(listOf("kingambit"), null, BATTLE_DATA_NAME, "2026-12-31") }))!!.riser)
        assertNull(page(vm(teams, shown = { flowOf(ShownUsage(null, live = true, updated = "2026-12-31")) }, topFoes = { throw IllegalStateException("boom") }))!!.riser)
    }
}
