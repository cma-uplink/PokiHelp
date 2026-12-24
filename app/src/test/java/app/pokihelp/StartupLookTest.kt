package app.pokihelp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StartupLookTest {
    @Test fun theSplashWaitsForTheLookAndTheFirstRunAnswer() {
        assertFalse(splashMayEnd(lookKnown = false, firstRunKnown = false, nowMs = 0, holdUntilMs = 1_000))
        assertFalse(splashMayEnd(lookKnown = true, firstRunKnown = false, nowMs = 0, holdUntilMs = 1_000))
        assertFalse(splashMayEnd(lookKnown = false, firstRunKnown = true, nowMs = 0, holdUntilMs = 1_000))
        assertTrue(splashMayEnd(lookKnown = true, firstRunKnown = true, nowMs = 0, holdUntilMs = 1_000))
    }

    @Test fun theCapEndsTheHoldWhateverIsMissing() {
        assertTrue(splashMayEnd(lookKnown = false, firstRunKnown = false, nowMs = 1_000, holdUntilMs = 1_000))
    }

    @Test fun theFallbackLookIsTheSettingsDefault() {
        assertEquals(StartupLook(app.pokihelp.core.data.ThemeMode.SYSTEM, app.pokihelp.core.data.BattleFormat.DOUBLES), StartupLook.DEFAULT)
    }

    // Source scans: the UI paints its first frame with the saved look, and MainActivity holds the splash until it may end.
    private fun src(path: String) = listOf(File("src/main/java/app/pokihelp/$path"), File("app/src/main/java/app/pokihelp/$path")).first { it.exists() }.readText()

    @Test fun theUiStartsFromTheSavedLookNotTheDefaults() {
        val ui = src("ui/PokiHelpAppUi.kt")
        assertTrue(ui.contains("prefs.themeMode.collectAsStateWithLifecycle(initialLook.theme)"))
        assertTrue(ui.contains("prefs.format.collectAsStateWithLifecycle(initialLook.format)"))
    }

    @Test fun mainActivityHoldsTheFirstDraw() {
        val activity = src("MainActivity.kt")
        assertTrue(activity.contains("addOnPreDrawListener"))
        assertTrue(activity.contains("splashMayEnd("))
    }
}
