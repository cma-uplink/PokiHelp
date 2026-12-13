package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun oneDecimal() = assertEquals("63.8%", formatPercent(63.8))
    @Test fun zeroIsPlain() = assertEquals("0%", formatPercent(0.0))
    @Test fun wholeNumberDropsDecimal() = assertEquals("50%", formatPercent(50.0))
    @Test fun roundsToOneDecimal() = assertEquals("12.3%", formatPercent(12.34))
}
