package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRowsTest {
    @Test fun aboutLineMergesTheReleaseNote() {
        assertEquals("Version 0.14.1. Updates are only available in release builds", aboutLine("0.14.1", updaterEnabled = false))
        assertEquals("Version 0.14.1", aboutLine("0.14.1", updaterEnabled = true))
    }
    @Test fun buttonSitsBesideTheTextWhenTheTextKeeps160() {
        assertTrue(actionBeside(355f, 80f, 1f))    // 411dp phone: card inner 355
        assertTrue(actionBeside(304f, 100f, 1f))   // 360dp, "Download now"
    }
    @Test fun buttonGoesUnderWhenTheTextWouldShrink() {
        assertFalse(actionBeside(304f, 110f, 1f))
        assertFalse(actionBeside(304f, 92f, 1.3f))
    }
    @Test fun comingLaterKeepsBothFeatures() = assertEquals(
        listOf("Notifications: regulation and data alerts", "Backup & sync: keep your teams across devices"), COMING_LATER_LINES)
    @Test fun rowsUseTheAppTypography() =
        assertFalse("MaterialTheme.typography" in File("src/main/java/app/pokihelp/feature/settings/SettingsRows.kt").readText())
}
