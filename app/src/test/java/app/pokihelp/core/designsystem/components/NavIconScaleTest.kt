package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class NavIconScaleTest {
    /** The rail's keys: 64dp with 4dp between; in landscape, where five of those do not fit, 66dp without a gap. */
    @Test fun railKeysFitTheWindow() {
        assertEquals(64.dp to 4.dp, railKey(800.dp, 5))
        assertEquals(66.dp to 0.dp, railKey(336.dp, 5))
    }

    @Test fun railTrimSitsOnTheContentEdge() {
        assertEquals(HorizontalEdge.Right, railTrimEdge(rtl = false))
        assertEquals(HorizontalEdge.Left, railTrimEdge(rtl = true))
    }
}
