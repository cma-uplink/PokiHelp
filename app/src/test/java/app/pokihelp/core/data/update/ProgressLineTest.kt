package app.pokihelp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressLineTest {
    @Test fun knownTotalAndSpeed() {
        assertEquals("12.4 of 18.5 MB · 8s left", progressLine(12_400_000, 18_500_000, 762_500))
    }

    @Test fun unknownTotal() {
        assertEquals("12.4 MB", progressLine(12_400_000, -1, 500_000))
        assertEquals("12.4 MB", progressLine(12_400_000, 0, 500_000))
        assertNull(etaSeconds(12_400_000, -1, 500_000))
    }

    @Test fun zeroSpeed() {
        assertEquals("12.4 of 18.5 MB", progressLine(12_400_000, 18_500_000, 0))
        assertNull(etaSeconds(12_400_000, 18_500_000, 0))
    }

    @Test fun rounding() {
        assertEquals("12.4 of 18.5 MB", progressLine(12_449_999, 18_450_000, 0)) // half up, on whole bytes
        assertEquals("0.0 of 0.1 MB", progressLine(0, 50_000, 0))
        assertEquals(9L, etaSeconds(0, 8_000_001, 1_000_000)) // a part second counts as a whole one
        assertEquals(0L, etaSeconds(20, 10, 1_000)) // past the stated size: nothing left
    }

    @Test fun longWaits() {
        assertEquals(125L, etaSeconds(0, 125_000_000, 1_000_000))
        assertEquals("0.0 of 125.0 MB · 2m 5s left", progressLine(0, 125_000_000, 1_000_000))
        assertEquals("0.0 of 120.0 MB · 2m left", progressLine(0, 120_000_000, 1_000_000))
        assertEquals("0.0 of 3.8 MB · 1h 3m left", progressLine(0, 3_780_000, 1_000))
    }

    @Test fun percent() {
        assertEquals(67, progressPercent(12_400_000, 18_500_000))
        assertEquals(100, progressPercent(20, 10))
        assertNull(progressPercent(5, -1))
    }
}
