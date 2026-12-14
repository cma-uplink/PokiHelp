package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Test

class HeroNameSizeTest {
    @Test fun biggestWhenItFits() = assertEquals(0, pickNameStyleIndex(listOf(200, 180, 120), 200))
    @Test fun stepsDownUntilFit() = assertEquals(2, pickNameStyleIndex(listOf(260, 190, 120), 150))
    @Test fun smallestWhenNothingFits() = assertEquals(2, pickNameStyleIndex(listOf(260, 190, 120), 50))
}
