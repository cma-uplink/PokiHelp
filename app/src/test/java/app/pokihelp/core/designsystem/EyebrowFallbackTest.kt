package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class EyebrowFallbackTest {
    private val e = PokiTypography.Default.eyebrow

    @Test fun shortEyebrowKeepsThePixelFace() {
        assertEquals(PokiFonts.DepartureMono, eyebrowStyleFor(1.0f, e, "MY TEAMS").fontFamily)
    }

    @Test fun longFolderNameFallsBackToInter() {
        val s = eyebrowStyleFor(1.0f, e, "MY VERY LONG FOLDER NAME HERE!!".take(30))
        assertEquals(PokiFonts.Inter, s.fontFamily)
        assertEquals(e.fontSize, s.fontSize)
    }

    @Test fun scaleRulesStillApplyToTheFallback() {
        assertEquals(e.fontSize.value * 1.3f, eyebrowStyleFor(2.0f, e, "A FOLDER NAME THAT IS LONG").fontSize.value * 2.0f, 0.01f)
    }
}
