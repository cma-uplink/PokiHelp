package app.pokihelp.feature.builder

import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.FinishedTeams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The finishing of teams lives in the app, not in its page: it goes on when the page is left, and a message says when it is done. */
class BuildSearchTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val search = BuildSearch(scope)
    private val teams = FinishedTeams(emptyList(), "None")
    private val go = CompletableDeferred<FinishedTeams>()

    @After fun tearDown() = scope.cancel()

    private fun start(main: String?, answer: CompletableDeferred<FinishedTeams> = go) =
        search.start(BuildUi(main)) { on -> on(BuilderProgress(0.5f)); answer.await() }
    private suspend fun message() = withTimeoutOrNull(100) { search.ended.first() }

    @Test fun itGoesOnAfterItsPageIsLeftAndSaysWhenItIsReady() = runBlocking {
        search.shown("pinsir", true)
        start("pinsir")
        assertEquals(0.5f, search.run.value?.progress?.share)
        search.shown("pinsir", false); search.left("pinsir")
        go.complete(teams)
        assertEquals(BuildEnded("pinsir", false), withTimeout(5_000) { search.ended.first() })
        assertSame("the next visit finds the teams", teams, search.run.value?.finished)
        // Seen, and the page is left again: they have done their work.
        search.shown("pinsir", true); search.shown("pinsir", false); search.left("pinsir")
        assertNull(search.run.value)
    }

    @Test fun nothingIsSaidWhileThePageIsOnScreen() = runBlocking {
        search.shown(null, true)
        start(null)
        go.complete(teams)
        assertNotNull(search.run.value?.finished)
        assertNull(message())
    }

    @Test fun onlyOneRuns() = runBlocking {
        start("pinsir")
        val other = CompletableDeferred<FinishedTeams>()
        start("garchomp", other)
        go.complete(teams)
        assertEquals("garchomp", search.run.value?.from?.main)
        assertNull("the first one was stopped", message())
        other.complete(teams)
        assertEquals("garchomp", message()?.main)
    }

    @Test fun stopSaysNothing() = runBlocking {
        start("pinsir")
        search.stop()
        go.complete(teams)
        assertNull(search.run.value)
        assertNull(message())
    }

    @Test fun anErrorIsToldToo() = runBlocking {
        start(null)
        go.completeExceptionally(IllegalStateException("made up"))
        assertEquals(BuildEnded(null, true), message())
        assertNull(search.run.value?.finished)
    }

    @Test fun theMessageNamesWhatWasBuilt() {
        val name = { _: String -> "Mega Pinsir" }
        assertEquals("The team around Mega Pinsir is ready", buildEndedText(BuildEnded("pinsirmega", false), name))
        assertEquals("Your team is ready", buildEndedText(BuildEnded(null, false), name))
        assertEquals("The team around Mega Pinsir couldn't be built", buildEndedText(BuildEnded("pinsirmega", true), name))
    }
}
