package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Test

class HeroNameSizeTest {
    private val w = listOf(260, 190, 120)

    @Test fun biggestBesideWhenItFits() = assertEquals(NamePlacement(false, 0), pickNamePlacement(w, 300, 400))
    @Test fun stepsDownBeside() = assertEquals(NamePlacement(false, 1), pickNamePlacement(w, 200, 400))
    @Test fun exactBoundaryStillBeside() = assertEquals(NamePlacement(false, 2), pickNamePlacement(w, 120, 400))
    @Test fun oneBelowBoundaryDropsBelow() = assertEquals(NamePlacement(true, 2), pickNamePlacement(w, 119, 120))
    @Test fun belowUsesLargestThatFits() = assertEquals(NamePlacement(true, 0), pickNamePlacement(w, 100, 270))
    @Test fun belowSmallestWhenNothingFits() = assertEquals(NamePlacement(true, 2), pickNamePlacement(w, 50, 60))
}
