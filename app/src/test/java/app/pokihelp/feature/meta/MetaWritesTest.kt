package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.SAVE_FAILED_MESSAGE
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Review I1-I3: whole-team copies only, one write in flight, and the New marks kept per format. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaWritesTest {
    private val data = RealData.data
    private val good = TeamSlot("sneasler", "unburden", "whiteherb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("fakeout", "protect", "closecombat", "direclaw"))
    private val tour = tournament("t", 64, teams = listOf(
        TourTeam(1, 7, 0, 0, listOf(good)), TourTeam(2, 6, 1, 0, listOf(good, good.copy(ability = "notanability"))),
    ))

    /** A store whose save waits for [gate], so a second tap lands while the first write is in flight. */
    private class SlowStore {
        val teams = mutableListOf<Team>()
        var saves = 0
        var gate = CompletableDeferred<Boolean>()
        suspend fun save(change: (List<Team>) -> List<Team>): Boolean {
            saves++
            val ok = gate.await()
            if (ok) { val next = change(teams.toList()); teams.clear(); teams += next }
            return ok
        }
    }

    private fun writer(scope: TestScope, store: SlowStore, said: MutableList<MetaMessage>): TeamWriter {
        var n = 0
        return TeamWriter(scope, data, store::save, { "id${++n}" }) { said += it }
    }

    @Test fun aDoubleTapOnCopySavesOneTeam() {
        val scope = TestScope()
        val store = SlowStore()
        val said = mutableListOf<MetaMessage>()
        val w = writer(scope, store, said)
        w.copy(tour, tour.teams[0])
        scope.runCurrent()
        assertTrue(w.writing.value) // the button is disabled now
        w.copy(tour, tour.teams[0])  // second tap: ignored
        scope.runCurrent()
        store.gate.complete(true)
        scope.runCurrent()
        assertEquals(1, store.saves)
        assertEquals(1, store.teams.size)
        assertEquals(listOf(MetaMessage(COPIED_MESSAGE, "id1", ResultKind.Success)), said)
        assertFalse(w.writing.value)
        w.copy(tour, tour.teams[0]) // after it finished, a new tap works again
        scope.runCurrent()
        assertEquals(2, store.saves)
    }

    @Test fun aDoubleTapOnMakeATeamMakesOneTeamAndOpensItOnce() {
        val scope = TestScope()
        val store = SlowStore()
        val opened = mutableListOf<String>()
        val w = writer(scope, store, mutableListOf())
        w.newTeam { opened += it }
        w.newTeam { opened += it }
        store.gate.complete(true)
        scope.runCurrent()
        assertEquals(1, store.teams.size)
        assertEquals(listOf("id1"), opened)
    }

    @Test fun anUnusableTeamIsNeverSavedAndAFailedSaveSaysSo() {
        val scope = TestScope()
        val store = SlowStore().apply { gate.complete(false) }
        val said = mutableListOf<MetaMessage>()
        val w = writer(scope, store, said)
        w.copy(tour, tour.teams[1]) // has an ability the data lacks
        scope.runCurrent()
        assertEquals(0, store.saves)
        w.copy(tour, tour.teams[0]) // the store refuses
        scope.runCurrent()
        assertEquals(listOf(MetaMessage(UNUSABLE_MESSAGE, kind = ResultKind.Failure), MetaMessage(SAVE_FAILED_MESSAGE, kind = ResultKind.Failure)), said)
        assertTrue(store.teams.isEmpty())
    }

    @Test fun newMarksAreKeptPerFormat() = kotlinx.coroutines.test.runTest {
        val store = HashMap<String, WatchSeen>()
        val seen: suspend (String) -> WatchSeen? = { store[it] }
        val mark: suspend (String, WatchSeen) -> Unit = { k, v -> store[k] = v }
        fun rows(vararg ids: String) = ids.map { WatchRow(WatchCandidate(app.pokihelp.core.data.meta.ThreatSet(app.pokihelp.core.data.meta.MetaFixtures.mon(it, 1, 0.1), TeamSlot(it), it), null, 0.0), emptyList()) }
        // Version 1: Singles then Doubles are looked at (first looks mark nothing).
        assertEquals(emptySet<String>(), newMarksFor(rows("a", "b"), 1, seenKey("team", false), seen, mark))
        assertEquals(emptySet<String>(), newMarksFor(rows("c"), 1, seenKey("team", true), seen, mark))
        // Version 2 brings "d" to Singles: only "d" is new; the Doubles look never overwrote the Singles ids.
        assertEquals(setOf("d"), newMarksFor(rows("a", "b", "d"), 2, seenKey("team", false), seen, mark))
        assertTrue(seenKey("team", true) != seenKey("team", false))
    }

    /** Review I4: Smogon and live lists each keep their own record, so a version from one is never compared with the other. */
    @Test fun newMarksAreKeptPerSource() = kotlinx.coroutines.test.runTest {
        val store = HashMap<String, WatchSeen>()
        val seen: suspend (String) -> WatchSeen? = { store[it] }
        val mark: suspend (String, WatchSeen) -> Unit = { k, v -> store[k] = v }
        fun rows(vararg ids: String) = ids.map { WatchRow(WatchCandidate(app.pokihelp.core.data.meta.ThreatSet(app.pokihelp.core.data.meta.MetaFixtures.mon(it, 1, 0.1), TeamSlot(it), it), null, 0.0), emptyList()) }
        assertEquals("doubles_team", seenKey("team", true)) // the Smogon record keeps its old key
        assertTrue(seenKey("team", true, live = true) != seenKey("team", true))
        // A cold start: Smogon (yyyyMMddN), then live (the site's day, yyyyMMdd0), each a first look.
        assertEquals(emptySet<String>(), newMarksFor(rows("a", "b"), 202612181, seenKey("team", true), seen, mark))
        assertEquals(emptySet<String>(), newMarksFor(rows("x", "y"), 202612220, seenKey("team", true, live = true), seen, mark))
        // The next cold start: the same lists again mark nothing.
        assertEquals(emptySet<String>(), newMarksFor(rows("a", "b"), 202612181, seenKey("team", true), seen, mark))
        assertEquals(emptySet<String>(), newMarksFor(rows("x", "y"), 202612220, seenKey("team", true, live = true), seen, mark))
        // The next live day adds "z": only it is new.
        assertEquals(setOf("z"), newMarksFor(rows("x", "y", "z"), 202612230, seenKey("team", true, live = true), seen, mark))
    }
}
