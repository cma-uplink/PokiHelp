package app.pokihelp.feature.settings

import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DataCheckControllerTest {
    /** The phone bug: a check that never answers left the button on "Checking…". It ends Failed after 20 s. */
    @Test fun aCheckThatNeverReturnsEndsFailedAfterTheTimeout() = runTest {
        val c = DataCheckController(backgroundScope, check = { awaitCancellation() })
        c.check()
        runCurrent()
        assertEquals(DataCheckState.Checking, c.state.value)
        advanceTimeBy(DATA_CHECK_TIMEOUT_MS - 1)
        assertEquals(DataCheckState.Checking, c.state.value)
        advanceTimeBy(2)
        assertEquals(DataCheckState.Failed, c.state.value)
    }

    /** OkHttp's blocking call ignores coroutine cancellation; the row must not wait for it either. */
    @Test fun aCheckThatIgnoresCancellationStillEndsFailed() = runTest {
        val never = CompletableDeferred<UpdateResult>()
        val c = DataCheckController(backgroundScope, check = { withContext(NonCancellable) { never.await() } })
        c.check()
        advanceTimeBy(DATA_CHECK_TIMEOUT_MS + 1)
        assertEquals(DataCheckState.Failed, c.state.value)
        never.complete(UpdateResult.UPDATED) // a late answer still shows: the newer result wins over Failed
        runCurrent()
        assertEquals(DataCheckState.Updated, c.state.value)
    }

    @Test fun aLateAnswerNeverOverwritesANewerCheck() = runTest {
        val first = CompletableDeferred<UpdateResult>()
        var calls = 0
        val c = DataCheckController(backgroundScope, check = {
            if (calls++ == 0) withContext(NonCancellable) { first.await() } else UpdateResult.FAILED
        })
        c.check()
        advanceTimeBy(DATA_CHECK_TIMEOUT_MS + 1)
        assertEquals(DataCheckState.Failed, c.state.value)
        c.check() // Retry, which fails on its own
        runCurrent()
        assertEquals(DataCheckState.Failed, c.state.value)
        first.complete(UpdateResult.UPDATED) // the first check's late answer: older than the Retry's
        runCurrent()
        assertEquals(DataCheckState.Failed, c.state.value)
    }

    /** The timeout cancels the check itself, so the real fetch (OkHttpFetcher) ends and frees the data lock for Retry. */
    @Test fun theTimeoutCancelsTheCheck() = runTest {
        var cancelled = false
        val c = DataCheckController(backgroundScope, check = {
            try { awaitCancellation() } finally { cancelled = true }
        })
        c.check()
        advanceTimeBy(DATA_CHECK_TIMEOUT_MS + 1)
        assertTrue(cancelled)
    }

    @Test fun anErrorThatIsNotAnExceptionIsFailedToo() = runTest {
        val c = DataCheckController(backgroundScope, check = { throw StackOverflowError() })
        c.check()
        runCurrent()
        assertEquals(DataCheckState.Failed, c.state.value)
    }

    @Test fun everyAnswerEndsInOneOfThreeStates() = runTest {
        for ((result, state) in listOf(
            UpdateResult.UPDATED to DataCheckState.Updated, UpdateResult.UP_TO_DATE to DataCheckState.UpToDate,
            UpdateResult.SKIPPED_RECENT to DataCheckState.UpToDate, UpdateResult.FAILED to DataCheckState.Failed,
        )) {
            val c = DataCheckController(backgroundScope, check = { delay(500); result })
            c.check()
            advanceTimeBy(501)
            assertEquals(result.name, state, c.state.value)
        }
    }

    @Test fun anErrorIsFailedNotACrash() = runTest {
        val c = DataCheckController(backgroundScope, check = { error("boom") })
        c.check()
        runCurrent()
        assertEquals(DataCheckState.Failed, c.state.value)
    }

    @Test fun retryAsksAgainAndATapWhileCheckingDoesNot() = runTest {
        var calls = 0
        var answer = UpdateResult.FAILED
        val c = DataCheckController(backgroundScope, check = { calls++; delay(1_000); answer })
        c.check()
        c.check() // second tap while checking
        advanceTimeBy(1_001)
        assertEquals(1, calls)
        assertEquals(DataCheckState.Failed, c.state.value)
        answer = UpdateResult.UP_TO_DATE
        c.check() // Retry
        advanceTimeBy(1_001)
        assertEquals(2, calls)
        assertEquals(DataCheckState.UpToDate, c.state.value)
    }
}
