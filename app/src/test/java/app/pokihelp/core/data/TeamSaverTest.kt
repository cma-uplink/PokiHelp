package app.pokihelp.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamSaverTest {
    @Test fun newerPendingEditWinsOverAnOlderRetry() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        store.update { listOf(Team("a", "v0"), Team("b", "other")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        flaky.failWrites.set(Int.MAX_VALUE)
        saver.save(Team("a", "v1"))
        withTimeout(5_000) { saver.failing.first { "a" in it } }
        saver.save(Team("a", "v2")) // replaces v1 while v1 is still failing
        saver.save(Team("b", "other 2"))
        assertEquals("v2", saver.pending.value.getValue("a").name)
        flaky.failWrites.set(0)
        withTimeout(5_000) { saver.pending.first { it.isEmpty() } }
        delay(100)
        assertEquals(listOf("v2", "other 2"), store.teams.first().teams.map { it.name })
        assertTrue(saver.failing.value.isEmpty())
    }

    @Test fun tryAgainSavesAtOnceInsteadOfAfterTheWait(): Unit = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        store.update { listOf(Team("a", "v0")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 600_000L } // far longer than this test waits
        flaky.failWrites.set(1)
        saver.save(Team("a", "v1"))
        withTimeout(5_000) { saver.failing.first { "a" in it } }
        withTimeout(5_000) { while (saver.pending.value.isNotEmpty()) { saver.retryNow(); delay(20) } }
        assertEquals("v1", store.teams.first().teams.single().name)
        withTimeout(5_000) { saver.failing.first { it.isEmpty() } }
    }

    /** A tap while an attempt runs is kept: that attempt fails, and one more follows at once. */
    @Test fun aTapDuringAnAttemptGetsOneMoreAtOnce(): Unit = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val inner = MemoryPrefsStore()
        var writes = 0
        val slow = object : DataStore<Preferences> {
            override val data = inner.data
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                if (++writes == 2) { started.complete(Unit); gate.await(); throw IOException("disk full") }
                return inner.updateData(transform)
            }
        }
        val store = TeamsStore(slow)
        store.update { listOf(Team("a", "v0")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 600_000L } // far longer than this test waits
        saver.save(Team("a", "v1"))
        withTimeout(5_000) { started.await() }
        saver.retryNow()
        gate.complete(Unit)
        withTimeout(5_000) { saver.pending.first { it.isEmpty() } }
        assertEquals("v1", store.teams.first().teams.single().name)
    }

    @Test fun deletedTeamIsNotBroughtBack() = runBlocking {
        val store = TeamsStore(FlakyStore())
        store.update { listOf(Team("a", "A")) }
        store.update { emptyList() }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        saver.save(Team("a", "edited"))
        withTimeout(5_000) { saver.pending.first { it.isEmpty() } }
        assertEquals(emptyList<Team>(), store.teams.first().teams)
    }
}
