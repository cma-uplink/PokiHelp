package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class PercentSizeTest {
    @Test fun fitsKeepsBig() = assertEquals(32, pickPercentSize(300, 300))
    @Test fun overflowStepsDown() = assertEquals(18, pickPercentSize(301, 300))
}
