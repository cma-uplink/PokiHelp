package app.pokihelp.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolFitTest {
    @Test fun pixelStyleWhenItFits() = assertEquals(0 to false, quickToolFit(listOf(50, 40), 60))
    @Test fun exactFitCounts() = assertEquals(0 to false, quickToolFit(listOf(60, 50), 60))
    @Test fun interWhenSilkscreenIsTooWide() = assertEquals(1 to false, quickToolFit(listOf(70, 55), 60))
    @Test fun scrollOnlyWhenNothingFits() = assertEquals(1 to true, quickToolFit(listOf(90, 75), 60))
}
