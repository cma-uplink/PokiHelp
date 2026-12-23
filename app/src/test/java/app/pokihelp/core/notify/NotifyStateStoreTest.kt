package app.pokihelp.core.notify

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NotifyStateStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val state = NotifyState(
        lastNotifiedUpdate = 18, lastRegulation = "regmd", weeklySentWeek = "2026-W52",
        watchSent = mapOf("garchomp:up" to "2026-12-21", "rillaboom:down" to "2026-12-22"),
        teams = mapOf("t1" to TeamThreatMemory(listOf("a", "b"), setOf("b"), true), "t2" to TeamThreatMemory(emptyList(), emptySet(), false)),
    )

    @Test fun roundTrip() = assertEquals(state, parseNotifyState(formatNotifyState(state)))
    @Test fun emptyRoundTrip() = assertEquals(NotifyState(), parseNotifyState(formatNotifyState(NotifyState())))
    @Test fun nullAndGarbageGiveEmpty() {
        assertEquals(NotifyState(), parseNotifyState(null))
        assertEquals(NotifyState(), parseNotifyState("\u0000\u0001 nonsense \n%%%"))
    }

    @Test fun garbledLinesAreDropped() {
        val text = formatNotifyState(state) + "\nteam\tonly-two\nupdate\tnotanumber\nwatch\tx:up\tnot-a-date\nwhat\n"
        assertEquals(state, parseNotifyState(text))
    }

    @Test fun deletedTeamsPruned() {
        val pruned = state.pruneTeams(setOf("t2", "t3"))
        assertEquals(setOf("t2"), pruned.teams.keys)
        assertEquals(state.lastRegulation, pruned.lastRegulation)
    }

    @Test fun storeWritesAndReads() = runBlocking {
        val store = NotifyStateStore(tmp.newFolder("notify"))
        assertEquals(NotifyState(), store.read())
        store.write(state)
        assertEquals(state, store.read())
        assertTrue(tmp.root.walkTopDown().none { it.name.endsWith(".tmp") })
    }
}
