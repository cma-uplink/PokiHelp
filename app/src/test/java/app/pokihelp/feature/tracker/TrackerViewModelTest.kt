package app.pokihelp.feature.tracker

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.viewModelScope
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import app.pokihelp.feature.battle.sixSlots
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    @After fun tearDown() = releaseMain()

    private var tick = 0L
    private val appFormat = MutableStateFlow(BattleFormat.DOUBLES)

    private fun vm(store: TrackerStore, matches: MatchLogStore = MatchLogStore(MemoryPrefsStore()), saveScope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher())) = TrackerViewModel(
        data, MutableStateFlow(listOf(team)), MutableStateFlow(StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))), flowOf(null),
        appFormat, store, matches, saveScope, "t", engineFor = { engine },
        now = { 1000L }, newId = { "id${counter++}" }, clock = { tick }, compute = Dispatchers.Unconfined,
    )
    private var counter = 0

    private suspend fun TrackerViewModel.until(p: (TrackerState) -> Boolean) = combine(current, beliefs) { c, b -> stateOf(c, b) }.first { it != null && p(it) }!!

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
        val live = vm.live.first { it?.matchups != null && it.session == vm.session }!!
        assertEquals(4, live.matchups!!.size)
        // Every change is saved: a new screen after a restart offers to resume.
        assertEquals(TrackerStage.BATTLE, store.session.first { it.session?.game?.turns?.last()?.size == 1 }.session!!.stage)
        val again = vm(store)
        again.until { true }
        assertTrue(again.resumePrompt.value)
        assertEquals(1, again.session!!.game.turns.last().size)
        vm.onUndo()
        assertTrue(vm.until { it.session.game.turns.last().isEmpty() && !it.stale }.read.observations[0].isEmpty())
    }

    @Test fun changingTheSetUpClearsPicksMadeForTheOldOne() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.until { it.session.teamId == "t" }
        vm.onOpponent(0, "garchomp"); vm.onOpponent(1, "kingambit")
        vm.onStart()
        vm.plan.first { it?.plan != null }
        vm.until { it.session.game.myBrought.size == 4 }
        vm.onTheirLead(0); vm.onTheirLead(1)
        // Back with nothing changed: the picks stay.
        vm.onBackToSetup()
        vm.onOpponent(1, "kingambit")
        assertEquals(4, vm.session!!.game.myBrought.size)
        assertEquals(listOf(0, 1), vm.session!!.game.oppLeads)
        // A different opponent: the picks were for the old preview, so they go and the plan fills them again.
        vm.onOpponent(1, null)
        assertTrue(vm.session!!.game.myBrought.isEmpty() && vm.session!!.game.myLeads.isEmpty() && vm.session!!.game.oppLeads.isEmpty())
        vm.onStart()
        vm.plan.first { it?.plan != null }
        vm.until { it.session.game.myBrought.size == 4 }
        vm.onBackToSetup()
        vm.onFormat(false) // Singles brings 3 and leads 1: Doubles picks don't fit
        assertTrue(vm.session!!.game.myBrought.isEmpty())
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

    @Test fun theSavedBattleIsKeptForItsSheet() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        vm.until { it.opp != null }
        val battle = vm.session!!
        vm.onEnding(true)
        vm.onEndGame(MatchResult.WIN, "", rating = 1612)
        vm.until { it.session.stage == TrackerStage.SETUP }
        val saved = vm.lastResult.value!!
        assertEquals(listOf(battle.id, vm.session!!.id, battle.game.matchId), listOf(saved.battle.id, saved.nextId, saved.matchId))
        assertFalse(vm.ending.value)
        // The next game starts with the rating of the last one.
        assertEquals(1612, vm.lastRating.first { it != null })
        vm.onResultShown()
        assertNull(vm.lastResult.value)
    }

    @Test fun endOnABattleInProgressAsksForItsResult() = runTest {
        val store = TrackerStore(MemoryPrefsStore())
        vm(store).toBattle()
        store.session.first { it.session?.stage == TrackerStage.BATTLE }
        val again = vm(store)
        again.until { true }
        assertTrue(again.resumePrompt.value)
        again.onEndFromResume()
        assertTrue(again.ending.value && !again.resumePrompt.value)
        assertEquals(TrackerStage.BATTLE, again.session!!.stage)
        // Before the first turn there is nothing to save: it goes.
        val early = TrackerStore(MemoryPrefsStore()).also { it.save(TrackerSession("p", 1, BattleFormat.DOUBLES, oppPreview = listOf("garchomp"), stage = TrackerStage.PREVIEW)) }
        val vm2 = vm(early)
        vm2.until { true }
        vm2.onEndFromResume()
        assertFalse(vm2.ending.value)
        assertEquals(TrackerStage.SETUP, vm2.session!!.stage)
    }

    @Test fun aFoeNotInThePreviewTakesAnEmptyPlace() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        assertEquals(2, vm.onAddFoe("incineroar"))
        assertEquals("already there", 0, vm.onAddFoe("garchomp"))
        listOf("charizard", "talonflame", "dragapult").forEach { vm.onAddFoe(it) }
        assertNull("no place left", vm.onAddFoe("rotomwash"))
        assertEquals(listOf("garchomp", "kingambit", "incineroar", "charizard", "talonflame", "dragapult"), vm.session!!.oppPreview)
    }

    @Test fun aBattleCanStartWithoutTheirTeam() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.until { it.session.teamId == "t" }
        assertTrue(vm.canStart(vm.session!!))
        vm.onStart()
        vm.until { it.session.stage == TrackerStage.PREVIEW }
        (0..3).forEach(vm::onToggleBring); vm.onToggleLead(0); vm.onToggleLead(1)
        vm.onBattle()
        assertEquals(TrackerStage.BATTLE, vm.session!!.stage)
        assertFalse(vm.canStart(vm.session!!.copy(slots = emptyList())))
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

    // ---- Review fixes ----

    @Test fun i1QuickTapsAllCountAndADoubleTapIsOneTurn() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        val them0 = Ref(false, 0)
        vm.setHp(them0, 50)
        (51..53).forEach { vm.setHp(them0, it) } // no waiting for the engine in between
        repeat(2) { vm.stepStage(them0, SPE, -1) }
        assertEquals(53, vm.current.value!!.read!!.theirs[0].hp)
        assertEquals(-2, vm.current.value!!.read!!.theirs[0].spe)
        vm.log(LoggedEvent.SwitchIn(Ref(false, 0), 1)) // the board is current at once
        assertEquals(1, vm.current.value!!.read!!.theirs[0].position)
        tick = 10_000
        vm.onNextTurn(); tick += 100; vm.onNextTurn()
        assertEquals(2, vm.session!!.game.turns.size)
        tick += TAP_GAP_MS; vm.onNextTurn()
        assertEquals(3, vm.session!!.game.turns.size)
        vm.onUndo(); vm.onUndo() // two quick undos are two, and right after Next turn
        assertEquals(1, vm.session!!.game.turns.size)
    }

    @Test fun i2IdeasAndLiveNumbersCarryTheirOwnPositionAndNames() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        vm.onIdeas(true)
        val old = vm.ideas.first { it is IdeasState.Ready } as IdeasState.Ready
        val out = old.live.mineAt[0]!!
        val incoming = vm.session!!.game.myBrought.first { it !in old.live.mineAt }
        vm.log(LoggedEvent.SwitchIn(Ref(true, incoming), 0))
        // The earlier ideas still name the Pokémon they were worked out for, and no longer match the session (the screen hides them).
        assertEquals(out, old.live.mineAt[0])
        assertTrue(old.live.session != vm.session)
        val fresh = vm.ideas.first { it is IdeasState.Ready && it.live.session == vm.session } as IdeasState.Ready
        assertEquals(incoming, fresh.live.mineAt[0])
        assertEquals(incoming, vm.live.first { it?.session == vm.session }!!.mineAt[0])
    }

    @Test fun i3SavingTwiceLeavingAndRetryingKeepOneMatch() = runTest {
        val matches = MatchLogStore(MemoryPrefsStore())
        val prefs = MemoryPrefsStore()
        val vm = vm(TrackerStore(prefs), matches)
        vm.toBattle()
        val id = vm.session!!.game.matchId!! // fixed when the game starts
        val midBattle = vm.session!!
        vm.onEndGame(MatchResult.WIN, "a"); vm.onEndGame(MatchResult.WIN, "a") // a double tap
        vm.viewModelScope.cancel() // Back while saving
        vm.endState.first { it == EndState.Idle }
        assertEquals(listOf(id), matches.state.first().matches.map { it.id })
        // The app died after the match was written but before the battle was cleared: saving again replaces it.
        val store2 = TrackerStore(MemoryPrefsStore()).also { it.save(midBattle) }
        val again = vm(store2, matches)
        again.current.first { it != null }
        again.onResume()
        again.onEndGame(MatchResult.LOSS, "b")
        again.endState.first { it == EndState.Idle }
        val saved = matches.state.first().matches.single()
        assertEquals(id, saved.id)
        assertEquals(MatchResult.LOSS, saved.result)
    }

    @Test fun i8TypedHpIsInTheLogBeforeAnyOtherTap() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        val mine = Ref(true, vm.session!!.game.myLeads[0])
        listOf(1, 11, 112).forEach { vm.typeHp(mine, it) } // the field reports each digit as it is typed
        tick = 10_000
        vm.onNextTurn()
        assertEquals(listOf(listOf(LoggedEvent.Hp(mine, 112)), emptyList()), vm.session!!.game.turns)
    }

    @Test fun aFullLogAsksBeforeItDropsAMatch() = runTest {
        val matches = MatchLogStore(MemoryPrefsStore())
        matches.update { List(MAX_MATCHES) { i -> MatchRecord("old$i", i.toLong() - 5000, BattleFormat.DOUBLES, MatchResult.WIN) } }
        val vm = vm(TrackerStore(MemoryPrefsStore()), matches)
        vm.toBattle()
        vm.onEndGame(MatchResult.WIN, "")
        vm.endState.first { it == EndState.ConfirmDrop }
        assertTrue(matches.state.first().matches.any { it.id == "old0" }) // nothing dropped yet
        vm.onEndGame(MatchResult.WIN, "", dropOldest = true)
        vm.endState.first { it == EndState.Idle }
        val after = matches.state.first().matches
        assertEquals(MAX_MATCHES, after.size)
        assertTrue(after.none { it.id == "old0" })
    }

    @Test fun aMatchOlderThanAFullLogIsRefusedAndTheBattleStays() = runTest {
        val matches = MatchLogStore(MemoryPrefsStore())
        matches.update { List(MAX_MATCHES) { i -> MatchRecord("new$i", 9000L + i, BattleFormat.DOUBLES, MatchResult.WIN) } }
        val vm = vm(TrackerStore(MemoryPrefsStore()), matches)
        vm.toBattle()
        vm.onEndGame(MatchResult.WIN, "")
        vm.endState.first { it is EndState.Failed }
        assertEquals(TrackerStage.BATTLE, vm.session!!.stage)
    }

    @Test fun anUnreadableBattleIsKeptUntilANewOneStarts() = runTest {
        val prefs = MemoryPrefsStore()
        val key = stringPreferencesKey("session_json")
        prefs.edit { it[key] = "{broken" }
        val vm = vm(TrackerStore(prefs))
        vm.until { it.session.teamId == "t" }
        vm.onOpponent(0, "garchomp")
        assertEquals("{broken", prefs.data.first()[key])
        vm.onStart()
        prefs.data.first { it[key] != "{broken" }
        assertTrue(!vm.load.value!!.unreadable) // and the note goes
    }

    @Test fun theRoutesTeamWinsOverALeftoverSetUp() = runTest {
        val store = TrackerStore(MemoryPrefsStore())
        store.save(TrackerSession("s", 1, BattleFormat.DOUBLES, teamId = "other", teamName = "Other"))
        val vm = vm(store)
        assertEquals("Team", vm.until { it.session.teamId == "t" }.session.teamName)
    }

    @Test fun aMisfitInGame1DoesNotFollowIntoGame2() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.until { it.session.teamId == "t" }
        vm.onBestOf3(true)
        vm.toBattle()
        vm.log(LoggedEvent.Item(Ref(false, 0), "choicescarf"))
        vm.log(LoggedEvent.Item(Ref(false, 0), "lifeorb")) // contradicts the first
        assertTrue(vm.until { !it.stale && it.opp != null }.opp!![0]!!.misfit)
        vm.onEndGame(MatchResult.WIN, "")
        vm.endState.first { it == EndState.Idle }
        vm.onNextGame()
        assertTrue(!vm.until { !it.stale && it.opp != null && it.session.gameNumber == 2 }.opp!![0]!!.misfit)
    }

    /** The sheet under a misfit: no "many sets are still possible" beside "These logs don't fit any usual set". */
    @Test fun aMisfitIsNotAlsoHardToRead() {
        val sets = (1..10).map { Weighted(SetGuess("garchomp", null, "roughskin", Nature.JOLLY, Stats(it, 0, 0, 0, 0, 0), false), 0.1) }
        val speed = SpeedRange(100, 120, 110, 0.5)
        val belief = Belief("garchomp", sets, emptyList(), emptyList(), noUsage = false)
        assertTrue(OppRead(belief, misfit = false, speed, speed).hardToRead)
        assertFalse(OppRead(belief.copy(misfitAt = listOf(0)), misfit = true, speed, speed).hardToRead)
    }

    @Test fun aBattleThatCannotBeReplayedIsSaidNotACrash() = runTest {
        val store = TrackerStore(MemoryPrefsStore())
        store.save(TrackerSession("s", 1, BattleFormat.DOUBLES, oppFacts = listOf(LoggedEvent.Ability(Ref(false, 9), "x")), stage = TrackerStage.BATTLE))
        val vm = vm(store)
        assertNull(vm.current.first { it != null }!!.read)
        vm.onDiscard()
        assertTrue(vm.current.value!!.read != null)
    }

    @Test fun aTypedZeroOnlyFaintsOnceItIsMeant() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        val a = Ref(false, 0)
        fun hp() = vm.current.value!!.read!!.theirs[0].hp
        vm.typeHp(a, 0) // "0", on the way to "05"
        assertEquals(100, hp())
        vm.typeHp(a, 5)
        vm.commitTyped() // the field loses focus
        assertEquals(5, hp())
        vm.typeHp(a, 0); vm.typeHp(a, null); vm.commitTyped() // typed, then emptied
        assertEquals(5, hp())
        vm.typeHp(a, 0); vm.commitTyped()
        assertEquals(0, hp())
        vm.onUndo()
        // A 0 still in the field belongs to the turn it was typed in, not a later one.
        vm.typeHp(a, 0)
        tick = 10_000
        vm.onNextTurn()
        assertEquals(LoggedEvent.Hp(a, 0), vm.session!!.game.turns[0].last())
        assertTrue(vm.session!!.game.turns[1].isEmpty())
    }

    @Test fun i5ANumberBeingClearedIsNeverLogged() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        val a = Ref(false, 0)
        fun hp() = vm.current.value!!.read!!.theirs[0].hp
        vm.typeHp(a, 10); vm.typeHp(a, 1); vm.typeHp(a, null); vm.commitTyped() // "100" deleted, then the sheet closed
        assertEquals(100, hp())
        assertTrue(vm.session!!.game.turns.last().isEmpty())
        vm.typeHp(a, 4); assertEquals(100, hp()); vm.typeHp(a, 45) // half a number is not a value
        vm.commitTyped(); vm.commitTyped()
        assertEquals(listOf(LoggedEvent.Hp(a, 45)), vm.session!!.game.turns.last())
        vm.typeHp(a, 30); vm.setHp(a, 31) // the slider replaces the number in the field
        assertEquals(31, hp())
        vm.typeHp(a, 3); vm.setHp(a, 75) // a chip replaces it
        assertEquals(75, hp())
        val b = Ref(false, 1)
        vm.typeHp(a, 60); vm.typeHp(b, 50); vm.commitTyped() // moving to another field keeps the first
        assertEquals(60 to 50, hp() to vm.current.value!!.read!!.theirs[1].hp)
    }

    @Test fun theNextBattlesEndSheetStartsClean() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        vm.onEndGame(MatchResult.WIN, "")
        vm.until { it.session.stage == TrackerStage.SETUP }
        assertEquals(EndState.Idle, vm.endState.first { it != EndState.Saving }) // nothing left over to close the next sheet
    }

    @Test fun endingABattleUsesTheAppsFormat() = runTest {
        val vm = vm(TrackerStore(MemoryPrefsStore()))
        vm.toBattle()
        appFormat.value = BattleFormat.SINGLES
        vm.onDiscard()
        assertEquals(BattleFormat.SINGLES, vm.session!!.format)
    }

    @Test fun aFailedSaveIsSaid() = runTest {
        val vm = vm(TrackerStore(FlakyStore(failWrites = 100)))
        vm.until { it.session.teamId == "t" }
        assertEquals(SAVE_FAILED, vm.message.first { it != null })
    }
}
