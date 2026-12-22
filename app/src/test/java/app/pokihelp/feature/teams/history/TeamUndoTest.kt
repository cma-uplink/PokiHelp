package app.pokihelp.feature.teams.history

import app.pokihelp.core.data.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamUndoTest {
    private var now = 0L
    private val undo = TeamUndo(clock = { now })
    private fun t(n: Int) = Team("t", "v$n")

    @Test fun undoAndRedoWalkTheSteps() {
        assertFalse(undo.canUndo.value)
        undo.record(t(0), t(1), null)
        now += 5_000
        undo.record(t(1), t(2), null)
        assertTrue(undo.canUndo.value)
        assertEquals(t(1), undo.undo())
        assertEquals(t(0), undo.undo())
        assertNull(undo.undo())
        assertFalse(undo.canUndo.value)
        assertTrue(undo.canRedo.value)
        assertEquals(t(1), undo.redo())
        assertEquals(t(2), undo.redo())
        assertNull(undo.redo())
        assertFalse(undo.canRedo.value)
    }

    @Test fun aRenameFromOutsideIsKeptByEveryStepAndEmptyStepsGo() {
        val a = Team("t", "A", note = "x")
        undo.record(a, a.copy(name = "B"), "name") // a rename in the editor
        now += 5_000
        undo.record(a.copy(name = "B"), a.copy(name = "B", note = "y"), null)
        undo.rename("C")
        assertEquals(a.copy(name = "C"), undo.undo()) // the editor's own rename step now changes nothing: it went
        assertFalse(undo.canUndo.value)
        assertEquals(a.copy(name = "C", note = "y"), undo.redo())
    }

    @Test fun sameKeyWithinASecondIsOneStep() {
        undo.record(t(0), t(1), "sp:0:ATK")
        now += 400
        undo.record(t(1), t(2), "sp:0:ATK")
        now += 900 // still within 1000 ms of the last tick: a slow drag stays one step
        undo.record(t(2), t(3), "sp:0:ATK")
        assertEquals(t(0), undo.undo())
        assertFalse(undo.canUndo.value)
    }

    @Test fun keyChangeGapOrNullKeySplitsSteps() {
        undo.record(t(0), t(1), "sp:0:ATK")
        undo.record(t(1), t(2), "sp:0:SPE") // another stat
        now += 1_000
        undo.record(t(2), t(3), "sp:0:SPE") // a full second later
        undo.record(t(3), t(4), null)
        undo.record(t(4), t(5), null) // null never merges
        assertEquals(listOf(t(4), t(3), t(2), t(1), t(0)), List(5) { undo.undo() })
    }

    @Test fun newEditClearsRedoAndUndoBreaksCoalescing() {
        undo.record(t(0), t(1), "name")
        undo.record(t(1), t(2), "name")
        assertEquals(t(0), undo.undo())
        undo.record(t(0), t(9), "name") // same key right after an undo: its own step
        assertFalse(undo.canRedo.value)
        assertNull(undo.redo())
        assertEquals(t(0), undo.undo())
    }

    @Test fun keepsOnlyTheNewestFiftySteps() {
        repeat(60) { undo.record(t(it), t(it + 1), null) }
        val steps = generateSequence { undo.undo() }.toList()
        assertEquals(UNDO_STEPS, steps.size)
        assertEquals(t(10), steps.last())
    }
}
