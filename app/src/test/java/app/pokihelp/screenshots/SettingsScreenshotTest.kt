package app.pokihelp.screenshots

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.SettingsContent
import app.pokihelp.feature.settings.offlineStatus
import org.junit.Test

class SettingsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun settings() = snap("settings") {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "Reg M-D · built 13 Dec", DataCheckState.Idle, UpdateState.Idle, true, "0.2.0",
            {}, {}, {}, {},
            reducedMotion = false, onReducedMotion = {},
            haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)), onDownloadPictures = {},
            onOpenUpdate = {},
        )
    }
}
