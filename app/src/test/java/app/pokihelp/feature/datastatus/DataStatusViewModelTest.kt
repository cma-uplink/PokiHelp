package app.pokihelp.feature.datastatus

import app.pokihelp.core.data.GameDataFileStatus
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.LiveCacheInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DataStatusViewModelTest {
    private lateinit var main: TestDispatcher
    private val now = 1_798_286_400_000L
    private val hour = 3_600_000L

    @Before fun setUp() { main = StandardTestDispatcher(); Dispatchers.setMain(main) }
    @After fun tearDown() = Dispatchers.resetMain()

    private class Fake(var fetchedAt: Long?, var backoff: Long?, val answer: Boolean, val clock: () -> Long) {
        var requests = 0
        suspend fun refresh(@Suppress("UNUSED_PARAMETER") d: Boolean): Boolean {
            requests++
            if (answer) fetchedAt = clock()
            return answer
        }
    }

    private fun vm(f: Fake) = DataStatusViewModel(
        now = { now }, liveInfo = { LiveCacheInfo(f.fetchedAt, f.fetchedAt, 0, null) }, backoffUntil = { f.backoff },
        refreshLive = f::refresh, origins = { emptyList() }, metaCheckAt = { null }, gameFile = { GameDataFileStatus(null, null) },
        checkFiles = { UpdateResult.UP_TO_DATE }, tickMs = 0,
    )

    /** A ladder fetched today: Retry sends nothing and says when the next check may go out. */
    @Test fun retryAfterTodaysFetchSendsNothing() = runTest(main) {
        val f = Fake(fetchedAt = now - 3 * hour, backoff = null, answer = true) { now }
        val v = vm(f)
        runCurrent()
        v.retryLive(true)
        runCurrent()
        assertEquals(0, f.requests)
        assertEquals("Fetched once today. Next check in 21 h.", v.retry.value[true]?.result)
    }

    /** During the back-off: nothing is sent either. */
    @Test fun retryDuringBackOffSendsNothing() = runTest(main) {
        val f = Fake(fetchedAt = now - 30 * hour, backoff = now + 10 * 60_000L, answer = true) { now }
        val v = vm(f)
        runCurrent()
        v.retryLive(false)
        runCurrent()
        assertEquals(0, f.requests)
        assertEquals("The last try failed. Next try in 10 min.", v.retry.value[false]?.result)
    }

    /** Both limits passed: exactly one request, and the row says it was fetched. */
    @Test fun allowedRetrySendsOnce() = runTest(main) {
        val f = Fake(fetchedAt = now - 30 * hour, backoff = null, answer = true) { now }
        val v = vm(f)
        runCurrent()
        v.retryLive(true)
        v.retryLive(true) // a second tap while the first runs is ignored
        runCurrent()
        assertEquals(1, f.requests)
        assertEquals("Fetched just now.", v.retry.value[true]?.result)
        assertFalse(v.retry.value[true]!!.running)
    }

    /** A failed retry says so, and the back-off that follows decides the next try. */
    @Test fun failedRetrySaysWhenNext() = runTest(main) {
        val f = Fake(fetchedAt = null, backoff = null, answer = false) { now }
        val v = DataStatusViewModel(
            now = { now }, liveInfo = { LiveCacheInfo(f.fetchedAt, null, 0, null) }, backoffUntil = { f.backoff },
            refreshLive = { f.refresh(it).also { f.backoff = now + 10 * 60_000L } }, origins = { emptyList() }, metaCheckAt = { null },
            gameFile = { GameDataFileStatus(null, null) }, checkFiles = { UpdateResult.FAILED }, tickMs = 0,
        )
        runCurrent()
        v.retryLive(true)
        runCurrent()
        assertEquals(1, f.requests)
        assertEquals("Couldn't reach the live data. Next try in 10 min.", v.retry.value[true]?.result)
    }
}
