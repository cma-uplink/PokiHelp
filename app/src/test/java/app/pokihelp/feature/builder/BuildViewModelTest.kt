package app.pokihelp.feature.builder

import app.pokihelp.core.domain.builder.BuilderTask
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderCheck
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.HelpKind
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.StepView
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Building around a Pokémon as the page drives it, over a quick made-up builder: the steps, the draft, and answers that come too late. */
@OptIn(ExperimentalCoroutinesApi::class)
class BuildViewModelTest {
    private val data get() = MetaBrainFixture.brain.data
    private val score by lazy { MetaBrainFixture.brain.score(MetaBrainFixture.usualTeam("incineroar")) }

    /** Answers at once; [hold] keeps a step or a finish waiting until it is released or stopped. */
    private inner class Fake : TeamBuilder {
        val asked = java.util.concurrent.CopyOnWriteArrayList<Pair<BuildStep, BuilderRequest>>() // read while the page works ahead
        val finished = java.util.Collections.synchronizedList(ArrayList<BuilderRequest>())
        @Volatile var hold: CountDownLatch? = null
        @Volatile var fail = false
        private fun wait(cancel: () -> Unit) { while (hold?.await(5, TimeUnit.MILLISECONDS) == false) cancel(); if (fail) error("made up") }
        private fun choice(r: BuilderRequest): BuilderChoice {
            val at = r.slots.indexOfFirst { it.speciesId == null }
            val picks = PARTNERS.filter { id -> id !in r.exclude && r.slots.none { it.speciesId == id } }.map { id ->
                val s = MetaBrainFixture.usualTeam(id).single()
                BuilderPick(id, at, s, HelpKind.SAFE, listOf(Reason("x", "Good")), emptyList(), 1.0, r.slots.toMutableList().also { it[at] = s })
            }
            return BuilderChoice("Who?", picks.firstOrNull(), picks.drop(1))
        }
        override var ownedIds = emptySet<String>()
        override fun step(request: BuilderRequest, step: BuildStep, cancel: () -> Unit): StepView {
            synchronized(asked) { asked += step to request }
            wait(cancel)
            val full = request.slots.none { it.speciesId == null }
            return StepView(step, request.slots, listOf(Reason("n", "${request.slots.count { it.speciesId != null }} chosen")), choices = if (step == BuildStep.HELP && !full) listOf(choice(request)) else emptyList())
        }
        override fun finish(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): FinishedTeams {
            finished += request
            onProgress(BuilderProgress(0.5f, "Trying")); wait(cancel)
            val ids = PARTNERS.filter { id -> request.slots.none { it.speciesId == id } }.iterator()
            val six = request.slots.map { if (it.speciesId != null) it else MetaBrainFixture.usualTeam(ids.next()).single() }
            return FinishedTeams(listOf(FinishedTeam(six, score, "Fast"), FinishedTeam(six.reversed(), score, "Slow", "Slower")), "Only two")
        }
        override fun scoreOf(slots: List<TeamSlot>, changes: List<Change>, cancel: () -> Unit): TeamScore = score
        override fun ownChoice(request: BuilderRequest, speciesId: String, place: Int?, cancel: () -> Unit): OwnVerdict {
            val at = request.slots.indexOfFirst { it.speciesId == null }
            return OwnVerdict(speciesId, OwnFit.RISKY, emptyList(), listOf(Reason("c", "Slow")), at, request.slots.toMutableList().also { it[at] = MetaBrainFixture.usualTeam(speciesId).single() }, -1.0)
        }
        override fun choose(request: BuilderRequest, place: Int?, cancel: () -> Unit) = choice(request)
        override fun check(request: BuilderRequest) = BuilderCheck()
        override fun improve(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): BuilderResult = error("not here")
    }

    private val fake = Fake()
    private val engines by lazy { MutableStateFlow(BuildEngine(data, fake)) }
    private var kept: String? = null
    private val drafts by lazy { BuildDrafts({ decodeBuildDraft(kept, null, data) }) { d -> kept = d?.let(::encodeBuildDraft) } }
    private val store = TeamsStore(MemoryPrefsStore())
    private val made = mutableListOf<BuildViewModel>()
    private val scopes = mutableListOf<CoroutineScope>()
    private fun newSearch() = BuildSearch(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined).also { scopes += it })
    private var search = newSearch()
    private val disliked = ArrayList<Pair<String, Set<String>>>()

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { fake.hold?.countDown(); made.forEach { it.viewModelScope.cancel() }; scopes.forEach { it.cancel() }; Thread.sleep(50); releaseMain() }

    private fun vm(around: String? = null, saved: SavedStateHandle? = null) = BuildViewModel(engines, store, around, newId = { "new" }, drafts = drafts, saved = saved, search = search, onDislike = { id, s -> disliked += id to s }).also { made += it }
    private suspend fun BuildViewModel.ready() = withTimeout(20_000) { ui.first { !it.loading && it.progress == null && it.main != null && (it.view != null || it.trouble != null) } }
    private suspend fun BuildViewModel.at(step: BuildStep): BuildUi { ready(); while (ui.value.step != step) { next(); ready() }; return ui.value }

    @Test fun theMainPokemonComesWithItsStoneAndStays() = runBlocking {
        val vm = vm("pinsirmega")
        val s = vm.ready().slots[0]
        assertEquals("pinsir" to "pinsirite", s.speciesId to s.item)
        assertTrue(s.locks.pokemon)
        assertEquals("pinsir", fake.asked.last().second.main)
        vm.remove(0)
        assertEquals("pinsir", vm.ready().slots[0].speciesId)
    }

    @Test fun everyStepCanBeSkippedLeftAndFinished() = runBlocking {
        for (step in BuildStep.entries) {
            val vm = vm("pinsirmega").also { it.startOver(); it.setMain("pinsirmega") }
            assertEquals(step, vm.at(step).step)
            assertTrue("Finish it for me on $step", buildBar(vm.ui.value).any { it.label == BUILD_FINISH && it.blocked == null })
            vm.finish()
            val done = withTimeout(20_000) { vm.ui.first { it.finished != null } }
            assertEquals(2, done.finished!!.teams.size)
            assertEquals("pinsir", done.result!![0].speciesId)
            assertTrue(vm.back())
            assertEquals("back on the same step", step, vm.ready().step)
            assertEquals("what was chosen is all there is", 1, vm.ui.value.filled)
        }
    }

    @Test fun backGoesStepByStepAndLeavesFromTheFirst() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.STOPS)
        assertTrue(vm.back()); assertEquals(BuildStep.SPEED, vm.ready().step)
        assertTrue(vm.back()); assertFalse(vm.back())
        vm.goTo(BuildStep.STOPS); assertEquals(BuildStep.STOPS, vm.ready().step)
        vm.goTo(BuildStep.GAPS); assertEquals("not reached yet", BuildStep.STOPS, vm.ready().step)
    }

    @Test fun aPickChangesWhatTheStepSays() = runBlocking {
        val vm = vm("pinsirmega")
        val before = vm.at(BuildStep.HELP)
        assertEquals("1 chosen", before.view!!.lines[0].text)
        assertEquals(BUILD_SKIP, buildBar(before).last().label)
        val pick = before.view.choices[0].best!!
        vm.add(pick)
        val after = vm.ready()
        assertEquals("2 chosen", after.view!!.lines[0].text)
        assertEquals(pick.set, after.slots[1])
        assertEquals(BUILD_NEXT, buildBar(after).last().label)
        assertFalse(after.view.choices[0].best!!.speciesId == pick.speciesId)
        vm.add(pick)
        assertEquals("nobody twice", 2, vm.ready().filled)
        vm.remove(1)
        assertEquals("1 chosen", vm.ready().view!!.lines[0].text)
        // Not for me: the next one takes its place, and it stays away for the finishing too.
        vm.notForMe(pick, NotForMe.WRONG_STYLE)
        assertFalse(vm.ready().view!!.choices[0].best!!.speciesId == pick.speciesId)
        assertEquals(setOf(pick.speciesId), fake.asked.last().second.exclude)
    }

    @Test fun theSpeedPlanGoesIntoEveryLaterRequest() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.SPEED)
        vm.setStyle(BuilderStyle.TAILWIND)
        vm.at(BuildStep.SUPPORT)
        assertEquals(BuilderStyle.TAILWIND, fake.asked.last().second.style)
    }

    @Test fun ownChoiceIsJudgedAndCanBeAddedAnyway() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.HELP)
        vm.own("garchomp")
        assertEquals(OwnFit.RISKY, withTimeout(30_000) { vm.ui.first { it.own?.verdict != null } }.own!!.verdict!!.fit)
        vm.addOwn()
        val s = vm.ready().slots[1]
        assertEquals("garchomp", s.speciesId)
        assertTrue("the player's own choice is kept", s.locks.pokemon)
        assertNull(vm.ui.value.own)
    }

    @Test fun leavingAndTheEndOfTheProcessTakeNothingAway() = runBlocking {
        val saved = SavedStateHandle()
        val vm = vm("pinsirmega", saved)
        val pick = vm.at(BuildStep.HELP).view!!.choices[0].best!!
        vm.add(pick); vm.setStyle(BuilderStyle.TAILWIND)
        val before = vm.ready()
        for (again in listOf(vm(), vm("pinsirmega"), vm("pinsirmega", SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })))) {
            val now = again.ready()
            assertEquals(before.slots, now.slots)
            assertEquals(BuildStep.HELP to BuilderStyle.TAILWIND, now.step to now.style)
        }
        // Another Pokémon starts its own; the draft goes only when something is chosen there.
        assertEquals(BuildStep.SET, vm("cameruptmega").ready().step)
        assertEquals("pinsirmega", decodeBuildDraft(kept, null, data)?.main)
    }

    @Test fun anAnswerForAnOlderTeamIsNotShown() = runBlocking {
        val vm = vm("pinsirmega")
        val choices = vm.at(BuildStep.HELP).view!!.choices[0]
        val gate = CountDownLatch(1)
        fake.hold = gate
        vm.add(choices.best!!)
        vm.add(choices.alsoGood.first()) // before the first answer is there
        gate.countDown(); fake.hold = null
        val now = vm.ready()
        assertEquals(3, now.filled)
        assertEquals("3 chosen", now.view!!.lines[0].text)
    }

    @Test fun newGameDataStopsTheFinishingAndKeepsTheTeam() = runBlocking {
        val vm = vm("pinsirmega")
        vm.add(vm.at(BuildStep.HELP).view!!.choices[0].best!!)
        val before = vm.ready().slots
        val gate = CountDownLatch(1)
        fake.hold = gate
        vm.finish()
        withTimeout(30_000) { vm.ui.first { it.progress?.share == 0.5f } }
        engines.value = BuildEngine(data, fake)
        gate.countDown(); fake.hold = null
        val now = vm.ready()
        assertNull("the teams of the old data are not shown", now.finished)
        assertEquals(before, now.slots)
    }

    @Test fun stopKeepsWhatWasChosen() = runBlocking {
        val vm = vm("pinsirmega")
        val before = vm.at(BuildStep.HELP)
        fake.hold = CountDownLatch(1)
        vm.finish()
        assertEquals(listOf(BUILD_STOP), buildBar(vm.ui.value).map { it.label })
        vm.cancel()
        fake.hold!!.countDown(); fake.hold = null
        val now = vm.ready()
        assertNull(now.finished)
        assertEquals(before.slots to before.step, now.slots to now.step)
    }

    @Test fun anErrorSaysSoAndTryAgainGoesOn() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.HELP)
        fake.fail = true
        vm.finish()
        assertEquals(BuildTrouble.FINISH, withTimeout(30_000) { vm.ui.first { it.trouble != null } }.trouble)
        fake.fail = false
        vm.retry()
        assertNotNull(withTimeout(30_000) { vm.ui.first { it.finished != null } })
    }

    @Test fun whatIsEditedByHandIsLocked() = runBlocking {
        val vm = vm("pinsirmega")
        val s = vm.ready().slots
        vm.setsEdited(listOf(s[0].copy(nature = Nature.JOLLY, moves = listOf("thrash", "quickattack", null, null))) + s.drop(1))
        val now = vm.ready().slots[0]
        assertEquals(setOf(0, 1), now.keep)
        assertTrue(now.locks.nature && now.locks.pokemon)
        assertFalse(now.locks.ability || now.locks.points || now.locks.item)
        vm.keepMove(1); vm.keepPart(LockPart.NATURE)
        assertEquals(setOf(0), vm.ready().slots[0].keep)
        assertFalse(vm.ui.value.slots[0].locks.nature)
    }

    @Test fun savingMarksTheMainPokemonAndForgetsTheDraft() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.HELP)
        vm.finish()
        withTimeout(30_000) { vm.ui.first { it.finished != null } }
        vm.show(1)
        val shown = vm.ui.value.result
        val opened = kotlinx.coroutines.CompletableDeferred<String>()
        vm.save { opened.complete(it) }
        withTimeout(30_000) { vm.ui.first { it.savedId != null } }
        assertEquals("new", withTimeout(30_000) { opened.await() })
        val team = store.teams.first().teams.single()
        assertEquals("pinsir", team.main)
        assertEquals(shown, team.slots)
        assertNull(kept)
        vm.show(0)
        assertNull("the other team is not saved yet", vm.ui.value.savedId)
    }

    @Test fun theLastStepScoresAFullTeam() = runBlocking {
        val vm = vm("pinsirmega")
        repeat(TEAM_SIZE - 1) { vm.at(BuildStep.HELP); vm.add(vm.ready().view!!.choices[0].best!!) }
        val end = vm.at(BuildStep.FINISH)
        assertNotNull(end.score)
        assertEquals(listOf(BUILD_AGAIN, BUILD_SAVE), buildBar(end).map { it.label })
    }

    @Test fun startOverForgetsEverything() = runBlocking {
        val vm = vm("pinsirmega")
        vm.at(BuildStep.SPEED)
        vm.startOver()
        assertNull(vm.ui.value.main)
        assertNull(kept)
        assertTrue("the question is open again", vm.ui.value.starting)
    }

    @Test fun whyItIsNotForMeCounts() = runBlocking {
        val vm = vm("pinsirmega")
        val first = vm.at(BuildStep.HELP).view!!.choices[0].best!!
        vm.notForMe(first, NotForMe.WRONG_STYLE)
        assertFalse(vm.ready().ownedOnly)
        assertTrue("only this time", vm.ui.value.disliked.isEmpty())
        val second = vm.ui.value.view!!.choices[0].best!!
        vm.notForMe(second, NotForMe.NOT_OWNED)
        assertTrue("only owned ones from now on", vm.ready().ownedOnly && fake.asked.last().second.ownedOnly)
        val third = vm.ui.value.view!!.choices[0].best!!
        vm.notForMe(third, NotForMe.DISLIKE)
        assertEquals(setOf(third.speciesId), vm.ready().disliked)
        assertEquals("kept with the draft", vm.ui.value.disliked to true, decodeBuildDraft(kept, null, data)!!.let { it.disliked to it.ownedOnly })
        assertTrue("nothing is stored before there is a team", disliked.isEmpty())
        vm.finish()
        withTimeout(30_000) { vm.ui.first { it.finished != null } }
        vm.save {}
        withTimeout(30_000) { vm.ui.first { it.savedId != null } }
        assertEquals(listOf("new" to setOf(third.speciesId)), disliked)
    }

    @Test fun theLimitsHoldAndCanBeLifted() = runBlocking {
        val vm = vm()
        withTimeout(30_000) { vm.ui.first { it.starting } }
        vm.setLimits(true, setOf("incineroar"))
        vm.setMain("pinsirmega")
        vm.at(BuildStep.HELP)
        assertEquals("set on the first page", true to setOf("incineroar"), fake.asked.last().second.let { it.ownedOnly to it.exclude })
        vm.setLimits(false, emptySet())
        vm.ready()
        assertEquals(false to emptySet<String>(), fake.asked.last().second.let { it.ownedOnly to it.exclude })
    }

    @Test fun onlyOwnedTakesOutWhatIsNotMine() = runBlocking {
        val vm = vm("pinsirmega")
        val (a, b) = PARTNERS
        vm.add(vm.at(BuildStep.HELP).view!!.choices[0].best!!)
        vm.add(vm.ready().view!!.choices[0].best!!)
        assertEquals(listOf("pinsir", a, b), vm.ready().slots.mapNotNull { it.speciesId })
        fake.ownedIds = setOf(b)
        vm.setLimits(true, emptySet())
        assertEquals("the main Pokémon stays, owned or not", listOf("pinsir", b), vm.ready().slots.mapNotNull { it.speciesId })
        assertTrue(fake.asked.last().second.ownedOnly)
    }

    @Test fun theWayOnIsWorkedOutAhead() = runBlocking {
        val vm = BuildViewModel(engines, store, "pinsirmega", search = newSearch(), workAhead = true).also { made += it }
        suspend fun settled(n: Int) = withTimeout(30_000) { while (synchronized(fake.asked) { fake.asked.size } < n) delay(5) }
        vm.ready()
        settled(2)
        assertEquals(listOf(BuildStep.SET, BuildStep.SPEED), fake.asked.map { it.first })
        vm.at(BuildStep.HELP)
        settled(6) // help, then help with the best pick added, then the next step
        assertEquals(listOf(BuildStep.HELP, BuildStep.HELP, BuildStep.SUPPORT), fake.asked.map { it.first }.takeLast(3))
        // The best pick was taken: its step stands ready, and only what comes after it is asked.
        fake.hold = CountDownLatch(1)
        val best = vm.ui.value.view!!.choices[0].best!!
        vm.add(best)
        assertEquals("opens while nothing can be worked out", listOf("pinsir", best.speciesId), vm.ready().slots.mapNotNull { it.speciesId })
        assertNotNull(vm.ui.value.view)
        fake.hold!!.countDown()
    }

    @Test fun aStepOnItsWayIsNotAskedTwice() = runBlocking {
        val vm = BuildViewModel(engines, store, "pinsirmega", search = newSearch(), workAhead = true).also { made += it }
        vm.at(BuildStep.SPEED)
        withTimeout(30_000) { while (synchronized(fake.asked) { fake.asked.none { it.first == BuildStep.STOPS } }) delay(5) }
        vm.next()
        vm.ready()
        assertEquals(1, fake.asked.count { it.first == BuildStep.STOPS })
        // Something else changed: what was worked out for the old choice is not shown.
        vm.setStyle(BuilderStyle.TAILWIND)
        vm.ready()
        assertEquals(BuilderStyle.TAILWIND, fake.asked.last { it.first == BuildStep.STOPS }.second.style)
    }

    @Test fun onlyOwnedIsRememberedForTheNextTeam() = runBlocking {
        var stored = false
        fun page(around: String?) = BuildViewModel(engines, store, around, search = newSearch(), ownedFirst = { stored }, onOwnedOnly = { stored = it }).also { made += it }
        val first = page("pinsirmega")
        assertFalse(first.ready().ownedOnly)
        first.setLimits(true, emptySet())
        first.ready()
        assertTrue("the next one starts with it", page("pinsirmega").ready().ownedOnly)
        first.startOver()
        assertTrue("so does starting over", first.ui.value.ownedOnly)
    }

    @Test fun aStrongTeamNeedsNoPokemon() = runBlocking {
        val vm = vm()
        withTimeout(30_000) { vm.ui.first { it.starting } }
        assertEquals(listOf(STRONG_TEAM), buildBar(vm.ui.value).map { it.label })
        vm.setStyle(BuilderStyle.TAILWIND)
        vm.finish()
        val done = withTimeout(30_000) { vm.ui.first { it.finished != null } }
        assertEquals(BuilderTask.BETTER to BuilderStyle.TAILWIND, fake.finished.last().let { it.task to it.style })
        assertNull(fake.finished.last().main)
        assertEquals(2, done.finished!!.teams.size)
        vm.save {}
        withTimeout(30_000) { vm.ui.first { it.savedId != null } }
        assertEquals(STRONG_TEAM_NAME to null, store.teams.first().teams.single().let { it.name to it.main })
        assertTrue("back is at the question again", vm.back())
        assertTrue(vm.ui.value.starting)
    }

    @Test fun theFinishingGoesOnWithoutThePage() = runBlocking {
        val gate = CountDownLatch(1)
        val vm = vm("pinsirmega")
        vm.at(BuildStep.HELP)
        fake.hold = gate
        vm.finish()
        withTimeout(30_000) { vm.ui.first { it.progress?.share == 0.5f } }
        assertFalse("Back leaves the page", vm.back())
        vm.viewModelScope.cancel()
        val again = vm("pinsirmega")
        assertNotNull("the next visit sees it run", withTimeout(30_000) { again.ui.first { it.progress != null } }.progress)
        gate.countDown(); fake.hold = null
        val done = withTimeout(30_000) { again.ui.first { it.finished != null } }
        assertEquals(BuildStep.HELP, done.step)
        assertEquals("pinsir", done.result!![0].speciesId)
    }

    @Test fun afterTheEndOfTheProcessItIsAskedAgain() = runBlocking {
        val saved = SavedStateHandle()
        val vm = vm("pinsirmega", saved)
        vm.at(BuildStep.HELP)
        fake.hold = CountDownLatch(1)
        vm.finish()
        withTimeout(30_000) { vm.ui.first { it.progress?.share == 0.5f } }
        vm.viewModelScope.cancel(); search.stop()
        fake.hold!!.countDown(); fake.hold = null
        search = newSearch() // another process
        val again = vm("pinsirmega", SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) }))
        assertNotNull(withTimeout(30_000) { again.ui.first { it.finished != null } })
    }

    @Test fun bothPlansOnlyWhenSuchATeamCanBeBuilt() {
        assertFalse(offered(BuilderStyle.BOTH, listOf(BuilderStyle.ANY, BuilderStyle.TAILWIND)))
        assertTrue(offered(BuilderStyle.BOTH, listOf(BuilderStyle.ANY, BuilderStyle.BOTH)))
        assertTrue("the other plans are always a choice", offered(BuilderStyle.TRICK_ROOM, listOf(BuilderStyle.ANY)))
    }

    private companion object { val PARTNERS = listOf("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit", "rillaboom", "whimsicott") }
}
