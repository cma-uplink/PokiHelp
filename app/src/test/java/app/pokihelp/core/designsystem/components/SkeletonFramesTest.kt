package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test
import androidx.compose.ui.graphics.luminance

class SkeletonFramesTest {
    @Test fun bandStepsAQuarterPerFrameAndWraps() {
        assertEquals(0f, skeletonBandStart(0), 0f)
        assertEquals(0.25f, skeletonBandStart(1), 0f)
        assertEquals(0.75f, skeletonBandStart(3), 0f)
        assertEquals(0f, skeletonBandStart(4), 0f)
    }

    @Test fun bandIsLighterThanTheBlockInBothThemes() {
        for ((c, dark) in listOf(app.pokihelp.core.designsystem.PokiLightColors to false, app.pokihelp.core.designsystem.PokiDarkColors to true)) {
            val band = skeletonBand(c.surfaceContainerHighest, c.surfaceContainerHigh, c.onSurface, dark)
            org.junit.Assert.assertTrue("dark=$dark", band.luminance() > c.surfaceContainerHighest.luminance())
        }
    }
}
