package app.pokihelp.feature.battle

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class BattleViewModelTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()
    private fun brain(doubles: Boolean = true, metaTeams: List<app.pokihelp.core.data.sample.MetaTeam> = meta): TeamBrain =
        StubTeamBrain(BrainContext(data, doubles, emptyList(), metaTeams))
    private val full = Team("a", "Full", meta[1].slots)
    private val three = Team("b", "Three", sixSlots(meta[2].slots.take(3)))
    private val teams = MutableStateFlow(listOf(full, three))

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = releaseMain()

    private suspend fun PlannerViewModel.until(p: (PlannerUiState) -> Boolean) = state.first { it != null && p(it) }!!
    private suspend fun MetaCheckViewModel.until(p: (MetaCheckUiState) -> Boolean) = state.first { it != null && p(it) }!!

    /** A brain whose battle calls throw: the screens say "unavailable" instead of crashing (spec 8.6). */
    private fun broken(): TeamBrain = object : TeamBrain by brain() {
        override fun bringFour(slots: List<app.pokihelp.core.data.TeamSlot>, opponents: List<app.pokihelp.core.data.TeamSlot>, checkCancel: () -> Unit) = error("boom")
        override fun metaCheck(slots: List<app.pokihelp.core.data.TeamSlot>, checkCancel: () -> Unit) = error("boom")
    }

    @Test fun aFailingBrainShowsUnavailable() = runTest {
        val planner = PlannerViewModel(data, teams, MutableStateFlow(broken()), "a", 1, work = Dispatchers.Unconfined)
        assertEquals(app.pokihelp.feature.teams.brainui.UNAVAILABLE, planner.until { it.loadedSample == 1 && it.message != PICK_THEIRS }.message)
        val meta = MetaCheckViewModel(teams, MutableStateFlow(broken()), "a", work = Dispatchers.Unconfined)
        assertEquals(app.pokihelp.feature.teams.brainui.UNAVAILABLE, meta.until { true }.message)
    }

    @Test fun plannerAsksForOpponentsThenPlansAndFollowsEdits() = runTest {
        val vm = PlannerViewModel(data, teams, MutableStateFlow(brain()), "a", null, work = Dispatchers.Unconfined)
        assertEquals(PICK_THEIRS, vm.until { true }.message)
        vm.onOpponent(1, "garchomp")
        val s = vm.until { it.plan != null }
        assertEquals("a", s.team!!.id)
        assertEquals(listOf(1), s.opponentIndex)
        assertEquals(4, s.plan!!.bring.size)
        assertEquals(listOf(1), s.plan!!.answers.map { s.opponentIndex[it.opponent] })
        vm.onOpponent(3, "nosuchmon") // unknown ids are ignored
        vm.onOpponent(4, "kingambit")
        assertEquals(listOf(1, 4), vm.until { it.opponentIndex.size == 2 }.opponentIndex)
        vm.onClearOpponent(1)
        assertEquals(listOf(4), vm.until { it.opponentIndex.size == 1 }.opponentIndex)
        vm.onClearAll()
        assertEquals(PICK_THEIRS, vm.until { it.plan == null }.message)
    }

    @Test fun plannerLoadsSamplesAndTheRoutePreset() = runTest {
        val vm = PlannerViewModel(data, teams, MutableStateFlow(brain()), null, 2, work = Dispatchers.Unconfined)
        val preset = vm.until { it.loadedSample == 2 }
        assertEquals(sixSlots(meta[2].slots), preset.opponents)
        assertEquals("first team when none is given", "a", preset.team!!.id)
        vm.onLoadSample(4)
        assertEquals(sixSlots(meta[4].slots), vm.until { it.loadedSample == 4 }.opponents)
        val ignored = PlannerViewModel(data, teams, MutableStateFlow(brain()), "gone", 42, work = Dispatchers.Unconfined)
        val s = ignored.until { true }
        assertEquals(-1, s.loadedSample)
        assertTrue(s.opponents.all { it.speciesId == null })
        assertEquals("a deleted team falls back to the first", "a", s.team!!.id)
    }

    /** Wisp idea 7: "Plan against this team" opens the planner with a tournament team as their team, named, on the first of mine. */
    @Test fun plannerLoadsATournamentTeamAsTheirs() = runTest {
        val foe = app.pokihelp.core.data.sample.MetaTeam("1st · Cup n", meta[3].slots.take(5))
        val vm = PlannerViewModel(data, teams, MutableStateFlow(brain()), null, null, loadFoe = { foe }, work = Dispatchers.Unconfined)
        val s = vm.until { it.plan != null }
        assertEquals(sixSlots(foe.slots), s.opponents)
        assertEquals("1st · Cup n", s.foeName)
        assertEquals("first team when none is given", "a", s.team!!.id)
        vm.onClearOpponent(0) // once their team changes, it is no longer that team
        assertNull(vm.until { it.opponents[0].speciesId == null }.foeName)
        val none = PlannerViewModel(data, teams, MutableStateFlow(brain()), "a", null, loadFoe = { null }, work = Dispatchers.Unconfined)
        assertEquals(PICK_THEIRS, none.until { true }.message) // a team the file no longer has loads nothing
    }

    @Test fun plannerNeedsEnoughMembersAndRecomputesOnFormatChange() = runTest {
        val brains = MutableStateFlow(brain())
        val vm = PlannerViewModel(data, teams, brains, "b", 0, work = Dispatchers.Unconfined)
        assertEquals("Add at least 4 Pokémon to your team.", vm.until { it.loadedSample == 0 }.message)
        brains.value = brain(doubles = false) // Singles: three is enough
        val singles = vm.until { it.plan != null }
        assertEquals(3, singles.plan!!.bring.size)
        assertEquals(1, singles.plan!!.lead.size)
        vm.onTeam("a")
        assertEquals(3, vm.until { it.team?.id == "a" && it.plan != null }.plan!!.bring.size)
    }

    @Test fun plannerWithNoTeams() = runTest {
        val s = PlannerViewModel(data, MutableStateFlow(emptyList()), MutableStateFlow(brain()), null, null, work = Dispatchers.Unconfined).until { true }
        assertNull(s.team); assertNull(s.message); assertNull(s.plan)
    }

    @Test fun metaCheckStates() = runTest {
        val ok = MetaCheckViewModel(teams, MutableStateFlow(brain()), "a", work = Dispatchers.Unconfined).until { true }
        assertEquals(meta.size, ok.matchups.size)
        assertEquals("0 good, 6 even, 0 bad", ok.summary)
        assertNull(ok.message)
        assertEquals(TEAM_NOT_FOUND, MetaCheckViewModel(teams, MutableStateFlow(brain()), "gone", work = Dispatchers.Unconfined).until { true }.message)
        assertEquals(NO_SAMPLES, MetaCheckViewModel(teams, MutableStateFlow(brain(metaTeams = emptyList())), "a", work = Dispatchers.Unconfined).until { true }.message)
        val brains = MutableStateFlow(brain())
        val vm = MetaCheckViewModel(teams, brains, "b", work = Dispatchers.Unconfined)
        assertEquals("Add at least 4 Pokémon to your team.", vm.until { true }.message)
        brains.value = brain(doubles = false)
        assertEquals(meta.size, vm.until { it.message == null }.matchups.size)
    }

    @Test fun metaCheckSortsTheEngineAnswer() {
        val b = brain()
        val plan = b.bringFour(full.slots, meta[0].slots)
        val verdicts = listOf(MatchVerdict.GOOD, MatchVerdict.BAD, MatchVerdict.EVEN, MatchVerdict.GOOD, MatchVerdict.BAD, MatchVerdict.EVEN)
        val s = metaCheckState(full, b) { meta.mapIndexed { i, t -> MetaMatchup(i, t, verdicts[i], 0.5, emptyList(), plan) } }
        assertEquals(listOf(1, 4, 2, 5, 0, 3), s.matchups.map { it.index })
        assertEquals("2 good, 2 even, 2 bad", s.summary)
    }
}
