package app.pokihelp.feature.calc

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class LatestWinsTest {
    /** A worker thread we run by hand, so a result can be finished but not yet handed back. */
    private class ManualWorker : CoroutineDispatcher() {
        val queue = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { queue.addLast(block) }
        fun drain() { while (queue.isNotEmpty()) queue.removeFirst().run() }
    }

    @Test fun rapidRunsApplyOnlyTheLast() = runTest {
        val worker = ManualWorker()
        val latest = LatestWins<Int>(this, worker)
        val applied = mutableListOf<Int>()
        val computed = mutableListOf<Int>()
        for (i in 1..20) latest.run({ computed += i; i * 10 }, { applied += it })
        worker.drain()
        advanceUntilIdle()
        assertEquals(listOf(200), applied)
        assertEquals(listOf(20), computed) // the cancelled ones never even started
    }

    @Test fun aFinishedButSupersededResultIsDropped() = runTest {
        val worker = ManualWorker()
        val latest = LatestWins<String>(this, worker)
        val applied = mutableListOf<String>()
        latest.run({ "old" }, { applied += it })
        worker.drain() // "old" is worked out; handing it back waits for the main thread
        latest.run({ "new" }, { applied += it })
        runCurrent()
        worker.drain()
        advanceUntilIdle()
        assertEquals(listOf("new"), applied)
    }

    @Test fun anInlineWorkerAppliesInTheCall() {
        val scope = TestScope(StandardTestDispatcher())
        val applied = mutableListOf<Int>()
        LatestWins<Int>(scope, Dispatchers.Unconfined).run({ 7 }, { applied += it })
        assertEquals(listOf(7), applied)
    }
}
