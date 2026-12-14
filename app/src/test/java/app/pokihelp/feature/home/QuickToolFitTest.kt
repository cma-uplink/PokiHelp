package app.pokihelp.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolFitTest {
    @Test fun pixelStyleWhenItFits() = assertEquals(0 to false, quickToolFit(listOf(50, 40), 60))
    @Test fun exactFitCounts() = assertEquals(0 to false, quickToolFit(listOf(60, 50), 60))
    @Test fun interWhenPixelLabelIsTooWide() = assertEquals(1 to false, quickToolFit(listOf(70, 55), 60))
    @Test fun scrollOnlyWhenNothingFits() = assertEquals(1 to true, quickToolFit(listOf(90, 75), 60))
}

class HomeFitFormsTest {
    @org.junit.Test fun regulationFormsShrinkAndKeepNumbers() {
        val f = regulationForms(50, 66)
        org.junit.Assert.assertEquals("Champions · Level 50 · 66 SP", f.first())
        org.junit.Assert.assertEquals("Lv 50 · 66 SP", f.last())
    }
    @org.junit.Test fun calcCardTitleKeepsMoveWhenItFits() =
        org.junit.Assert.assertEquals("Garchomp · Earthquake" to "vs Incineroar", calcCardLines("Garchomp", "Earthquake", "Incineroar", 200, 200))
    @org.junit.Test fun calcCardMoveDropsToSecondLineWhenTitleWouldWrap() =
        org.junit.Assert.assertEquals("Garchomp" to "Earthquake vs Incineroar", calcCardLines("Garchomp", "Earthquake", "Incineroar", 201, 200))
    @org.junit.Test fun navLabelStepPicksFirstFitOrSmallest() {
        org.junit.Assert.assertEquals(1, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 70))
        org.junit.Assert.assertEquals(2, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 10))
    }
}
