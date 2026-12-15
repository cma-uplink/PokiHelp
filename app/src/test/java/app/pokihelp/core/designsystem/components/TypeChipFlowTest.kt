package app.pokihelp.core.designsystem.components

import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Type symbols never add a line: [chipWidths] drops them all when the names alone need fewer lines. */
class TypeChipFlowTest {
    private val full = listOf(85, 85)
    private val names = listOf(70, 70)

    @Test fun wrapsGreedily() {
        assertEquals(listOf(listOf(0, 1), listOf(2)), flowLines(listOf(40, 54, 10), gap = 6, max = 100))
        assertEquals(listOf(listOf(0), listOf(1)), flowLines(listOf(40, 55), gap = 6, max = 100))
        assertEquals("too wide still gets its own line", listOf(listOf(0), listOf(1)), flowLines(listOf(200, 10), gap = 6, max = 100))
        assertEquals(emptyList<List<Int>>(), flowLines(emptyList(), gap = 6, max = 100))
        assertEquals(1, flowLines(names, gap = 6, max = Int.MAX_VALUE).size)
    }

    @Test fun symbolsShowOnlyWhenTheyAddNoLine() {
        assertEquals(full, chipWidths(full, names, gap = 6, max = 176))
        assertEquals(names, chipWidths(full, names, gap = 6, max = 175))
        assertEquals("two lines either way", full, chipWidths(full, names, gap = 6, max = 100))
        assertEquals("a symbol that cannot fit at all", names, chipWidths(full, names, gap = 6, max = 80))
    }

    /** In px at density 1: the answer is one for the list, whatever each row holds. */
    @Test fun aListDecidesOnceFromItsWidestPair() {
        val widest = listOf(listOf("Electric", "Fighting"))
        fun fits(max: Int) = groupsFitSymbols(widest, letterPx = 7f, padPx = 6, symbolPx = 15, gapPx = 6, maxPx = max)
        assertEquals(172, 2 * (8 * 7 + 12 + 15) + 6)
        assertTrue(fits(172))
        assertFalse(fits(171))
        // A pair too wide for one line even without symbols still shows them if two lines hold them.
        assertTrue(fits(90))
        assertFalse("one chip with its symbol is too wide", fits(82))
    }

    @Test fun oneGroupThatWouldWrapFurtherDropsTheWholeCardsSymbols() {
        val ok = listOf("Ice"); val tight = listOf("Electric", "Fighting")
        fun fits(vararg g: List<String>) = groupsFitSymbols(g.toList(), letterPx = 7f, padPx = 6, symbolPx = 15, gapPx = 6, maxPx = 150)
        assertTrue(fits(ok))
        assertFalse(fits(ok, tight))
        assertTrue("no chips, nothing to drop", fits(emptyList()))
    }

    /** The letter width the list rule assumes is the label font's own. */
    @Test fun labelLetterWidthMatchesTheFont() {
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, java.io.File("src/main/res/font/departure_mono.otf")).deriveFont(1000f)
        for (t in ALL_TYPES) {
            val w = font.getStringBounds(t.uppercase(), java.awt.font.FontRenderContext(null, true, true)).width / 1000 / t.length
            assertEquals(t, LABEL_LETTER_EM - 0.01, w, 0.001)
        }
        assertEquals(8, LONGEST_TYPE)
    }
}
