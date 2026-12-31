package app.pokihelp.feature.firstrun

import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.DefaultTeamBuilder
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.feature.builder.BuildEngine
import app.pokihelp.releaseMain
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FirstTeamTest {
    private val brain get() = MetaBrainFixture.brain
    private val six by lazy { MetaBrainFixture.usualTeam("garchomp", "incineroar", "rillaboom", "gholdengo", "whimsicott", "milotic") }
    private val team by lazy { FinishedTeam(six, brain.score(six), "Tailwind: start with Whimsicott and Incineroar", beats = listOf("Has an answer to 12", "Garchomp beats the most: 9"), risks = listOf("Farigiraf: nobody beats it one against one", "More")) }

    /** Only the finishing is asked for; everything else is the real builder. */
    private inner class Fake : TeamBuilder by DefaultTeamBuilder(MetaBrainFixture.brain) {
        val asked = java.util.concurrent.CopyOnWriteArrayList<BuilderRequest>()
        @Volatile var hold: CountDownLatch? = null
        @Volatile var answer: () -> FinishedTeams = { FinishedTeams(listOf(team)) }
        override fun finish(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): FinishedTeams {
            asked += request
            onProgress(BuilderProgress(0.5f, "Trying"))
            while (hold?.await(5, TimeUnit.MILLISECONDS) == false) cancel()
            return answer()
        }
    }

    private val fake = Fake()
    private val engines by lazy { MutableStateFlow(BuildEngine(brain.data, fake)) }
    private val store = TeamsStore(MemoryPrefsStore())
    private val vm by lazy { FirstTeamViewModel(engines, store, settleMs = 0, newId = { "new" }) }

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { fake.hold?.countDown(); vm.viewModelScope.cancel(); Thread.sleep(50); releaseMain() }

    private suspend fun end() = withTimeout(20_000) { vm.ui.first { it is FirstTeamUi.Found || it == FirstTeamUi.Failed } }

    @Test fun thePickIsKeptOnTheTeamAndTheTeamIsSavedOnce() = runBlocking {
        vm.look("pinsirmega", "DOUBLES")
        assertEquals(team, (end() as FirstTeamUi.Found).team)
        val first = fake.asked.single().slots.first()
        assertEquals("a Mega comes with its stone", "pinsir" to "pinsirite", first.speciesId to first.item)
        assertTrue(first.locks.pokemon)
        val opened = ArrayList<String>()
        vm.keep { opened += it }
        withTimeout(20_000) { store.teams.first { it.teams.isNotEmpty() } }
        vm.keep { opened += it } // a second tap
        Thread.sleep(100)
        assertEquals(listOf("new"), opened)
        assertEquals(listOf("Built around Mega Pinsir" to "pinsir"), store.teams.first().teams.map { it.name to it.main })
    }

    @Test fun anotherPokemonOrFormatStartsAnewAndTheSameOneDoesNot() = runBlocking {
        fake.hold = CountDownLatch(1)
        vm.look("garchomp", "DOUBLES")
        withTimeout(20_000) { while (fake.asked.isEmpty()) kotlinx.coroutines.delay(5) }
        vm.look("garchomp", "DOUBLES")
        vm.look("milotic", "DOUBLES")
        fake.hold?.countDown()
        end()
        assertEquals(listOf("garchomp", "milotic"), fake.asked.map { it.main })
        vm.look("milotic", "SINGLES")
        end()
        assertEquals(3, fake.asked.size)
        vm.look(null)
        assertEquals(FirstTeamUi.None, vm.ui.value)
    }

    @Test fun anErrorOrNoTeamSaysSoAndCanBeTriedAgain() = runBlocking {
        fake.answer = { error("made up") }
        vm.look("garchomp")
        assertEquals(FirstTeamUi.Failed, end())
        fake.answer = { FinishedTeams(emptyList()) }
        vm.retry()
        assertEquals(FirstTeamUi.Failed, end())
        fake.answer = { FinishedTeams(listOf(team)) }
        vm.retry()
        assertTrue(end() is FirstTeamUi.Found)
        vm.look("nosuchmon")
        assertEquals(FirstTeamUi.Failed, end())
    }

    /** Newer ranks: the same six again, never another team under the reader's eyes. */
    @Test fun newerDataGradesTheSameSixAgain() = runBlocking {
        vm.look("garchomp")
        end()
        val newer = Fake().apply { answer = { FinishedTeams(listOf(team.copy(plays = "Newer"))) } }
        engines.value = BuildEngine(brain.data, newer)
        withTimeout(20_000) { vm.ui.first { (it as? FirstTeamUi.Found)?.team?.plays == "Newer" } }
        assertEquals(six, newer.asked.single().slots)
        assertEquals(1, fake.asked.size)
    }

    @Test fun threeLinesSayHowToPlayIt() {
        assertEquals(
            listOf("How it plays" to team.plays, "Good at" to "Has an answer to 12", "Watch out for" to "Farigiraf: nobody beats it one against one"), howToPlay(team),
        )
        assertEquals(listOf("How it plays" to "Fast"), howToPlay(FinishedTeam(emptyList<TeamSlot>(), team.score, "Fast")))
    }

    @Test fun theWellKnownOnesCanAllBePlayed() {
        val ids = wellKnown(brain.data)
        assertEquals(WELL_KNOWN_SHOWN, ids.size)
        assertTrue(ids.all { it in brain.data.speciesById })
    }
}
