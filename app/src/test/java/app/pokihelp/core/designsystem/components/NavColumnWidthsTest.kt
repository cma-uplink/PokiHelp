package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavColumnWidthsTest {
    private fun assertWidths(expected: List<Float>, actual: List<Float>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, 0.01f) }
    }

    @Test fun equalColumnsWhenEveryLabelFits() =
        assertWidths(List(5) { 72f }, navColumnWidths(360f, listOf(48f, 36f, 46f, 58f, 46f), 48f))

    @Test fun wideLabelGetsItsWidthAndTheRestIsSharedEqually() {
        // 320dp at font scale 1.3: TEAMS is 75.4dp, wider than a 64dp equal share.
        val labels = listOf(62.4f, 46.8f, 59.8f, 75.4f, 59.8f)
        val w = navColumnWidths(320f, labels, 48f)
        assertEquals(labels.size, w.size)
        assertEquals(320f, w.sum(), 0.01f)
        w.zip(labels).forEach { (col, label) -> assertTrue(col >= label) }
        assertEquals(75.4f + (320f - 305.4f) / 5, w[3], 0.01f) // DEX is raised to the 48dp minimum
    }

    @Test fun minimumTouchWidthHolds() {
        val w = navColumnWidths(300f, listOf(10f, 10f, 10f, 200f), 48f)
        assertTrue(w.all { it >= 48f })
        assertEquals(300f, w.sum(), 0.01f)
    }

    @Test fun fallsBackToEqualWhenNothingFits() =
        assertWidths(List(5) { 50f }, navColumnWidths(250f, listOf(80f, 80f, 80f, 80f, 80f), 48f))
}
