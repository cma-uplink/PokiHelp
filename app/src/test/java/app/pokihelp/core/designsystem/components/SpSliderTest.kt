package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SpSliderTest {
    @Test fun fractionRoundTripsEveryWholeValue() {
        for (v in 0..32) assertEquals(v, spFromFraction(spFraction(v, 32), 32))
    }
    @Test fun dragFractionsRoundAndClamp() {
        assertEquals(20, spFromFraction(0.63f, 32))
        assertEquals(32, spFromFraction(1.2f, 32))
        assertEquals(0, spFromFraction(-0.1f, 32))
    }
}
