package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.mascot.MascotSetting
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue

class MascotRowTest {
    // The row picks MascotSetting.entries[index], so the labels must stay in enum order.
    @Test fun labelsFollowTheSettingOrder() {
        assertEquals(listOf(MascotSetting.LIVELY, MascotSetting.QUIET, MascotSetting.OFF), MascotSetting.entries)
        assertEquals(listOf("Lively", "Quiet", "Off"), mascotLabels)
    }

    @Test fun theHelpSaysWhatQuietDoes() = assertTrue("Mascot, Quiet: stands still, tips on tap." in SETTINGS_HELP.lines)
}
