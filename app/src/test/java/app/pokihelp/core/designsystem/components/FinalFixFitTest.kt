package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FinalFixFitTest {
    // The value bar fills whole pixels of the track.
    @Test fun noFillNoBar() = assertEquals(0f, valueBarFill(0f, 78f), 0f)
    @Test fun anyFillShowsAPixel() = assertEquals(1f, valueBarFill(0.001f, 78f), 0f)
    @Test fun fillIsWholePixels() = assertEquals(39f, valueBarFill(0.5f, 78f), 0f)
    @Test fun fillNeverPassesTheTrack() = assertEquals(78f, valueBarFill(1.4f, 78f), 0f)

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
