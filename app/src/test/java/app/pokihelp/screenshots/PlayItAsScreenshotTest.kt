package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.teams.brainui.AnchorHeader
import app.pokihelp.feature.teams.brainui.PlayItAs
import org.junit.Test

/** "Play it as" on Build around: the anchor, the four roles, and a role that does not suit it. */
class PlayItAsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun row() = snap("play_it_as") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AnchorHeader(data, "kingambit", null) {}
            PlayItAs(AnchorRole.SWEEP, null, {})
            PlayItAs(AnchorRole.SUPPORT, "Kingambit has no support moves", {})
        }
    }
}
