package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class EyebrowFallbackTest {
    private val e = PokiTypography.Default.eyebrow

    /** A short eyebrow keeps the role's own face: pixel with [PixelChrome], else the body face. */
    @Test fun shortEyebrowKeepsTheRoleFace() {
        assertEquals(if (PixelChrome) AppFont.Pixel else AppFont.Body, eyebrowStyleFor(1.0f, e, "MY TEAMS").fontFamily)
        assertEquals(e, eyebrowStyleFor(1.0f, e, "MY TEAMS"))
    }

    @Test fun longFolderNameFallsBackToInter() {
        val s = eyebrowStyleFor(1.0f, e, "MY VERY LONG FOLDER NAME HERE!!".take(30))
        assertEquals(AppFont.Body, s.fontFamily)
        assertEquals(e.fontSize, s.fontSize)
    }

    @Test fun scaleRulesStillApplyToTheFallback() {
        assertEquals(e.fontSize.value * 1.3f, eyebrowStyleFor(2.0f, e, "A FOLDER NAME THAT IS LONG").fontSize.value * 2.0f, 0.01f)
    }
}
