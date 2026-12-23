package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.chromeTextScale
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.withChromeScale
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderTitleStyleTest {
    /** The sizes as drawn are sp times the font scale, so comparing sp compares what the eye sees. */
    private fun check(fontScale: Float) {
        val t = PokiTypography.Default.withChromeScale(chromeTextScale(fontScale))
        val title = headerTitleStyle(t.label.forLabel("Tips for this slot"), t.body)
        assertTrue("title ${title.fontSize} vs subtitle ${t.body.fontSize} at $fontScale", title.fontSize.value >= t.body.fontSize.value)
    }

    @Test fun theTitleIsNeverSmallerThanTheSubtitleAtNormalScale() = check(1.0f)
    @Test fun theTitleIsNeverSmallerThanTheSubtitleAtOnePointThree() = check(1.3f)
}
