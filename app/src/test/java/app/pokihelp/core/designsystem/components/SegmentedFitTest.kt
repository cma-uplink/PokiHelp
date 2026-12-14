package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentedFitTest {
    private val labels = listOf(140f, 70f)

    @Test fun fitsWhenWide() = assertTrue(segmentsFitSideBySide(400f, labels, 16f, 8f))
    @Test fun stacksWhenNarrow() = assertFalse(segmentsFitSideBySide(300f, labels, 16f, 8f))
    @Test fun exactFitCounts() = assertTrue(segmentsFitSideBySide(320f, labels, 16f, 8f))
    @Test fun unboundedWidthFits() = assertTrue(segmentsFitSideBySide(Float.POSITIVE_INFINITY, labels, 16f, 8f))
    @Test fun noLabelsFits() = assertTrue(segmentsFitSideBySide(10f, emptyList(), 16f, 8f))
}
