package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class PercentSizeTest {
    @Test fun fitsKeepsBig() = assertEquals(44, pickPercentSize(300, 300))
    @Test fun overflowStepsDown() = assertEquals(22, pickPercentSize(301, 300))
}
