package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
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
}
