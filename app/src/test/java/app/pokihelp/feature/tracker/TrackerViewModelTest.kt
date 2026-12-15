package app.pokihelp.feature.tracker

import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import app.pokihelp.feature.battle.sixSlots
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModelTest {
    private val data = ProFixtures.data
    private val team = Team("t", "Team", sixSlots(listOf(ProFixtures.incineroar, ProFixtures.garchomp, ProFixtures.kingambit, ProFixtures.talonflame)))
    private val engine = DefaultBattleEngine(data, ProFixtures.usage)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(store: TrackerStore, matches: MatchLogStore = MatchLogStore(MemoryPrefsStore())) = TrackerViewModel(
        data, MutableStateFlow(listOf(team)), MutableStateFlow(StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))), flowOf(null),
        flowOf(BattleFormat.DOUBLES), store, matches, CoroutineScope(UnconfinedTestDispatcher()), "t", engineFor = { engine },
        now = { 1000L }, newId = { "id${counter++}" },
    )
    private var counter = 0

    private suspend fun TrackerViewModel.until(p: (TrackerState) -> Boolean) = state.first { it != null && p(it) }!!

    /** Set up, preview (the plan fills the picks), battle with leads. */
    private suspend fun TrackerViewModel.toBattle() {
        until { it.session.teamId == "t" }
        onOpponent(0, "garchomp")
        onOpponent(1, "kingambit")
        onStart()
        until { it.session.stage == TrackerStage.PREVIEW }
        plan.first { it?.plan != null }
        until { it.session.game.myBrought.size == 4 }
        onTheirLead(0); onTheirLead(1)
        onBattle()
        until { it.session.stage == TrackerStage.BATTLE }
    }

    @Test fun setUpPreviewBattleAndBeliefsFollowTheLog() = runTest {
        val store = TrackerStore(MemoryPrefsStore())
        val vm = vm(store)
        assertEquals(TrackerStage.SETUP, vm.until { true }.session.stage)
        vm.toBattle()
        val read = vm.until { it.opp != null && it.session.stage == TrackerStage.BATTLE }
        assertEquals(setOf(0, 1), read.opp!!.keys)
        vm.log(LoggedEvent.Item(Ref(false, 0), "choicescarf"))
        val after = vm.until { s -> s.opp?.get(0)?.belief?.observations?.isNotEmpty() == true }
        assertEquals("choicescarf", after.opp!![0]!!.belief.itemShares().first().value)
        assertEquals(1.0, after.opp!![0]!!.belief.itemShares().first().p, 1e-9)
        val live = vm.live.first { it?.matchups != null }!!
        assertEquals(4, live.matchups!!.size)
        // Every change is saved: a new screen after a restart offers to resume.
        assertEquals(TrackerStage.BATTLE, store.session.first { it.session?.game?.turns?.last()?.size == 1 }.session!!.stage)
        val again = vm(store)
        again.until { true }
        assertTrue(again.resumePrompt.value)
        assertEquals(1, again.session.value!!.game.turns.last().size)
        vm.onUndo()
        assertTrue(vm.until { it.session.game.turns.last().isEmpty() }.read.observations[0].isEmpty())
    }

    @Test fun turnIdeasRunOnlyWhenOpened() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        assertEquals(IdeasState.Closed, vm.ideas.first())
        vm.onIdeas(true)
        val ready = vm.ideas.first { it is IdeasState.Ready } as IdeasState.Ready
        assertTrue(ready.ideas.isNotEmpty())
    }

    @Test fun endingAGameSavesAMatchAndStartsOver() = runTest {
        val matches = MatchLogStore(MemoryPrefsStore())
        val store = TrackerStore(MemoryPrefsStore())
        val vm = vm(store, matches)
        vm.toBattle()
        vm.until { it.opp != null }
        vm.onEndGame(MatchResult.WIN, "close")
        val saved = matches.state.first { it.matches.isNotEmpty() }.matches.single()
        assertEquals(MatchResult.WIN, saved.result)
        assertEquals(listOf("garchomp", "kingambit"), saved.oppLeads)
        assertEquals("close", saved.note)
        assertEquals(TrackerStage.SETUP, vm.until { it.session.stage == TrackerStage.SETUP }.session.stage)
        assertNull(store.session.first { it.session == null }.session)
    }

    @Test fun aBestOf3WaitsForNextGameAndKeepsTheSet() = runTest {
        val matches = MatchLogStore(MemoryPrefsStore())
        val vm = vm(TrackerStore(MemoryPrefsStore()), matches)
        vm.until { it.session.teamId == "t" }
        vm.onBestOf3(true)
        vm.toBattle()
        vm.until { it.opp != null }
        vm.onEndGame(MatchResult.LOSS, "")
        vm.until { it.session.game.result == MatchResult.LOSS }
        vm.onNextGame()
        val g2 = vm.until { it.session.gameNumber == 2 }
        assertEquals(TrackerStage.PREVIEW, g2.session.stage)
        assertEquals(1, g2.read.history.size)
        val first = matches.state.first { it.matches.isNotEmpty() }.matches.single()
        assertEquals(1, first.game)
        assertEquals(g2.session.setId, first.setId)
    }

    @Test fun aFailedReadNeverWrites() = runTest {
        val real = MemoryPrefsStore()
        val vm = vm(TrackerStore(FlakyStore(real, failReads = true)))
        vm.until { true }
        assertTrue(vm.load.value!!.error)
        vm.onOpponent(0, "garchomp")
        vm.until { it.session.oppPreview[0] == "garchomp" }
        assertTrue(real.data.first().asMap().isEmpty())
    }
}
