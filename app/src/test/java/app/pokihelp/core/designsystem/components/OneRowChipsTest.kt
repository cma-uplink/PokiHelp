package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** The one-row chips layout's pure part (lifted from the slot editor's Most used chips). */
class OneRowChipsTest {
    // chipsThatFit: widths 100,100,100 with gap 10 and a 50 arrow.
    @Test fun allFitNeedsNoArrowRoom() = assertEquals(3, chipsThatFit(listOf(100, 100, 100), 10, 320, 50))
    @Test fun noneFitIsZero() = assertEquals(0, chipsThatFit(listOf(100, 100), 10, 40, 50))
    @Test fun exactFitWithArrow() = assertEquals(2, chipsThatFit(listOf(100, 100, 100), 10, 100 + 10 + 100 + 10 + 50, 50))
    @Test fun gapBeforeArrowIsCounted() = assertEquals(1, chipsThatFit(listOf(100, 100, 100), 10, 100 + 10 + 100 + 10 + 50 - 1, 50))
    @Test fun gapsBetweenChipsAreCounted() = assertEquals(1, chipsThatFit(listOf(100, 100, 100), 10, 219, 0))
    @Test fun emptyListIsZero() = assertEquals(0, chipsThatFit(emptyList(), 10, 500, 50))
}
