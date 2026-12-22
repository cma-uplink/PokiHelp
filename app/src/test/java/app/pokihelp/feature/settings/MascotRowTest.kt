package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.mascot.MascotSetting
import org.junit.Assert.assertEquals
import org.junit.Test

class MascotRowTest {
    // The row picks MascotSetting.entries[index], so the labels must stay in enum order.
    @Test fun labelsFollowTheSettingOrder() {
        assertEquals(listOf(MascotSetting.LIVELY, MascotSetting.QUIET, MascotSetting.OFF), MascotSetting.entries)
        assertEquals(listOf("Lively", "Quiet", "Off"), mascotLabels)
    }

    @Test fun subtitleSaysWhatQuietDoes() = assertEquals("Quiet: blinks only, tips on tap", MASCOT_ROW_SUBTITLE)
}
