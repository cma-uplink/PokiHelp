package app.pokihelp.feature.builder

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.builder.BuilderCheck
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.feature.teams.history.TeamUndo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class BuilderViewModelTest {
    private val main = StandardTestDispatcher()
    private val scope = TestScope(main)
    private val fake = FakeTeamBuilder()
    private val team = BuilderSamples.team
    private val request = BuilderRequest(BuilderTask.BETTER, team)
    private val disliked = ArrayList<String>()

    @Before fun setUp() = Dispatchers.setMain(main)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(saved: SavedStateHandle = SavedStateHandle()) = BuilderViewModel(flowOf(fake), saved, main) { disliked += it }
    private fun BuilderViewModel.done() = ui.value as BuilderUi.Done
    private fun started(r: BuilderRequest = request) = vm().also { it.start(r); scope.advanceUntilIdle() }

    @Test fun `every change found is ticked and the rest is not`() = scope.runTest {
        val d = started().done()
        assertEquals(setOf(0, 1, 2), d.ticked)
        assertEquals(76.4, d.score!!.total, 0.0)
        assertFalse("known already", "score" in fake.calls)
    }

    @Test fun `beat the meta says when it found what better found`() = scope.runTest {
        val vm = vm()
        fun ask(t: BuilderTask): String? { vm.start(request.copy(task = t)); scope.advanceUntilIdle(); return vm.done().result.verdict }
        assertTrue(ask(BuilderTask.META) != SAME_AS_BETTER)
        assertTrue(ask(BuilderTask.BETTER) != SAME_AS_BETTER)
        assertEquals(SAME_AS_BETTER, ask(BuilderTask.META))
    }

    @Test fun `what a search needs is fetched first and a failure does not stop it`() = scope.runTest {
        val asked = ArrayList<Int?>()
        val vm = BuilderViewModel(flowOf(fake), SavedStateHandle(), main, prepare = { asked += it.top; error("offline") })
        vm.start(request.copy(task = BuilderTask.META, top = 50))
        advanceUntilIdle()
        assertEquals(listOf<Int?>(50), asked)
        assertTrue(vm.ui.value is BuilderUi.Done)
    }

    @Test fun `ticking off shows the score of exactly the rest and never the old number`() = scope.runTest {
        val vm = started()
        val asked = ArrayList<List<String>>()
        fake.scores = { c -> asked += c.map { it.who }; BuilderSamples.score(71.0) }
        vm.tick(1)
        assertNull("worked out", vm.done().score)
        advanceUntilIdle()
        assertEquals(listOf(listOf("Slot 6", "Incineroar")), asked)
        assertEquals(71.0, vm.done().score!!.total, 0.0)
        vm.tick(1)
        assertEquals("all again: known at once", 76.4, vm.done().score!!.total, 0.0)
    }

    @Test fun `quick ticks end on the last one's score`() = scope.runTest {
        val vm = started()
        fake.scores = { c -> BuilderSamples.score(60.0 + c.size) }
        vm.tick(0); vm.tick(1)
        advanceUntilIdle()
        assertEquals(61.0, vm.done().score!!.total, 0.0)
        vm.tick(2)
        assertEquals("nothing ticked is the team as it is", 69.2, vm.done().score!!.total, 0.0)
        assertEquals(team, vm.chosen())
    }

    @Test fun `a score that fails says so instead of the old number`() = scope.runTest {
        val vm = started()
        fake.scores = { error("no") }
        vm.tick(0)
        advanceUntilIdle()
        assertNull(vm.done().score)
        assertTrue(vm.done().scoreFailed)
    }

    @Test fun `chosen is the team with exactly what is ticked`() = scope.runTest {
        val vm = started()
        vm.tick(1); vm.tick(2)
        assertEquals(BuilderSamples.put(5, BuilderSamples.swampert), vm.chosen())
    }

    @Test fun `apply sets the team once so one undo takes everything back`() = scope.runTest {
        val vm = started()
        val want = vm.chosen()
        val undo = TeamUndo()
        var now = Team("a", "Team 1", team)
        val set = { slots: List<TeamSlot> -> val next = now.copy(slots = slots); undo.record(now, next, null); now = next }
        assertTrue(vm.apply(now.slots, set = set))
        assertEquals(want, now.slots)
        assertEquals(BuilderUi.Ask(), vm.ui.value)
        assertFalse("a second tap does nothing", vm.apply(now.slots, set = set))
        assertEquals("everything back at once", team, undo.undo()!!.slots)
        assertFalse(undo.canUndo.value)
    }

    @Test fun `a team edited meanwhile gets nothing and the page says so`() = scope.runTest {
        val vm = started()
        var applied = false
        val edited = BuilderSamples.put(0, BuilderSamples.kingambit)
        assertFalse(vm.apply(edited) { applied = true })
        assertFalse(applied)
        assertTrue(vm.done().teamChanged)
        vm.again(edited)
        advanceUntilIdle()
        assertEquals(edited, vm.done().request.slots)
        assertFalse(vm.done().teamChanged)
    }

    @Test fun `locks set in the pop-up are no edit but a lock set since is`() = scope.runTest {
        val locked = BuilderSamples.put(0, lockWhole(BuilderSamples.pinsir, true))
        assertTrue(sameTeam(locked, team))
        assertFalse(sameTeam(team, locked))
        assertTrue("empty places at the end say nothing", sameTeam(team.take(2), team.take(2) + TeamSlot()))
    }

    @Test fun `a conflict is said before any search`() = scope.runTest {
        fake.checks = { BuilderSamples.conflict }
        val vm = started()
        assertEquals(BuilderSamples.conflict, (vm.ui.value as BuilderUi.Settle).check)
        assertEquals(listOf("check"), fake.calls)
    }

    @Test fun `a style that needs more is asked once`() = scope.runTest {
        fake.checks = { if (it.style == BuilderStyle.TRICK_ROOM) BuilderCheck(style = BuilderSamples.styleNeed(it).style!!.let { n -> n.copy(allowed = n.allowed.copy(release = it.release + 0)) }) else BuilderCheck() }
        val vm = started(request.copy(style = BuilderStyle.TRICK_ROOM))
        val need = (vm.ui.value as BuilderUi.Settle).check.style!!
        assertFalse("improve" in fake.calls)
        vm.settle(need.allowed)
        advanceUntilIdle()
        assertEquals(ChangeLimit.ANY, vm.done().request.limit)
        assertEquals(BuilderStyle.TRICK_ROOM, vm.done().request.style)
        assertEquals("who may go travels along", setOf(0), vm.done().request.release)
        vm.again(request.slots)
        advanceUntilIdle()
        assertEquals("a new question protects everybody again", emptySet<Int>(), (vm.ui.value as BuilderUi.Settle).request.release)
    }

    @Test fun `with everything locked nothing is searched`() = scope.runTest {
        val all = team.map { lockWhole(it, true) }
        val vm = started(request.copy(slots = all))
        assertTrue(vm.ui.value is BuilderUi.AllLocked)
        assertTrue(fake.calls.isEmpty())
        // One free move is something to search.
        started(request.copy(slots = all.toMutableList().also { it[2] = withLock(it[2], LockPart.MOVE4, false) }))
        assertTrue("improve" in fake.calls)
    }

    @Test fun `an empty team gets whole teams`() = scope.runTest {
        val vm = started(request.copy(slots = BuilderSamples.empty))
        assertTrue("finish" in fake.calls && "improve" !in fake.calls)
        vm.pickTeam(1)
        assertEquals(BuilderSamples.teams.teams[1].slots, vm.chosen())
        var got: List<TeamSlot>? = null
        assertTrue(vm.apply(BuilderSamples.empty) { got = it })
        assertEquals(BuilderSamples.teams.teams[1].slots, got)
    }

    @Test fun `cancel goes back to the question and drops the late answer`() = scope.runTest {
        val vm = vm()
        vm.start(request)
        testScheduler.runCurrent()
        vm.start(request)
        vm.cancel()
        advanceUntilIdle()
        assertEquals("the pop-up opens as it was filled in", BuilderUi.Ask(request), vm.ui.value)
    }

    @Test fun `keep looking keeps the better answer and the ticks`() = scope.runTest {
        val vm = started()
        vm.tick(1)
        advanceUntilIdle()
        fake.improves = { BuilderSamples.nothing.copy(request = it, before = BuilderSamples.score(69.2), after = BuilderSamples.score(69.2)) }
        vm.keepLooking()
        assertTrue(vm.ui.value is BuilderUi.Working)
        advanceUntilIdle()
        assertEquals(3, vm.done().result.changes.size)
        assertEquals(setOf(0, 2), vm.done().ticked)
        assertNotNull(vm.done().score)
    }

    @Test fun `cancelling keep looking brings the answer back`() = scope.runTest {
        val vm = started()
        val was = vm.done()
        vm.keepLooking()
        vm.cancel()
        advanceUntilIdle()
        assertEquals(was, vm.ui.value)
    }

    @Test fun `an error says so and trying again works`() = scope.runTest {
        fake.improves = { error("no") }
        val vm = started()
        assertTrue(vm.ui.value is BuilderUi.Failed)
        fake.improves = { BuilderSamples.result }
        vm.keepLooking()
        advanceUntilIdle()
        assertEquals(3, vm.done().ticked.size)
    }

    @Test fun `not for me takes it out and the next one takes its place`() = scope.runTest {
        fake.improves = { BuilderSamples.result.copy(request = it, choice = BuilderSamples.choice) }
        val vm = started()
        vm.notForMe("swampert", NotForMe.DISLIKE)
        assertEquals("at once", "corviknight", vm.done().choice!!.best!!.speciesId)
        assertTrue(vm.done().choosing)
        assertEquals("the change that brings it in is off", setOf(1, 2), vm.done().ticked)
        advanceUntilIdle()
        assertTrue("choose 5" in fake.calls)
        assertEquals("corviknight", vm.done().choice!!.best!!.speciesId)
        assertFalse(vm.done().choosing)
        assertEquals(listOf("swampert"), disliked)
        vm.notForMe("corviknight", NotForMe.NOT_OWNED)
        advanceUntilIdle()
        assertEquals(setOf("swampert", "corviknight"), vm.done().request.exclude)
        assertTrue("only owned ones from now on", vm.done().request.ownedOnly)
        assertEquals("only a dislike is kept", listOf("swampert"), disliked)
    }

    @Test fun `my own Pokémon gets a verdict and better fits lead to the choice`() = scope.runTest {
        val vm = started()
        vm.own("sylveon")
        assertNull(vm.done().own!!.verdict)
        advanceUntilIdle()
        assertEquals("sylveon", vm.done().own!!.verdict!!.speciesId)
        vm.closeOwn(better = true)
        advanceUntilIdle()
        assertNull(vm.done().own)
        assertNotNull(vm.done().choice)
    }

    @Test fun `after the end of the process the same question comes back with its ticks`() = scope.runTest {
        val saved = SavedStateHandle()
        val first = vm(saved)
        val asked = request.copy(problem = BuilderProblem.LostMatch(listOf(BuilderProblem.Foe("tyranitar", BuilderSamples.kingambit))), exclude = setOf("milotic"), main = "pinsir")
        first.start(asked)
        advanceUntilIdle()
        first.tick(1)
        val second = vm(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        advanceUntilIdle()
        assertEquals(asked, second.done().request)
        assertEquals(setOf(0, 2), second.done().ticked)
        assertNotNull(second.done().score)
    }

    @Test fun `an empty place gets the choice for that place and nothing else`() = scope.runTest {
        val five = BuilderSamples.put(2, TeamSlot())
        val saved = SavedStateHandle()
        val vm = vm(saved)
        vm.start(request.copy(slots = five), place = 2)
        advanceUntilIdle()
        assertEquals(listOf("check", "choose 2", "score"), fake.calls)
        assertEquals(2, vm.done().place)
        assertEquals("swampert", vm.done().choice!!.best!!.speciesId)
        assertTrue("nothing to tick", vm.done().rows.isEmpty())
        vm.keepLooking()
        advanceUntilIdle()
        assertEquals("still that place", 2, vm.done().place)
        val again = vm(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        advanceUntilIdle()
        assertEquals("and after the end of the process", 2, again.done().place)
        // Filled in the meantime: the question for that place is gone.
        vm.again(team)
        advanceUntilIdle()
        assertNull(vm.done().place)
    }

    @Test fun `a cancelled question about one place or one Pokémon leaves no pop-up`() = scope.runTest {
        val vm = vm()
        vm.start(request.copy(slots = BuilderSamples.put(2, TeamSlot())), place = 2)
        vm.cancel()
        assertEquals(BuilderUi.Ask(), vm.ui.value)
        vm.start(request.copy(task = BuilderTask.TUNE, onlySlot = 1))
        vm.cancel()
        assertEquals(BuilderUi.Ask(), vm.ui.value)
    }

    @Test fun `closing forgets the answer for good`() = scope.runTest {
        val saved = SavedStateHandle()
        val vm = vm(saved)
        vm.start(request)
        advanceUntilIdle()
        vm.close()
        assertEquals(BuilderUi.Ask(), vm.ui.value)
        assertTrue(vm(saved).ui.value is BuilderUi.Ask)
    }

    @Test fun `every kind of problem survives saving`() {
        listOf(null, BuilderProblem.Foe("tyranitar"), BuilderProblem.Type("Rock"), BuilderProblem.Style(BuilderStyle.TRICK_ROOM), BuilderProblem.LostMatch(emptyList())).forEach {
            val r = request.copy(problem = it, foes = setOf("garchomp"), ownedOnly = true, onlySlot = 2, release = setOf(1))
            assertEquals(r, requestFromJson(r.toJson()))
        }
        assertNull(requestFromJson("{\"task\":\"GONE\"}"))
    }

    @Test fun `lock words name what is locked`() {
        val s = BuilderSamples.garchomp
        assertEquals("Nothing locked", lockWords(s))
        assertEquals("Pokémon", lockWords(withLock(s, LockPart.POKEMON, true)))
        assertEquals("Item, 2 moves", lockWords(withLock(withLock(withLock(s, LockPart.ITEM, true), LockPart.MOVE1, true), LockPart.MOVE3, true)))
        assertEquals("Whole set", lockWords(lockWhole(s, true)))
        assertEquals("freeing the Pokémon frees all of it", s, withLock(lockWhole(s, true), LockPart.POKEMON, false))
    }
}
