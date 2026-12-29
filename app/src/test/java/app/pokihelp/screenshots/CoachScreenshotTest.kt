package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.ShiftSnapshot
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.metaShiftNote
import app.pokihelp.core.domain.brain.setFixChange
import app.pokihelp.core.domain.brain.shiftFix
import app.pokihelp.core.domain.brain.shiftSnapshot
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.brain.teamSetCheck
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.battle.MetaCheckContent
import app.pokihelp.feature.battle.PlannerActions
import app.pokihelp.feature.battle.PlannerContent
import app.pokihelp.feature.battle.PlannerUiState
import app.pokihelp.feature.battle.metaCheckState
import app.pokihelp.feature.battle.planNotes
import app.pokihelp.feature.battle.sixSlots
import app.pokihelp.feature.battle.teamsToCheck
import app.pokihelp.feature.battle.topMatchups
import app.pokihelp.feature.teams.page.CORES_TITLE
import app.pokihelp.feature.teams.page.GamePlanBlock
import app.pokihelp.feature.teams.page.ImproveBody
import app.pokihelp.feature.teams.page.MAKE_SPREAD
import app.pokihelp.feature.teams.page.MakeSpreadBody
import app.pokihelp.feature.teams.page.MetaShiftBlock
import app.pokihelp.feature.teams.page.PlanExtras
import app.pokihelp.feature.teams.page.ProvenCoresBody
import app.pokihelp.feature.teams.page.SetCheckBody
import app.pokihelp.feature.teams.page.ShiftShown
import app.pokihelp.feature.teams.page.SlotCheck
import app.pokihelp.feature.teams.page.SpreadChoices
import app.pokihelp.feature.teams.page.coresSource
import app.pokihelp.feature.teams.page.gamePlanSource
import app.pokihelp.feature.teams.page.setCheckSource
import app.pokihelp.feature.teams.page.styleCores
import app.pokihelp.feature.teams.teamRoster
import org.junit.Test

/**
 * Team coach (wave 2, 2026-12-27): every new surface for the owner's Reg M-D team (Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf,
 * Heatran, Primarina), worked out by the real brain on the bundled usage and tournament files, as the app does.
 */
class CoachScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Composable
    private fun Body(content: @Composable () -> Unit) =
        Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }

    @Test fun gamePlan() = snap("coach_game_plan") {
        Body {
            GamePlanBlock(CoachFixtures.plan, emptyList(), false, PlanExtras(), gamePlanSource(CoachFixtures.plan, CoachFixtures.brain.context.threatSource()))
        }
    }

    @Test fun gamePlanOpen() = snap("coach_game_plan_open") { Body { GamePlanBlock(CoachFixtures.plan, emptyList(), false, PlanExtras(), gamePlanSource(CoachFixtures.plan, CoachFixtures.brain.context.threatSource()), startOpen = true) } }

    @Test fun bringFour() = snap("coach_bring_four") { PlannerContent(CoachFixtures.data, CoachFixtures.planner, object : PlannerActions {}, CoachFixtures.roster) }

    @Test fun metaCheck() = snap("coach_meta_check") { MetaCheckContent(CoachFixtures.data, CoachFixtures.metaCheck) {} }

    @Test fun setCheck() = snap("coach_set_check") { Body { SetCheckBody(SlotCheck(CoachFixtures.flags, emptyList(), setCheckSource(CoachFixtures.brain))) {} } }

    @Test fun improveSetFixes() = snap("coach_improve_set_fixes") {
        Body { ImproveBody(CoachFixtures.fixes, emptySet(), emptySet(), CoachFixtures.fixes.after, null, { _, _ -> }, { _, _ -> }, {}, {}) }
    }

    @Test fun makeSpread() = snap("coach_make_spread") {
        PickerDialogPreview(MAKE_SPREAD, look.dark) {
            val s = CoachFixtures.spread
            Column(Modifier.padding(16.dp)) { MakeSpreadBody(CoachFixtures.brain, CoachFixtures.owner, s.slot, SpreadChoices(s.options, emptyList()), s.chosen, {}, s.made, {}) }
        }
    }

    @Test fun provenCores() = snap("coach_proven_cores") {
        PickerDialogPreview(CORES_TITLE, look.dark) { ProvenCoresBody(CoachFixtures.cores, CoachFixtures.coresSource, CoachFixtures.data) {} }
    }

    @Test fun metaShift() = snap("coach_meta_shift") {
        Body { MetaShiftBlock(CoachFixtures.shift, "Live ranks: ${CoachFixtures.brain.context.threatSource().line}", startOpen = true) {} }
    }
}

/** The owner's team through every coach surface, worked out once per run. */
private object CoachFixtures {
    val data = BrainFixtures.data
    val brain: DefaultTeamBrain = MetaBrainFixture.brain
    val owner = ImproveOwnerTeamTest.ownerTeam
    private val foe = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
    private val mine = Team("owner", "Owner's team", owner)
    private val them = Team("foe", "27-0 ladder team", foe)
    val roster by lazy { teamRoster(data) }

    val plan by lazy { gamePlan(brain, owner)!! }

    val planner: PlannerUiState by lazy {
        val theirs = sixSlots(foe)
        val index = theirs.indices.filter { theirs[it].speciesId != null }
        val foes = index.map(theirs::get)
        val bring = brain.bringFour(sixSlots(owner), foes)
        PlannerUiState(
            listOf(mine, them), mine, theirs, listOf(MetaTeam("27-0 ladder team", foe)), doubles = true, message = null, plan = bring, opponentIndex = index,
            notes = planNotes(data, brain, sixSlots(owner), bring, foes),
        )
    }

    val metaCheck by lazy {
        val tops = teamsToCheck(MetaBrainFixture.tournaments, brain)
        val keys = tops.withIndex().mapNotNull { (i, t) -> t.foeKey?.let { i to it } }.toMap()
        metaCheckState(mine, brain, hasTeams = tops.isNotEmpty()) { t -> topMatchups(data, brain, sixSlots(t.slots), tops) }
            .copy(foeKeys = keys, tournament = keys.isNotEmpty())
    }

    val flags by lazy { teamSetCheck(brain, owner) }

    val fixes by lazy {
        val score = brain.score(owner).total
        Improvement(score, score, emptyList(), setFixes = flags.mapNotNull { setFixChange(brain, owner, it) })
    }

    class Spread(val slot: Int, val options: List<app.pokihelp.core.domain.brain.GoalOption>, val chosen: List<SpreadGoal>, val made: app.pokihelp.core.domain.brain.MadeSpread?)

    /** Primarina (slot 6): the member with all three kinds of goal; one of each picked. */
    val spread by lazy {
        val slot = 5
        val options = spreadGoals(brain, owner, slot)
        val chosen = listOf(SpreadGoal.Survive::class, SpreadGoal.Outspeed::class, SpreadGoal.Ko::class)
            .mapNotNull { k -> options.firstOrNull { k.isInstance(it.goal) && it.state == app.pokihelp.core.domain.brain.GoalState.REACH }?.goal }
        Spread(slot, options, chosen, makeSpread(brain, owner, slot, chosen))
    }

    val cores by lazy { styleCores(MetaBrainFixture.tournaments, data) }
    val coresSource by lazy { coresSource(MetaBrainFixture.tournaments, data) }

    /** Sneasler from #9 to #1 between two data days, as TeamCoachTest stages it; the fix searched without a time limit (no flakes). */
    val shift by lazy {
        val now = shiftSnapshot(brain, owner, "2026-12-27")
        val prev = ShiftSnapshot(now.key, "2026-12-26", now.total + 3.0, now.ranks + ("sneasler" to 9))
        val note = metaShiftNote(brain, owner, prev, now)!!
        ShiftShown(note, shiftFix(brain, owner, note, budgetMs = 120_000L), fixing = false)
    }
}
