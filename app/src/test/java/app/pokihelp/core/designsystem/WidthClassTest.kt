package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WidthClassTest {
    @Test fun thresholds() {
        assertEquals(WidthClass.Compact, widthClassFor(320.dp))
        assertEquals(WidthClass.Compact, widthClassFor(599.dp))
        assertEquals(WidthClass.Compact, widthClassFor(599.9.dp))
        assertEquals(WidthClass.Medium, widthClassFor(600.dp))
        assertEquals(WidthClass.Medium, widthClassFor(839.dp))
        assertEquals(WidthClass.Expanded, widthClassFor(840.dp))
        assertEquals(WidthClass.Expanded, widthClassFor(1280.dp))
    }

    @Test fun narrowWindowBelow360() {
        assertEquals(true, isNarrowWindow(320.dp))
        assertEquals(true, isNarrowWindow(359.9.dp))
        assertEquals(false, isNarrowWindow(360.dp))
        assertEquals(false, isNarrowWindow(411.dp))
    }
}
