package app.pokihelp.feature.calc

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcLayoutTest {
    // Hero ends at 600 px, switch starts at 700 px, pinned verdict is 160 px tall.
    @Test fun theResultLinePinsWhenTheNumberHasLeftTheTop() {
        assertFalse(pinned(0, 110, pro = false))
        assertFalse(pinned(109, 110, pro = false))
        assertTrue(pinned(110, 110, pro = false))
    }

    @Test fun proNeverPins() = assertFalse(pinned(5000, 110, pro = true))
}
