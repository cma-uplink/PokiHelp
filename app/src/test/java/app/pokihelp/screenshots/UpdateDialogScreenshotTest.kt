package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.designsystem.components.CodeProgressBar
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.update.UpdateDialogActions
import app.pokihelp.feature.update.UpdateDialogBody
import app.pokihelp.feature.update.UpdateDialogState
import app.pokihelp.feature.update.settledState
import org.junit.Test

/** The update pop-up while it downloads and installs, and the loading bar at its ends (0.76.1). */
class UpdateDialogScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun loading() = snap("update_loading") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val release = AppRelease("0.18.0", 1800, "", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0", apkSize = 18_500_000)
            val actions = UpdateDialogActions({}, {}, {}, {}, {}, {}, {}, {}, {})
            for (s in listOf(UpdateDialogState.Downloading(67, "67%", "12.4 of 18.5 MB"), UpdateDialogState.Installing)) PixelDialogSurface { UpdateDialogBody(release, settledState(s), { s }, actions) }
            for (share in listOf(0f, 0.05f, 1f)) CodeProgressBar(share)
        }
    }
}
