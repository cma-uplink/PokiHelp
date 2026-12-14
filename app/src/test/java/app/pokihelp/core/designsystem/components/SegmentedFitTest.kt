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
    @Test fun checkOnlyOnSelectedFitsWhereCheckOnEveryOneDidNot() {
        val normalShiny = listOf(60f, 50f + 20f) // selected SHINY carries the 20px check
        assertTrue(segmentsFitSideBySide(170f, normalShiny, 8f, 8f))
        assertFalse(segmentsFitSideBySide(170f, listOf(60f, 50f), 38f, 8f)) // old math: check reserved on both
    }
    @Test fun noLabelsFits() = assertTrue(segmentsFitSideBySide(10f, emptyList(), 16f, 8f))
}

class SegmentColumnsTest {
    private val four = listOf(40f, 60f, 40f, 70f)

    @Test fun fourFitInOneRow() = org.junit.Assert.assertEquals(4, segmentColumns(500f, four, 20f, 8f))
    @Test fun fourFallToTwoColumns() = org.junit.Assert.assertEquals(2, segmentColumns(250f, four, 20f, 8f))
    @Test fun fourFallToOneColumn() = org.junit.Assert.assertEquals(1, segmentColumns(150f, four, 20f, 8f))
    @Test fun threeSegmentsUseTwoColumnsWithSpacer() = org.junit.Assert.assertEquals(2, segmentColumns(200f, listOf(40f, 60f, 50f), 20f, 8f))
    @Test fun twoColumnBoundaryExact() {
        org.junit.Assert.assertEquals(2, segmentColumns(188f, four, 20f, 8f)) // (70+20)*2+8
        org.junit.Assert.assertEquals(1, segmentColumns(187f, four, 20f, 8f))
    }
    @Test fun twoSegmentsStackToOne() = org.junit.Assert.assertEquals(1, segmentColumns(100f, listOf(60f, 60f), 20f, 8f))
}

class SegmentRowSizesTest {
    @Test fun threeInTwoColumnsLastCellFillsRow() = org.junit.Assert.assertEquals(listOf(2, 1), segmentRowSizes(3, 2))
    @Test fun fourKeepsTwoByTwo() = org.junit.Assert.assertEquals(listOf(2, 2), segmentRowSizes(4, 2))
    @Test fun oneColumn() = org.junit.Assert.assertEquals(listOf(1, 1, 1), segmentRowSizes(3, 1))
    @Test fun fiveInThree() = org.junit.Assert.assertEquals(listOf(3, 2), segmentRowSizes(5, 3))
}

class TabsFitTest {
    private val tabs = listOf(100f, 120f, 140f, 90f)

    @Test fun equalLayoutNeedsWidestTimesCount() {
        assertTrue(tabsFit(560f, tabs, false, 0f))
        assertFalse(tabsFit(559f, tabs, false, 0f))
    }
    @Test fun scrollableUsesNaturalSum() {
        assertTrue(tabsFit(482f, tabs, true, 16f))
        assertFalse(tabsFit(481f, tabs, true, 16f))
    }
}
