package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SkeletonFramesTest {
    @Test fun bandStepsAQuarterPerFrameAndWraps() {
        assertEquals(0f, skeletonBandStart(0), 0f)
        assertEquals(0.25f, skeletonBandStart(1), 0f)
        assertEquals(0.75f, skeletonBandStart(3), 0f)
        assertEquals(0f, skeletonBandStart(4), 0f)
    }
}
