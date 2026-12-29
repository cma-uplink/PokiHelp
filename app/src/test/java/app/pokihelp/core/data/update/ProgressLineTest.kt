package app.pokihelp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressLineTest {
    @Test fun knownTotal() = assertEquals("12.4 of 18.5 MB", progressLine(12_400_000, 18_500_000))

    @Test fun unknownTotal() {
        assertEquals("12.4 MB", progressLine(12_400_000, -1))
        assertEquals("12.4 MB", progressLine(12_400_000, 0))
    }

    @Test fun rounding() {
        assertEquals("12.4 of 18.5 MB", progressLine(12_449_999, 18_450_000)) // half up, on whole bytes
        assertEquals("0.0 of 0.1 MB", progressLine(0, 50_000))
    }

    @Test fun percent() {
        assertEquals(67, progressPercent(12_400_000, 18_500_000))
        assertEquals(100, progressPercent(20, 10))
        assertNull(progressPercent(5, -1))
    }
}
