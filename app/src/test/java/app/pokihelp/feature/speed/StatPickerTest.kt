package app.pokihelp.feature.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stat picker and hint fit, in dp at density 1: 320dp wide (font 1.3) and 411dp wide (font 1.0), less 32 padding, a 48 help button and a 8 gap. */
class StatPickerTest {
    private val cell = 48
    private val content = 7 * cell

    @Test fun `320dp scrolls the last stat into view`() {
        val viewport = 320 - 32 - 48 - 8
        assertEquals(content - viewport, statScrollTarget(6, cell, viewport, content))
        assertEquals(0, statScrollTarget(0, cell, viewport, content))
        assertEquals(0, statScrollTarget(1, cell, viewport, content))
    }

    @Test fun `411dp barely scrolls and never past the content`() {
        val viewport = 411 - 32 - 48 - 8
        for (i in 0..6) assertTrue(statScrollTarget(i, cell, viewport, content) in 0..(content - viewport))
    }

    @Test fun `a viewport wider than the content never scrolls`() = assertEquals(0, statScrollTarget(6, cell, 500, content))

    @Test fun `hint shows only when it fits whole`() {
        // Compare button about 190dp at 320dp/1.3 leaves 90dp; the hint needs about 105dp at 1.3 and 80dp at 1.0.
        assertFalse(hintFits(320 - 32 - 190 - 8, 105))
        assertTrue(hintFits(411 - 32 - 160 - 8, 80))
    }
}
