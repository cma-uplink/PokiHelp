package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.TopBarHelp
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
        // The first title is the sheet's own, so it is not repeated as a line.
        assertEquals(listOf("a1", "a2", "Compare", "b1"), m.lines)
        assertTrue("ex a" in m.example && "ex b" in m.example)
        // A topic with no example (a section's note) adds no blank line to the merged one.
        assertEquals("ex a", mergeHelp(listOf(a, HelpTopic("Note", listOf("n1"))))!!.example)
    }

    /** Sections follow the order keys, whichever part of the screen registered first. */
    @Test fun sectionsFollowTheOrderKeyNotRegistrationOrder() {
        val bar = TopBarHelp()
        val lower = HelpTopic("Compare", listOf("b"), "eb")
        val upper = HelpTopic("Damage", listOf("a"), "ea")
        bar.topics.add(1 to lower)
        bar.topics.add(0 to upper)
        assertEquals(listOf("a", "Compare", "b"), bar.current!!.lines)
    }
}
