package app.pokihelp.core.designsystem.components

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PixelControlsTest {
    @Test fun switchKnobSitsAtEitherEnd() {
        assertEquals(4f, switchKnobX(false, 44f, 18f, 4f), 0f)
        assertEquals(22f, switchKnobX(true, 44f, 18f, 4f), 0f)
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

    @Test fun theCodeIsMixedAndRunsOn() {
        for (row in 0..1) {
            val ones = (-200..200).count { isOne(row, it) }
            assertEquals(200.0, ones.toDouble(), 60.0) // neither nearly all 0 nor nearly all 1
            assertEquals(true, codeShift(row, 5) > codeShift(row, 4))
        }
    }

    @Test fun reducedMotionStillMovesTheCodeJustSlower() {
        // Parked in the middle, the update's Installing bar looked frozen on phones with animations off.
        assertEquals(120L, progressFrameMs(reduced = false))
        assertEquals(500L, progressFrameMs(reduced = true))
    }

    @Test fun arrowsStepByOneAndPagesByFour() {
        assertEquals(11, sliderKeyValue(Key.DirectionRight, 10, 32, rtl = false))
        assertEquals(9, sliderKeyValue(Key.DirectionLeft, 10, 32, rtl = false))
        assertEquals(14, sliderKeyValue(Key.PageUp, 10, 32, rtl = false))
        assertEquals(6, sliderKeyValue(Key.PageDown, 10, 32, rtl = false))
    }

    @Test fun keysClampMirrorInRtlAndIgnoreOtherKeys() {
        assertEquals(32, sliderKeyValue(Key.PageUp, 30, 32, rtl = false))
        assertEquals(0, sliderKeyValue(Key.PageDown, 2, 32, rtl = false))
        assertEquals(9, sliderKeyValue(Key.DirectionRight, 10, 32, rtl = true))
        assertEquals(11, sliderKeyValue(Key.DirectionLeft, 10, 32, rtl = true))
        assertNull(sliderKeyValue(Key.Enter, 10, 32, rtl = false))
    }

    @Test fun switchKnobMirrorsInRtl() {
        assertEquals(22f, switchKnobX(false, 44f, 18f, 4f, rtl = true), 0f)
        assertEquals(4f, switchKnobX(true, 44f, 18f, 4f, rtl = true), 0f)
    }
}
