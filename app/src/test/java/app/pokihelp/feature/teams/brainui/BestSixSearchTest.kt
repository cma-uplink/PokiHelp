package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch

/** The search lives in the app, not in its page (owner's answer 8). */
@OptIn(ExperimentalCoroutinesApi::class)
class BestSixSearchTest {
    private val data = RealData.data
    private val stub = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    private val go = CountDownLatch(1)

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { go.countDown(); scope.cancel(); Thread.sleep(50); releaseMain() }

    /** Waits half way until [go]. */
    private val slow = object : TeamBrain by stub {
        override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
            onProgress(0.5f)
            while (go.count > 0) { checkCancel(); Thread.sleep(5) }
            return stub.bestSix(options, checkCancel, onProgress)
        }
    }

    private fun search(brain: TeamBrain = slow) = BestSixSearch(scope) { around, s, onStart, onEnd ->
        BestSixSession(s, flowOf(brain), flowOf(CollectionState(emptyList())), TeamsStore(MemoryPrefsStore()), initialAnchor = around, onStart = onStart, onEnd = onEnd)
    }
    private suspend fun half(s: BestSixSession) = withTimeout(5_000) { s.state.first { it == BestSixState.Running(0.5f) } }

    @Test fun aSearchGoesOnAfterItsPageIsLeftAndSaysWhenItIsReady() = runBlocking {
        val search = search()
        val (s, isNew) = search.acquire(null)
        assertTrue(isNew)
        search.shown(null, true)
        s.build()
        half(s)
        search.shown(null, false)
        search.release(null)
        go.countDown()
        val ended = withTimeout(5_000) { search.ended.first() }
        assertEquals(BestSixEnded(null, null, false), ended)
        // The next visit finds the result, and leaving after it was seen forgets the session.
        val (again, fresh) = search.acquire(null)
        assertSame(s, again)
        assertEquals(false, fresh)
        assertTrue(again.state.value is BestSixState.Done)
        search.shown(null, true); search.shown(null, false); search.release(null)
        assertNotSame(s, search.acquire(null).first)
    }

    @Test fun nothingIsSaidWhileThePageIsOnScreen() = runBlocking {
        val search = search()
        val s = search.acquire(null).first
        search.shown(null, true)
        s.build()
        go.countDown()
        withTimeout(5_000) { s.state.first { it is BestSixState.Done } }
        assertNull(withTimeoutOrNull(200) { search.ended.first() })
    }

    @Test fun onlyOneSearchRuns() = runBlocking {
        val search = search()
        val first = search.acquire(null).first
        val other = search.acquire("garchomp").first
        first.build()
        half(first)
        other.build()
        assertEquals(BestSixState.Idle, first.state.value)
        half(other)
        assertTrue(other.state.value is BestSixState.Running)
    }

    @Test fun cancelKeepsEveryChoice() = runBlocking {
        val s = search().acquire(null).first
        s.toggleMustHave("pelipper"); s.toggleLeaveOut("incineroar"); s.setOwnedOnly(false)
        s.build()
        half(s)
        s.cancel()
        assertEquals(BestSixState.Idle, s.state.value)
        assertEquals(listOf("pelipper"), s.mustHave.value)
        assertEquals(listOf("incineroar"), s.leaveOut.value)
        assertEquals(false, s.ownedOnly.value)
    }

    @Test fun theChoicesSurviveTheEndOfTheProcess() = runBlocking {
        val saved = SavedStateHandle()
        val before = BestSixViewModel(search(), null, saved)
        before.session.toggleMustHave("pelipper")
        before.session.setSkipTop(true)
        withTimeout(5_000) { before.session.choices.first { it.skipTop } }
        before.viewModelScope.cancel()
        val after = BestSixViewModel(search(), null, saved) // another process: another search
        assertEquals(listOf("pelipper"), after.session.mustHave.value)
        assertEquals(true, after.session.skipTop.value)
        after.viewModelScope.cancel()
    }

    @Test fun theMessageNamesWhatWasBuilt() {
        val name = { id: String -> data.speciesById.getValue(id).name }
        assertEquals("Best 6 is ready", bestSixEndedText(BestSixEnded(null, null, false), name))
        assertEquals("The team around Garchomp is ready", bestSixEndedText(BestSixEnded("garchomp", "garchomp", false), name))
        assertEquals("Best 6 couldn't be built", bestSixEndedText(BestSixEnded(null, null, true), name))
    }
}
