package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ChromeTextScaleTest {
    @Test fun followsTheUserScaleUpToTheCap() {
        assertEquals(1f, chromeTextScale(0.85f), 0f)
        assertEquals(1f, chromeTextScale(1f), 0f)
        assertEquals(1f, chromeTextScale(ChromeMaxFontScale), 0f)
    }

    @Test fun rendersAtTheCapAboveIt() {
        // Effective size = sp × fontScale × k, so above the cap it equals sp × 1.15.
        for (fs in listOf(1.3f, 1.5f, 2f)) assertEquals(ChromeMaxFontScale, fs * chromeTextScale(fs), 1e-5f)
    }

    @Test fun scalesOnlyTheSilkscreenStyles() {
        val d = PokiTypography.Default
        val k = chromeTextScale(1.3f)
        val t = d.withChromeScale(k)
        assertEquals(16f * k, t.pixel16.fontSize.value, 1e-4f)
        assertEquals(32f * k, t.pixel24Bold.lineHeight.value, 1e-4f)
        assertEquals(48f * k, t.pixel48.fontSize.value, 1e-4f)
        assertEquals(d.body, t.body)
        assertEquals(d.number22, t.number22)
        assertEquals(d.cardTitle, t.cardTitle)
        assertSame(d, d.withChromeScale(1f))
    }
}
