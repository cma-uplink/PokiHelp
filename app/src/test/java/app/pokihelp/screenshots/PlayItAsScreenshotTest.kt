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
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.PlanPair
import app.pokihelp.feature.teams.brainui.AnchorCard
import app.pokihelp.feature.teams.brainui.PlayItAsRow
import app.pokihelp.feature.teams.brainui.RolePlanLines
import org.junit.Test

/** "Play it as" on Build around: the anchor, the four roles, a role that does not suit it, and the lead and back a role gives. */
class PlayItAsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun row() = snap("play_it_as") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AnchorCard(data, "kingambit") {}
            PlayItAsRow(AnchorRole.SWEEP, null) {}
            PlayItAsRow(AnchorRole.SUPPORT, "Kingambit has no support moves") {}
            RolePlanLines(GamePlan("Trick Room", "", emptyList(), listOf(PlanPair(listOf(1, 2), "Farigiraf + Incineroar", "")), PlanPair(listOf(0, 3), "Kingambit + Mega Venusaur", ""), 12, 20))
        }
    }
}
