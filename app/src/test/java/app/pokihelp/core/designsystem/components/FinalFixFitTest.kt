package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FinalFixFitTest {
    // Whole blocks: 6px blocks with 2px gaps on a 78px track (10 fit).
    @Test fun noFillNoBlocks() = assertEquals(0, wholeBlocks(0f, 78f, 6f, 2f))
    @Test fun anyFillShowsOneBlock() = assertEquals(1, wholeBlocks(0.5f, 78f, 6f, 2f))
    @Test fun blockShowsWhenHalfCovered() {
        assertEquals(1, wholeBlocks(10.9f, 78f, 6f, 2f)) // second block starts at 8, half is 11
        assertEquals(2, wholeBlocks(11f, 78f, 6f, 2f))
    }
    @Test fun fullTrackIsEveryBlock() = assertEquals(10, wholeBlocks(78f, 78f, 6f, 2f))

    // Segmented labels step down before stacking.
    @Test fun biggestStyleThatFitsSideBySide() =
        assertEquals(1, segmentStyleIndex(200f, listOf(listOf(90f, 90f), listOf(80f, 80f), listOf(60f, 60f)), 10f, 8f))
    @Test fun minusOneWhenEvenSmallestCannot() =
        assertEquals(-1, segmentStyleIndex(100f, listOf(listOf(90f, 90f), listOf(70f, 70f)), 10f, 8f))

    // Button labels: longest wording that fits one line, else the shortest.
    @Test fun buttonKeepsFullLabelWhenItFits() = assertEquals(0, pickButtonLabel(listOf(200, 60), 200))
    @Test fun buttonFallsBackToShorter() = assertEquals(1, pickButtonLabel(listOf(201, 60), 200))
    @Test fun buttonUsesShortestWhenNoneFits() = assertEquals(2, pickButtonLabel(listOf(300, 200, 120), 100))

    @Test fun parenthesesStayTogether() =
        assertEquals("Adamant (+Atk\u00A0−SpA)", keepParensTogether("Adamant (+Atk −SpA)"))
    @Test fun noParenthesesUnchanged() = assertEquals("Life Orb", keepParensTogether("Life Orb"))
}
