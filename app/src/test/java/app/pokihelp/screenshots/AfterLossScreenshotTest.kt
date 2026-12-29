package app.pokihelp.screenshots

import app.pokihelp.feature.ranked.LossRead
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.feature.ranked.AfterLossBody
import org.junit.Test

/** "Fix what beat you" on a lost match: the worst foe, no bad matchup, and a match that could not be read. */
class AfterLossScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun afterLoss() = snap("after_loss") {
        val foe = memberFacts(BrainFixtures.data, MetaBrainFixture.usualSets.getValue("sneasler"))!!
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AfterLossBody(LossRead(LossReport(foe, 3, 4, null), searching = false), edited = true)
            AfterLossBody(LossRead(LossReport(null, 0, 4, null), searching = false), edited = false)
            AfterLossBody(LossRead(searching = false, failed = true), edited = false)
        }
    }
}
