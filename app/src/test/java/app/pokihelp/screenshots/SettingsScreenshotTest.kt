package app.pokihelp.screenshots

import app.pokihelp.feature.settings.SettingsContent
import org.junit.Test
import app.pokihelp.feature.settings.SettingsActions
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.feature.settings.SettingsState
import app.pokihelp.feature.settings.offlineStatus

class SettingsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun settings() = snap("settings") {
        SettingsContent(settingsSample, SettingsActions())
    }
}

/** Settings as most phones show it: nothing pending, the pixel sprites saved. */
internal val settingsSample = SettingsState(
    blocks = BlocksState(emptyList()), dataText = "Reg M-D · built 13 Dec", dataStatus = "Live, updated 26 Dec 2026", versionName = "0.2.0",
    pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)),
)
