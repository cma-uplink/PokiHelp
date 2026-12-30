package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.styleSet
import app.pokihelp.feature.teams.page.EXACT_GOALS
import app.pokihelp.feature.teams.page.GoalListBody
import app.pokihelp.feature.teams.page.GoalRow
import app.pokihelp.feature.teams.page.MakeSpreadBody
import app.pokihelp.feature.teams.page.SetStyleChoice
import app.pokihelp.feature.teams.page.SetStyleResult
import app.pokihelp.feature.teams.page.SpreadChoices
import app.pokihelp.feature.teams.page.goalRow
import org.junit.Test

/** One-tap styles and "Select all" in "Style and goals" (owner 2026-12-29), on the real engines. */
class SetStyleScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val b = MetaBrainFixture.brain
    private val team = ImproveOwnerTeamTest.ownerTeam
    private val options by lazy { spreadGoals(b, team, SLOT, 50) }
    private val kos by lazy { options.map { it.goal }.filter { goalRow(it) == GoalRow.KO } }

    @Test fun hyperOffense() = snap("set_style") {
        PickerDialogPreview(EXACT_GOALS, look.dark) {
            val made = styleSet(b, team, SLOT, SpreadRole.OFFENSE, keepMoves = false, top = 50)!!
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                SetStyleChoice(0, {}, false) {}
                SetStyleResult(b.data, made, 81.0 to 83.0) {}
            }
        }
    }

    /** The style would cost the team points: the set stays the pick, the new one a choice. */
    @Test fun worseForTheTeam() = snap("set_style_worse") {
        PickerDialogPreview(EXACT_GOALS, look.dark) {
            val made = styleSet(b, team, SLOT, SpreadRole.OFFENSE, keepMoves = false, top = 50)!!
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                SetStyleChoice(0, {}, false) {}
                SetStyleResult(b.data, made, 82.0 to 80.0, worse = true) {}
            }
        }
    }

    @Test fun everyKo() = snap("set_style_all") {
        PickerDialogPreview(EXACT_GOALS, look.dark) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                MakeSpreadBody(b, team, SLOT, SpreadChoices(options, emptyList()), kos, {}, makeSpread(b, team, SLOT, kos), {})
            }
        }
    }

    @Test fun selectAll() = snap("set_style_list") {
        PickerDialogPreview(GoalRow.KO.label, look.dark) { GoalListBody(GoalRow.KO, SpreadChoices(options, emptyList()), kos.take(6), {}, null) {} }
    }

    private companion object { const val SLOT = 4 }
}
