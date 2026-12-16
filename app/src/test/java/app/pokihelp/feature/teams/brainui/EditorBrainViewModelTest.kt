package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.teamOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class EditorBrainViewModelTest {
    private val data = RealData.data
    private val stub = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private fun team(vararg ids: String) = teamOf(*ids.map { TeamSlot(speciesId = it) }.toTypedArray()).slots

    /** Counts score runs; [stuck] makes fillGaps spin (calling checkCancel) for teams whose first member is "garchomp". */
    private class Fake(private val real: TeamBrain) : TeamBrain by real {
        val scores = AtomicInteger()
        val cancelled = AtomicBoolean(false)
        val staleRunStarted = java.util.concurrent.CountDownLatch(1)
        var failScore = false
        override fun score(slots: List<TeamSlot>): TeamScore {
            scores.incrementAndGet()
            if (failScore) error("engine bug")
            return real.score(slots)
        }
        override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill {
            if (slots[0].speciesId == "garchomp") {
                staleRunStarted.countDown()
                try { while (true) { checkCancel(); Thread.sleep(5) } } catch (e: CancellationException) { cancelled.set(true); throw e }
            }
            return real.fillGaps(slots, role, limit, checkCancel)
        }
    }

    @Test fun aBurstOfEditsIsOneRun() = runBlocking {
        val fake = Fake(stub)
        val vm = EditorBrainViewModel(flowOf(fake), debounceMs = 100)
        val ready = async(Dispatchers.Default) { withTimeout(5_000) { vm.overview.first { it is Load.Ready && it.value.score.filled == 3 } } }
        vm.setSlots(team("incineroar"))
        vm.setSlots(team("incineroar", "garchomp"))
        vm.setSlots(team("incineroar", "garchomp", "whimsicott"))
        ready.await()
        delay(300) // nothing else is queued
        assertEquals(1, fake.scores.get())
    }

    @Test fun aNewerTeamCancelsTheStaleRun() = runBlocking {
        val fake = Fake(stub)
        // Brain work on its own threads, as in the app (the editor collects on Main): mapLatest starts each run undispatched.
        val brainThreads = Executors.newFixedThreadPool(2).asCoroutineDispatcher()
        val vm = EditorBrainViewModel(flowOf(fake), debounceMs = 10, dispatcher = brainThreads)
        val gaps = vm.gaps()
        val result = async(Dispatchers.Default) { withTimeout(5_000) { gaps.first { it is Load.Ready } } }
        vm.setSlots(team("garchomp")) // spins until cancelled
        // Wait for the stale run to really start (a fixed delay raced on busy machines), then replace it.
        withContext(Dispatchers.IO) { assertTrue(fake.staleRunStarted.await(5, java.util.concurrent.TimeUnit.SECONDS)) }
        vm.setSlots(team("incineroar"))
        val ready = result.await() as Load.Ready
        assertTrue(fake.cancelled.get())
        assertTrue(ready.value.notOwned.none { it.candidate.speciesId == "incineroar" })
        brainThreads.close()
    }

    @Test fun aBrainErrorIsUnavailableNotACrash() = runBlocking {
        val fake = Fake(stub).apply { failScore = true }
        val vm = EditorBrainViewModel(flowOf(fake), debounceMs = 0, dispatcher = Dispatchers.Unconfined)
        vm.setSlots(team("incineroar"))
        assertEquals(Load.Failed, withTimeout(5_000) { vm.overview.first { it != Load.Loading } })
    }

    @Test fun tipsAndItemsComeFromTheBrain() = runBlocking {
        val vm = EditorBrainViewModel(flowOf(stub), debounceMs = 0, dispatcher = Dispatchers.Unconfined)
        val slots = team("incineroar", "garchomp")
        vm.setSlots(slots)
        val tips = withTimeout(5_000) { vm.tips(1).first { it is Load.Ready } } as Load.Ready
        assertEquals(stub.buildFor(slots, 1), tips.value)
        val items = withTimeout(5_000) { vm.items(1).first { it is Load.Ready } } as Load.Ready
        assertEquals(stub.itemsFor(slots, 1), items.value)
        vm.say("Added Fake Out to Incineroar")
        assertEquals("Added Fake Out to Incineroar", vm.message.value)
    }
}
