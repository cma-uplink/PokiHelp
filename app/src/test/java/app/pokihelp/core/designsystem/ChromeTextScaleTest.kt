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
        // Effective size = sp × fontScale × k, so above the cap it equals sp × 1.3, the design's largest.
        for (fs in listOf(1.3f, 1.5f, 2f)) assertEquals(ChromeMaxFontScale, fs * chromeTextScale(fs), 1e-5f)
    }

    /** The 1.3 cap applies to label, tag, eyebrow and title; headline, display and body follow the full user scale. */
    @Test fun scalesOnlyTheChromeStyles() {
        val d = PokiTypography.Default
        val k = chromeTextScale(2f)
        val t = d.withChromeScale(k)
        assertEquals(13f * k, t.label.fontSize.value, 1e-4f)
        assertEquals(15f * k, t.label.lineHeight.value, 1e-4f)
        assertEquals(13f * k, t.tag.fontSize.value, 1e-4f)
        assertEquals(15f * k, t.tag.lineHeight.value, 1e-4f)
        assertEquals(13f * k, t.pixelTag.fontSize.value, 1e-4f)
        assertEquals(d.eyebrow, t.eyebrow) // eyebrow has its own 1.3x rule (eyebrowStyle)
        assertEquals(18f * k, t.title.fontSize.value, 1e-4f)
        assertEquals(22f * k, t.title.lineHeight.value, 1e-4f)
        assertEquals(d.label.letterSpacing, t.label.letterSpacing) // em tracking follows the scaled size by itself
        assertEquals(d.headline, t.headline)
        assertEquals(d.display, t.display)
        assertEquals(d.body, t.body)
        assertEquals(d.numberDense, t.numberDense)
        assertEquals(d.cardTitle, t.cardTitle)
        assertSame(d, d.withChromeScale(1f))
    }

    /** Eyebrows follow the user scale to 1.3x like the rest of the chrome, so section headers grow with the setting. */
    @Test fun eyebrowStopsAtOnePointThree() {
        val e = PokiTypography.Default.eyebrow
        // Rendered size = sp x fontScale; at 2.0 it is capped at 1.3x the base.
        assertEquals(e.fontSize.value * 1.3f, eyebrowStyle(2.0f, e).fontSize.value * 2.0f, 0.01f)
        assertEquals(e.fontSize.value * 1.2f, eyebrowStyle(1.2f, e).fontSize.value * 1.2f, 0.01f)
        assertEquals(e.fontSize, eyebrowStyle(1.3f, e).fontSize)
        assertEquals(e.fontSize, eyebrowStyle(1.0f, e).fontSize)
    }

    /** Spec F3: tab labels follow the scale to 1.3x; at or below 1.15x the pixel face as written, above it Inter 600 caps. */
    @Test fun tabLabelsSwitchToInterCapsAboveTheChromeCap() {
        val l = PokiTypography.Default.pixelTag
        for (fs in listOf(1.0f, 1.15f)) {
            val (text, style) = tabLabel(fs, l, "Stats")
            assertEquals("Stats", text)
            assertEquals(AppFont.Pixel, style.fontFamily)
            assertEquals(l.fontSize, style.fontSize)
        }
        val (caps, inter) = tabLabel(1.2f, l, "Stats")
        assertEquals("STATS", caps)
        assertEquals(AppFont.Body, inter.fontFamily)
        assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, inter.fontWeight)
        // Rendered size = sp x fontScale: follows the scale to 1.3x, then stops.
        assertEquals(l.fontSize.value * 1.3f, tabLabel(1.3f, l, "Stats").second.fontSize.value * 1.3f, 0.01f)
        assertEquals(l.fontSize.value * 1.3f, tabLabel(2.0f, l, "Stats").second.fontSize.value * 2.0f, 0.01f)
        // A label too long for the pixel face is Inter at every scale.
        assertEquals(AppFont.Body, tabLabel(1.0f, l, "Most used moves").second.fontFamily)
    }

    /** UI audit A2: the tab row's own tag is the body face, so tabs are the words as written at every scale (no caps). */
    @Test fun bodyTabLabelsStayAsWritten() {
        val l = PokiTypography.Default.tag
        for (fs in listOf(1.0f, 1.15f, 1.3f, 2.0f)) {
            val (text, style) = tabLabel(fs, l, "Stats")
            assertEquals("Stats", text)
            assertEquals(AppFont.Body, style.fontFamily)
        }
        assertEquals(l.fontSize.value * 1.3f, tabLabel(2.0f, l, "Stats").second.fontSize.value * 2.0f, 0.01f)
    }

    /** Up to the cap the eyebrow is the body face unless [PixelChrome] keeps it pixel; above the cap it is always the body face 600. */
    @Test fun eyebrowSwitchesFaceAboveChromeCap() {
        val e = PokiTypography.Default.eyebrow
        assertEquals(if (PixelChrome) AppFont.Pixel else AppFont.Body, eyebrowStyle(1.15f, e).fontFamily)
        assertEquals(AppFont.Body, eyebrowStyle(1.2f, e).fontFamily)
        assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, eyebrowStyle(1.2f, e).fontWeight)
    }
}
