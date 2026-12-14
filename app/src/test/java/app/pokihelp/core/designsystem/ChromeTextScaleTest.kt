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

    /** Spec §1: the 1.15 cap applies to label, eyebrow and title; headline, display and body follow the full user scale. */
    @Test fun scalesOnlyTheChromeStyles() {
        val d = PokiTypography.Default
        val k = chromeTextScale(1.3f)
        val t = d.withChromeScale(k)
        assertEquals(14f * k, t.label.fontSize.value, 1e-4f)
        assertEquals(16f * k, t.label.lineHeight.value, 1e-4f)
        assertEquals(13f * k, t.eyebrow.fontSize.value, 1e-4f)
        assertEquals(22f * k, t.title.fontSize.value, 1e-4f)
        assertEquals(28f * k, t.title.lineHeight.value, 1e-4f)
        assertEquals(d.label.letterSpacing, t.label.letterSpacing) // em tracking follows the scaled size by itself
        assertEquals(d.headline, t.headline)
        assertEquals(d.display, t.display)
        assertEquals(d.body, t.body)
        assertEquals(d.number22, t.number22)
        assertEquals(d.cardTitle, t.cardTitle)
        assertSame(d, d.withChromeScale(1f))
    }
}
