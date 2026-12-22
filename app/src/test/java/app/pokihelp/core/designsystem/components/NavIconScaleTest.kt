package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavIconScaleTest {
    @Test fun keyIsIconGapBarGapLabel() = assertEquals(32f + 3f + 1f + 3f + 16f, navKeyHeightDp(16f), 0f)

    @Test fun everyKeyFitsTheBarAtTheLabelCap() = assertTrue(navKeyHeightDp(16f * ChromeMaxFontScale) <= 64f - 5f)

    @Test fun railTrimSitsOnTheContentEdge() {
        assertEquals(HorizontalEdge.Right, railTrimEdge(rtl = false))
        assertEquals(HorizontalEdge.Left, railTrimEdge(rtl = true))
    }
}
