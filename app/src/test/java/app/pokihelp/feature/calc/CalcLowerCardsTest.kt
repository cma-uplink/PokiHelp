package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lower cards : Pro's item swaps caption. */
class CalcLowerCardsTest {
    @Test fun itemSwapsSayWhoseItemWhenDefenderIsOpen() {
        assertNull(itemSwapsCaption(CalcSide.ATTACKER, "Garchomp", "Earthquake"))
        assertEquals("For Garchomp's Earthquake", itemSwapsCaption(CalcSide.DEFENDER, "Garchomp", "Earthquake"))
    }
}
