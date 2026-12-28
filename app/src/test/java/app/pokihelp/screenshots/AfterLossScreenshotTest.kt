package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.feature.ranked.AfterLossBody
import app.pokihelp.feature.ranked.AfterLossRow
import org.junit.Test

/** "Fix what beat you" on a lost match (0.51.0): the row before and after Apply, then the sheet with a fix, none, and no bad matchup. */
class AfterLossScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun afterLoss() = snap("after_loss") {
        val slots = ImproveOwnerTeamTest.ownerTeam
        val foe = memberFacts(BrainFixtures.data, MetaBrainFixture.usualSets.getValue("sneasler"))!!
        val change = Change(4, ChangeKind.SET, "Heatran", "Protect", "Flash Cannon", "") { it }
        val fix = MatchupFix(change, "Fixes Sneasler: 2HKO with Flash Cannon, its Close Combat needs 3 hits", "You lose Protect", 82.4, 81.9)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AfterLossRow("This version: 6-2. Before: 9-7.", null, {}) {}
            AfterLossRow("This version: 6-2. Before: 9-7.", fix.line, {}) {}
            AfterLossBody(LossReport(foe, 3, 4, fix), failed = false, edited = true, BrainFixtures.data, slots)
            AfterLossBody(LossReport(foe, 3, 4, null), failed = false, edited = false, BrainFixtures.data, slots)
            AfterLossBody(LossReport(null, 0, 4, null), failed = false, edited = false, BrainFixtures.data, slots)
        }
    }
}
