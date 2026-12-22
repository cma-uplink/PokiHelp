package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPiecesTest {
    @Test fun otherRegulationWarnsAndNamesTheDataOne() {
        val (text, warn) = sourceLineText("Tournaments", "M-C", "M-D")
        assertTrue(warn)
        assertTrue(text, text.contains("M-C"))
        assertTrue("the note leads: $text", text.startsWith("Usage from M-C"))
        assertTrue(text, text.endsWith("· Tournaments"))
    }

    @Test fun sameRegulationIsPlain() {
        val (text, warn) = sourceLineText("Tournaments", "M-D", "M-D")
        assertFalse(warn)
        assertEquals("Tournaments", text)
    }

    @Test fun onlyTheClosedPlainSourceIsACaption() {
        assertFalse(sourceTextIsBody(warn = false, open = false))
        assertTrue(sourceTextIsBody(warn = true, open = false))
        assertTrue(sourceTextIsBody(warn = false, open = true))
        assertFalse(sourceTextIsBody(warn = false, open = true, live = true))
    }

    @Test fun regulationCompareIgnoresCaseAndMissingValues() {
        assertFalse(sourceLineText("Ladder", "m-d", "M-D").second)
        assertFalse(sourceLineText("Ladder", null, "M-D").second)
        assertEquals("Ladder", sourceLineText("Ladder", null, null).first)
    }
}
