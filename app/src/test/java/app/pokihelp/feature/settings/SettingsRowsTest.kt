package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRowsTest {
    @Test fun aboutLineMergesTheReleaseNote() {
        assertEquals("0.14.1. Updates are only available in release builds", aboutLine("0.14.1", updaterEnabled = false))
        assertEquals("0.14.1", aboutLine("0.14.1", updaterEnabled = true))
    }
    /** 328dp of row on a 360dp phone. */
    @Test fun aControlSitsBesideItsLabelWhileBothFit() {
        assertTrue(choiceBeside(328f, 40f, 216f, 1f))
        assertTrue(choiceBeside(328f, 98f, 168f, 1f))
        assertFalse(choiceBeside(260f, 40f, 216f, 1f)) // a split window
    }

    @Test fun largeTextPutsTheControlUnderItsLabel() = assertFalse(choiceBeside(700f, 50f, 216f, 1.3f))

    @Test fun rowsUseTheAppTypography() =
        assertFalse("MaterialTheme.typography" in File("src/main/java/app/pokihelp/feature/settings/SettingsRows.kt").readText())
}
