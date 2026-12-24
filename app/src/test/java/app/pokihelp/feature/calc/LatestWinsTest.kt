package app.pokihelp.feature.calc

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LatestWinsTest {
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

    @Test fun onlyOneBuildRunsAtATime() = runBlocking {
        val pool = Executors.newFixedThreadPool(4).asCoroutineDispatcher()
        try {
            val latest = LatestWins<Int>(this, pool)
            val gate = CountDownLatch(1)
            val running = AtomicInteger()
            val most = AtomicInteger()
            val started = AtomicInteger()
            val applied = mutableListOf<Int>()
            fun build(i: Int) = latest.run({
                started.incrementAndGet()
                most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                if (i == 1) gate.await() // a slow build, overtaken while it works
                running.decrementAndGet()
                i
            }, { applied += it })
            build(1)
            while (started.get() == 0) Thread.sleep(1) // the slow one is working
            for (i in 2..5) build(i)
            Thread.sleep(100) // time for idle threads to (wrongly) start the overtaken builds
            gate.countDown()
            withTimeout(5_000) { while (applied.isEmpty()) delay(10) }
            assertEquals(listOf(5), applied)
            assertEquals(1, most.get()) // never two at once: a slider drag can't fill every core with stale builds
            assertEquals(2, started.get()) // the slow first one and the last; the ones between never start
        } finally {
            pool.close()
        }
    }
}
