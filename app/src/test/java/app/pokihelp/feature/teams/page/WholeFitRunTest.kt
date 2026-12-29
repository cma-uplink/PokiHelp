package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.FieldChange
import app.pokihelp.core.domain.brain.FitField
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.MemberChange
import app.pokihelp.core.domain.brain.WholeFit
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fit whole team proposes first (owner 2026-12-26): nothing changes until Apply changes, which is one change; Cancel changes nothing. */
class WholeFitRunTest {
    private val brain = BrainFixtures.brain()
    private val team = List(6) { i -> TeamSlot(listOf("incineroar", "farigiraf", "garchomp", null, null, null)[i]) }
    private val fitted = team.toMutableList().also { it[0] = it[0].copy(item = "sitrusberry"); it[2] = it[2].copy(item = "lifeorb") }

    private fun preview(was: List<TeamSlot>, now: List<TeamSlot>) = FitPreview(
        was, now,
        listOf(
            MemberChange(0, "Incineroar", listOf(FieldChange(FitField.ITEM, "Item", "None", "Sitrus Berry", "Heals"))),
            MemberChange(2, "Garchomp", listOf(FieldChange(FitField.ITEM, "Item", "None", "Life Orb", "Hits harder"))),
        ),
        listOf("Farigiraf"), 60.0, 64.0, 3, emptyList(),
    )

    private fun run(scope: TestScope, changed: Int = 2) = WholeFitRun(
        scope, StandardTestDispatcher(scope.testScheduler),
        fit = { _, s, _, _, _ -> WholeFit(if (changed == 0) s else fitted, changed, 3, 60.0, 64.0, listOf("adds Fake Out")) },
        explain = { _, was, now, _ -> preview(was, now) },
    )

    @Test fun `the proposal opens a preview and changes nothing`() {
        val scope = TestScope()
        val r = run(scope)
        val applied = ArrayList<List<TeamSlot>>()
        r.start(brain, team) { team }
        scope.advanceUntilIdle()
        assertNotNull(r.preview)
        assertNull(r.message)
        assertTrue(applied.isEmpty())
        r.cancel()
        assertNull(r.preview)
        assertNull(r.message)
        assertTrue("Cancel changes nothing", applied.isEmpty())
    }

    @Test fun `Apply changes makes one change with every ticked member`() {
        val scope = TestScope()
        val r = run(scope)
        val applied = ArrayList<List<TeamSlot>>()
        r.start(brain, team) { team }
        scope.advanceUntilIdle()
        r.accept(setOf(0, 2), { team }) { applied += it }
        assertEquals("one history step", 1, applied.size)
        assertEquals(fitted, applied.single())
        assertEquals("Fitted 2 of 3: adds Fake Out", r.message)
        assertNull(r.preview)
    }

    @Test fun `unticking a member keeps its set`() {
        val scope = TestScope()
        val r = run(scope)
        val applied = ArrayList<List<TeamSlot>>()
        r.start(brain, team) { team }
        scope.advanceUntilIdle()
        r.accept(setOf(2), { team }) { applied += it }
        assertEquals(team[0], applied.single()[0])
        assertEquals(fitted[2], applied.single()[2])
        assertEquals("Fitted 1 of 3.", r.message)
    }

    @Test fun `a team changed under the preview is not overwritten`() {
        val scope = TestScope()
        val r = run(scope)
        val applied = ArrayList<List<TeamSlot>>()
        r.start(brain, team) { team }
        scope.advanceUntilIdle()
        val edited = team.toMutableList().also { it[1] = it[1].copy(item = "leftovers") }
        r.accept(setOf(0, 2), { edited }) { applied += it }
        assertTrue(applied.isEmpty())
        assertEquals(FIT_ALL_MOVED, r.message)
    }

    @Test fun `nothing to change opens no sheet and says so`() {
        val scope = TestScope()
        val r = run(scope, changed = 0)
        r.start(brain, team) { team }
        scope.advanceUntilIdle()
        assertNull(r.preview)
        assertEquals("Every set already fits your team.", r.message)
    }

    /** Stop ends the search before the next member and shows the sets that are ready; it never applies them. */
    @Test fun `Stop shows what is ready`() {
        val scope = TestScope()
        var asked = false
        val r = WholeFitRun(
            scope, StandardTestDispatcher(scope.testScheduler),
            fit = { _, _, _, _, stop -> asked = stop(); WholeFit(fitted, 2, 3, 60.0, 64.0, emptyList()) }, explain = { _, was, now, _ -> preview(was, now) },
        )
        r.start(brain, team) { team }
        r.stop()
        scope.advanceUntilIdle()
        assertTrue("the search is told", asked)
        assertTrue(r.open)
        assertNotNull(r.preview)
    }

    @Test fun `Stop before anything is ready says so`() {
        val scope = TestScope()
        val r = run(scope, changed = 0)
        r.start(brain, team) { team }
        r.stop()
        scope.advanceUntilIdle()
        assertEquals(FIT_ALL_STOPPED, r.message)
        r.cancel()
        assertNull(r.message)
    }

    @Test fun `a member's reason reads as one sentence`() {
        assertEquals("Rillaboom beats their Archaludon: 2HKO with High Horsepower", ofMember("Rillaboom", "Beats their Archaludon: 2HKO with High Horsepower"))
        assertEquals("Archaludon loses to their Garchomp (it 2HKOs yours)", ofMember("Archaludon", "Loses: their Garchomp (it 2HKOs yours)"))
        assertEquals("Archaludon loses Body Press", ofMember("Archaludon", "Loses: Body Press"))
        assertEquals("Archaludon: Speed 105 (was 85)", ofMember("Archaludon", "Speed 105 (was 85)"))
    }

    @Test fun `no change in the slot list`() {
        assertEquals("Unchanged: Incineroar, Farigiraf", noChangeLine(listOf("Incineroar", "Farigiraf")))
        assertNull(noChangeLine(emptyList()))
    }
}
