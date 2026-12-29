package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.SwitchInsOwnerTest
import app.pokihelp.core.domain.brain.switchIns
import app.pokihelp.feature.teams.page.SwitchInsBlock
import org.junit.Test

/** The Summary's "Switch-ins" row (pivot spec §4) for the owner's team against the top 20, closed and open. */
class PivotScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val report by lazy { switchIns(MetaBrainFixture.brain, SwitchInsOwnerTest.ownerSwampert) }

    @Composable
    private fun Body(content: @Composable () -> Unit) = Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md)) { content() }

    @Test fun switchIns() = snap("pivot_switch_ins") { Body { SwitchInsBlock(report, MetaBrainFixture.brain.data) } }

    @Test fun switchInsOpen() = snap("pivot_switch_ins_open") { Body { SwitchInsBlock(report, MetaBrainFixture.brain.data, startOpen = true) } }
}
