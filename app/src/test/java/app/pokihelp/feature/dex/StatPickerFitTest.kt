package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Test

class StatPickerFitTest {
    private val widest = listOf(40, 34, 28) // 16 / 14 / 12sp
    @Test fun sixAcrossAtFullSizeWhenRoomy() = assertEquals(0 to 6, statPickerFit(widest, 40, 90))
    @Test fun stepsDownBeforeWrapping() = assertEquals(2 to 6, statPickerFit(widest, 30, 90))
    @Test fun threeAcrossWhenEvenSmallestCannotFitSix() = assertEquals(0 to 3, statPickerFit(widest, 20, 90))
    @Test fun smallestThreeAcrossAsLastResort() = assertEquals(2 to 3, statPickerFit(widest, 10, 20))
}
