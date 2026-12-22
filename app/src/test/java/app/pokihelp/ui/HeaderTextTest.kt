package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.mergeHelp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderTextTest {
    @Test fun pillSaysTheFormatInWords() {
        assertEquals("Doubles · M-D", formatPillText(BattleFormat.DOUBLES, "M-D"))
        assertEquals("Singles", formatPillText(BattleFormat.SINGLES, null))
        for (f in BattleFormat.entries) for (r in listOf("M-D", null)) {
            val t = formatPillText(f, r)
            assertFalse(t, "2v2" in t || "1v1" in t)
        }
    }

    @Test fun oneTopicIsKeptAndSeveralBecomeSectionsInOrder() {
        val a = HelpTopic("Damage", listOf("a1", "a2"), "ex a")
        val b = HelpTopic("Compare", listOf("b1"), "ex b")
        assertNull(mergeHelp(emptyList()))
        assertSame(a, mergeHelp(listOf(a)))
        val m = mergeHelp(listOf(a, b))!!
        assertEquals("Damage", m.title)
        assertEquals(listOf("Damage", "a1", "a2", "Compare", "b1"), m.lines)
        assertTrue("ex a" in m.example && "ex b" in m.example)
    }
}
