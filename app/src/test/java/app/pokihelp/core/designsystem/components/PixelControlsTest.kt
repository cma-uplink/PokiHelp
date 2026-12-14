package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PixelControlsTest {
    @Test fun switchKnobSitsAtEitherEnd() {
        assertEquals(4f, switchKnobX(false, 40f, 16f, 4f), 0f)
        assertEquals(20f, switchKnobX(true, 40f, 16f, 4f), 0f)
    }

    @Test fun sliderValueFollowsTheTouchAndClamps() {
        assertEquals(0, sliderValueAt(0f, 116f, 16f, 32, rtl = false))
        assertEquals(16, sliderValueAt(58f, 116f, 16f, 32, rtl = false))
        assertEquals(32, sliderValueAt(200f, 116f, 16f, 32, rtl = false))
        assertEquals(32, sliderValueAt(-50f, 116f, 16f, 32, rtl = true))
    }

    @Test fun thumbAndTouchAgreeOnEveryValue() {
        for (rtl in listOf(false, true)) for (v in 0..32) {
            val centre = sliderThumbX(v, 32, 116f, 16f, rtl) + 8f
            assertEquals("rtl=$rtl v=$v", v, sliderValueAt(centre, 116f, 16f, 32, rtl))
        }
    }

    @Test fun rtlMirrorsTheThumb() {
        assertEquals(100f, sliderThumbX(0, 32, 116f, 16f, rtl = true), 0f)
        assertEquals(0f, sliderThumbX(32, 32, 116f, 16f, rtl = true), 0f)
    }

    @Test fun indeterminateChunkWalksAndWraps() {
        assertEquals(0, progressChunkStart(0, 10))
        assertEquals(7, progressChunkStart(7, 10))
        assertEquals(0, progressChunkStart(8, 10))
        assertEquals(0, progressChunkStart(5, 2))
    }
}
