package app.pokihelp.feature.battle

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import app.pokihelp.releaseMain
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Wave 2: the Meta check against the top 20, the planner's paste and notes, and Compare teams. */
@OptIn(ExperimentalCoroutinesApi::class)
class BattleWave2ViewModelTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()
    private fun brain(): TeamBrain = StubTeamBrain(BrainContext(data, true, emptyList(), meta))
    private val full = Team("a", "Full", meta[1].slots)
    private val other = Team("b", "Other", meta[3].slots)
    private val teams = MutableStateFlow(listOf(full, other))
    private val file: TournamentFile by lazy { parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()) }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = releaseMain()

    @Test fun metaCheckRunsAgainstTheTopTwentyWithPlannerKeys() = runTest {
        val files = MutableStateFlow<TournamentFile?>(null)
        val vm = MetaCheckViewModel(teams, MutableStateFlow(brain()), "a", files, work = Dispatchers.Unconfined)
        val sample = vm.state.first { it != null }!!
        assertFalse(sample.tournament)
        assertEquals(meta.size, sample.matchups.size)
        assertTrue(sample.foeKeys.isEmpty())
        files.value = file
        val top = vm.state.first { it?.tournament == true }!!
        assertEquals(TOP_TEAMS, top.matchups.size)
        assertEquals(TOP_TEAMS, top.foeKeys.size)
        assertEquals("Good 0 · Even 20 · Bad 0", top.summary)
        top.matchups.forEach { m -> assertNotNull(app.pokihelp.feature.meta.tourFoe(file, top.foeKeys[m.index])) }
    }

    @Test fun pasteFillsTheirTeamAndThePlanCarriesNotes() = runTest {
        val b = brain()
        val vm = PlannerViewModel(MutableStateFlow(data), teams, MutableStateFlow(b), "a", null, work = Dispatchers.Unconfined)
        assertEquals(PICK_THEIRS, vm.state.first { it != null }!!.message)
        vm.onPaste(emptyList()) // nothing readable changes nothing
        assertEquals(PICK_THEIRS, vm.state.first { it != null }!!.message)
        val theirs = theirTeamFromText("Farigiraf / Kingambit", data)
        vm.onPaste(theirs)
        val s = vm.state.first { it?.plan != null }!!
        assertEquals(sixSlots(theirs), s.opponents)
        assertEquals(planNotes(data, b, sixSlots(full.slots), s.plan!!, theirs), s.notes)
    }

    @Test fun compareResolvesTwoTeamsAndSwaps() = runTest {
        val vm = CompareTeamsViewModel(teams, MutableStateFlow(brain()), "a", null, work = Dispatchers.Unconfined)
        val s = vm.state.first { it?.a != null }!!
        assertEquals("a", s.aId); assertEquals("b", s.bId)
        assertEquals("Full", s.a!!.team.name); assertEquals("Other", s.b!!.team.name)
        vm.onSwap()
        assertEquals("a", vm.state.first { it?.aId == "b" }!!.bId)
        vm.onB("b") // B's choice is A's team: they swap back
        val back = vm.state.first { it?.bId == "b" }!!
        assertEquals("a", back.aId)
    }

    @Test fun compareNeedsTwoTeamsAndSurvivesAFailingBrain() = runTest {
        val one = CompareTeamsViewModel(MutableStateFlow(listOf(full)), MutableStateFlow(brain()), "a", null, work = Dispatchers.Unconfined)
        assertEquals(COMPARE_NEEDS_TWO, one.state.first { it != null }!!.message)
        val none = CompareTeamsViewModel(MutableStateFlow(emptyList()), MutableStateFlow(brain()), null, null, work = Dispatchers.Unconfined).state.first { it != null }!!
        assertTrue(none.teams.isEmpty()); assertNull(none.message); assertNull(none.a)
        val broken = object : TeamBrain by brain() {
            override fun score(slots: List<TeamSlot>, checkCancel: () -> Unit) = error("boom")
        }
        val vm = CompareTeamsViewModel(teams, MutableStateFlow(broken), "a", "b", work = Dispatchers.Unconfined)
        assertEquals(UNAVAILABLE, vm.state.first { it != null }!!.message)
    }

    @Test fun compareKeepsBothChoicesOverProcessDeath() = runTest {
        val third = Team("c", "Third", meta[4].slots)
        val all = MutableStateFlow(listOf(full, other, third))
        val saved = SavedStateHandle()
        val vm = CompareTeamsViewModel(all, MutableStateFlow(brain()), "a", null, work = Dispatchers.Unconfined, saved = saved)
        vm.state.first { it?.a != null }
        vm.onB("c")
        val again = CompareTeamsViewModel(all, MutableStateFlow(brain()), "a", null, work = Dispatchers.Unconfined, saved = saved).state.first { it != null }!!
        assertEquals("a" to "c", again.aId to again.bId)
    }
}
