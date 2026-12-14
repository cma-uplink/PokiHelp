package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.depthForShadow
import org.junit.Assert.assertEquals
import org.junit.Test

class SlabDepthMappingTest {
    @Test fun shadowOffsetsMapToDepthLevels() {
        assertEquals(SlabDepth.None, depthForShadow(0.dp))
        assertEquals(SlabDepth.Low, depthForShadow(2.dp))
        assertEquals(SlabDepth.High, depthForShadow(4.dp))
    }
}
