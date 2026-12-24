package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Item 16: after a swap the two side tiles criss-cross to their new places in whole steps.
class SwapCrossTest {
    @Test fun theyStartOnTheOtherSide() {
        assertEquals(200f to 0f, crissCross(0f, 200f, 8f, attacker = true, rtl = false))
        assertEquals(-200f to 0f, crissCross(0f, 200f, 8f, attacker = false, rtl = false))
    }

    @Test fun halfWayTheyPassOverAndUnder() {
        assertEquals(100f to -8f, crissCross(0.5f, 200f, 8f, attacker = true, rtl = false))
        assertEquals(-100f to 8f, crissCross(0.5f, 200f, 8f, attacker = false, rtl = false))
    }

    @Test fun theyLandInPlace() = assertEquals(0f to 0f, crissCross(1f, 200f, 8f, attacker = true, rtl = false))

    @Test fun movesInWholeSteps() = assertEquals(crissCross(0.26f, 200f, 8f, true, false), crissCross(0.5f, 200f, 8f, true, false))

    @Test fun rightToLeftMirrors() = assertEquals(-200f to 0f, crissCross(0f, 200f, 8f, attacker = true, rtl = true))

    @Test fun onlyAMirroredPairIsASwap() {
        assertTrue(swapLanded("garchomp" to "incineroar", "incineroar" to "garchomp"))
        assertFalse(swapLanded("garchomp" to "incineroar", "garchomp" to "rillaboom"))
        assertFalse(swapLanded("garchomp" to "garchomp", "garchomp" to "garchomp"))
    }
}
