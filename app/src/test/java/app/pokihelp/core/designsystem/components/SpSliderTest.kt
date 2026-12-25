package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    @Test fun aTypedNumberIsDigitsOnlyAndClamped() {
        assertEquals(20, spTyped("20", 32))
        assertEquals(32, spTyped("99", 32)) // more than a stat can take: the most it can
        assertEquals(5, spTyped("5a", 32))
        assertEquals(0, spTyped("0", 32))
        assertNull(spTyped("", 32)) // an emptied box waits for a number
    }
}
