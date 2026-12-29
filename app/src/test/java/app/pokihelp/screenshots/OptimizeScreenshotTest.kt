package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.GoalState
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.calc.IntoDefenderBody
import app.pokihelp.feature.calc.VsMetaBody
import app.pokihelp.feature.calc.maxDamageView
import app.pokihelp.feature.calc.vsMetaView
import app.pokihelp.feature.teams.page.GoalListBody
import app.pokihelp.feature.teams.page.GoalRow
import app.pokihelp.feature.teams.page.MAKE_SPREAD
import app.pokihelp.feature.teams.page.MakeSpreadBody
import app.pokihelp.feature.teams.page.OPTIMIZE_TEAM
import app.pokihelp.feature.teams.page.OptimizePreviewList
import app.pokihelp.feature.teams.page.OptimizeSetupBody
import app.pokihelp.feature.teams.page.SpreadChoices
import app.pokihelp.feature.teams.page.autoRoles
import org.junit.Test

/**
 * The optimizers (owner 2026-12-27) worked out by the real engine on the bundled usage file: Max damage and Optimize vs meta on the
 * Calc's Damage tab (Camerupt into Mega Charizard Y, a Trick Room Protect set), Optimize vs meta on the team screen for the owner's
 * Trick Room team, and the fixed Make spread for Mega Meganium.
 */
class OptimizeScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Composable
    private fun Body(content: @Composable () -> Unit) =
        // Scrolling, as on the real surfaces: the segmented controls fill a bounded height.
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }

    @Test fun maxDamage() = snap("optimize_max_damage") { Body { IntoDefenderBody(OptimizeFixtures2.maxEruption) {} } }

    @Test fun maxDamageRows() = snap("optimize_max_damage_rows") { Body { IntoDefenderBody(OptimizeFixtures2.maxRockSlide) {} } }

    private fun vsMeta(name: String, mode: Int, open: Boolean = false) = snap(name) {
        Body { VsMetaBody(Result.success(OptimizeFixtures2.vsMeta), { 1f }, 20, {}, mode, {}, keepMoves = false, foesOpen = open) {} }
    }

    @Test fun vsMetaAttack() = vsMeta("optimize_vs_meta_attack", 0)
    @Test fun vsMetaBalanced() = vsMeta("optimize_vs_meta_balanced", 1)
    @Test fun vsMetaBulk() = vsMeta("optimize_vs_meta_bulk", 2)
    @Test fun vsMetaOpen() = vsMeta("optimize_vs_meta_open", 1, open = true)

    @Test fun teamSetup() = snap("optimize_team_setup") {
        PickerDialogPreview(OPTIMIZE_TEAM, look.dark) {
            val team = OptimizeFixtures.ownerTeam
            val autos = autoRoles(OptimizeFixtures.data, team)
            OptimizeSetupBody(OptimizeFixtures.data, team, autos, autos.keys.associateWith { RoleChoice.AUTO }, emptySet(), 20, {}, { _, _ -> }, {}) {}
        }
    }

    @Test fun teamPreviewBeats() = snap("optimize_team_beats") {
        OptimizePreviewList(OptimizeFixtures2.team, OptimizeFixtures.data, emptySet(), { _, _ -> }, 0, {}, tableRows = 6)
    }

    @Test fun teamPreviewSurvives() = snap("optimize_team_survives") {
        OptimizePreviewList(OptimizeFixtures2.team, OptimizeFixtures.data, emptySet(), { _, _ -> }, 1, {}, tableRows = 6)
    }

    @Test fun makeSpread() = snap("optimize_makespread") {
        PickerDialogPreview(MAKE_SPREAD, look.dark) {
            val s = OptimizeFixtures2.spread
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                MakeSpreadBody(MetaBrainFixture.brain, s.team, 0, SpreadChoices(s.options, emptyList()), s.chosen, {}, s.made, {})
            }
        }
    }

    @Test fun makeSpreadList() = snap("optimize_makespread_list") {
        PickerDialogPreview("Survive", look.dark) {
            val s = OptimizeFixtures2.spread
            GoalListBody(GoalRow.SURVIVE, SpreadChoices(s.options, emptyList()), s.chosen, {}, {}, {})
        }
    }
}

/** The worked examples, computed once for every look. */
internal object OptimizeFixtures2 {
    private val data = OptimizeFixtures.data
    val maxEruption by lazy { maxDamageView(data, OptimizeFixtures.vsZard(OptimizeFixtures.camerupt)) }
    val maxRockSlide by lazy {
        maxDamageView(data, OptimizeFixtures.vsZard(OptimizeFixtures.camerupt.copy(moveId = "rockslide", setMoves = listOf("rockslide", "eruption", "earthpower", "protect"))))
    }
    val vsMeta by lazy {
        vsMetaView(data, OptimizeFixtures.vsZard(OptimizeFixtures.camerupt).copy(trickRoom = true), BestUsage(OptimizeFixtures.usage, "Battle data", "22 Dec 2026"), 20)!!
    }
    val team by lazy { optimizeTeam(data, OptimizeFixtures.ownerTeam, (0..5).associateWith { RoleChoice.AUTO }, OptimizeFixtures.top(20)) }

    class Spread(val options: List<app.pokihelp.core.domain.brain.GoalOption>, val chosen: List<SpreadGoal>, val made: app.pokihelp.core.domain.brain.MadeSpread?, val team: List<TeamSlot>)

    /** Mega Meganium at 0 Speed on the owner's Trick Room team (the 0.43.0 report): one reachable survive goal, one met Speed goal, one met KO. */
    val spread by lazy {
        val b = MetaBrainFixture.brain
        val team = OptimizeFixtures.ownerTeam.toMutableList().also { it[0] = it[0].copy(nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0)) }.toList()
        val options = spreadGoals(b, team, 0, 20)
        val chosen = listOfNotNull(
            options.firstOrNull { it.goal is SpreadGoal.Survive && it.state == GoalState.REACH }?.goal,
            options.firstOrNull { it.goal is SpreadGoal.Outspeed && it.state == GoalState.MET }?.goal,
            options.firstOrNull { it.goal is SpreadGoal.Ko && it.state == GoalState.MET }?.goal,
        )
        Spread(options, chosen, makeSpread(b, team, 0, chosen), team)
    }
}
