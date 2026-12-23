package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class PercentSizeTest {
    @Test fun fitsKeepsBig() = assertEquals(PERCENT_BIG, pickPercentSize(300, 300))
    @Test fun overflowStepsDown() = assertEquals(PERCENT_SMALL, pickPercentSize(301, 300))
    /** Type scale pass: the headline is one step smaller (was 32 / 18). */
    @Test fun headlineSizes() {
        assertEquals(28, PERCENT_BIG); assertEquals(16, PERCENT_SMALL); assertEquals(24, PERCENT_COMPACT); assertEquals(20, PERCENT_NARROW)
    }
}
