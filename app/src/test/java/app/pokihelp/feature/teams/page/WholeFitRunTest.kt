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
        fit = { _, s, _, _ -> WholeFit(if (changed == 0) s else fitted, changed, 3, 60.0, 64.0, listOf("adds Fake Out")) },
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

    @Test fun `no change in the slot list`() {
        assertEquals("No change: Incineroar, Farigiraf", noChangeLine(listOf("Incineroar", "Farigiraf")))
        assertNull(noChangeLine(emptyList()))
    }
}
