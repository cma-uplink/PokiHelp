package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.GapReport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Check gaps run ahead (owner 2026-12-25): when it starts, that a changed team cancels and restarts it after the debounce. */
@OptIn(ExperimentalCoroutinesApi::class)
class GapsRunnerTest {
    private val brain = BrainFixtures.brain()
    private fun team(n: Int) = List(n) { TeamSlot("garchomp") } + List(6 - n) { TeamSlot() }
    private fun named(vararg ids: String) = ids.map { TeamSlot(it) } + List(6 - ids.size) { TeamSlot() }

    /** Steps that only record which team they were asked for; own() finds nothing more to look for. */
    private class Fake {
        val asked = ArrayList<List<TeamSlot>>()
        fun steps(r: GapRequest) = object : GapSteps {
            override fun own(checkCancel: () -> Unit): GapReport { checkCancel(); asked += r.slots; return GapReport(70.0, emptyList()) }
            override fun swaps(budgetMs: Long, checkCancel: () -> Unit) = GapReport(70.0, emptyList())
        }
    }

    private fun TestScope.runner(fake: Fake) =
        GapsRunner(backgroundScope, StandardTestDispatcher(testScheduler), stepsOf = fake::steps, clock = { testScheduler.currentTime * 1_000_000 })

    @Test fun startsOnlyForATeamOfThreeOrMore() = runTest {
        val fake = Fake()
        val r = runner(fake)
        r.update(GapRequest(brain, team(2), null))
        advanceUntilIdle()
        assertEquals(GapsUi.Idle, r.state.value)
        assertTrue(fake.asked.isEmpty())
        // A full team starts at once: no debounce the first time.
        r.update(GapRequest(brain, team(6), null))
        assertEquals(GapsUi.Working, r.state.value)
        runCurrent()
        assertEquals(listOf(team(6)), fake.asked)
        assertTrue(r.state.value is GapsUi.Done)
        // Back under three members: stopped, nothing shown.
        r.update(GapRequest(brain, team(2), null))
        assertEquals(GapsUi.Idle, r.state.value)
        assertFalse(r.active)
    }

    @Test fun aChangedTeamCancelsAndRestartsAfterTheDebounce() = runTest {
        val fake = Fake()
        val r = runner(fake)
        val a = named("garchomp", "incineroar", "kingambit", "sneasler", "rillaboom", "amoonguss")
        r.update(GapRequest(brain, a, null))
        runCurrent()
        assertEquals(listOf(a), fake.asked)
        // A slider drag: three teams in a row, each within the debounce. Only the last one is checked, 500 ms after it.
        val b = a.toMutableList().also { it[5] = TeamSlot("farigiraf") }
        val c = a.toMutableList().also { it[5] = TeamSlot("clawitzer") }
        val d = a.toMutableList().also { it[5] = TeamSlot("meganium") }
        r.update(GapRequest(brain, b, null))
        advanceTimeBy(200)
        r.update(GapRequest(brain, c, null))
        advanceTimeBy(200)
        r.update(GapRequest(brain, d, null))
        assertEquals(GapsUi.Working, r.state.value)
        advanceTimeBy(GAP_PREWARM_DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals(listOf(a), fake.asked)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(a, d), fake.asked)
        assertTrue(r.state.value is GapsUi.Done)
        // The same team again changes nothing; a new brain is a new check.
        r.update(GapRequest(brain, d, null))
        advanceUntilIdle()
        assertEquals(2, fake.asked.size)
    }

    @Test fun theOpenSheetSkipsTheDebounceAndCheckAgainCarriesOn() = runTest {
        val fake = Fake()
        val r = runner(fake)
        val a = team(6)
        r.update(GapRequest(brain, a, null))
        runCurrent()
        val b = team(5)
        r.update(GapRequest(brain, b, null), now = true)
        runCurrent()
        assertEquals(listOf(a, b), fake.asked)
        r.again()
        runCurrent()
        assertEquals(listOf(a, b, b), fake.asked)
    }

    @Test fun leavingTheTabStopsTheRun() = runTest {
        val fake = Fake()
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val r = GapsRunner(scope, StandardTestDispatcher(testScheduler), stepsOf = fake::steps)
        r.update(GapRequest(brain, team(6), null))
        scope.cancel()
        advanceUntilIdle()
        assertTrue(fake.asked.isEmpty())
        assertFalse(r.active)
    }
}
