package app.pokihelp.screenshots

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.feature.battle.CompareTeamsContent
import app.pokihelp.feature.battle.CompareUiState
import app.pokihelp.feature.battle.MetaCheckContent
import app.pokihelp.feature.battle.PlannerActions
import app.pokihelp.feature.battle.PlannerContent
import app.pokihelp.feature.battle.PlannerUiState
import app.pokihelp.feature.battle.compareSide
import app.pokihelp.feature.battle.metaCheckState
import app.pokihelp.feature.battle.planNotes
import app.pokihelp.feature.battle.sixSlots
import app.pokihelp.feature.battle.teamsToCheck
import app.pokihelp.feature.battle.topMatchups
import app.pokihelp.feature.teams.teamRoster
import org.junit.Test
import java.io.File

/**
 * The battle screens: Compare teams, Meta check and Battle plan. Their states are worked out as the view models do, with the
 * real team brain on two of the sample meta teams, and the Meta check runs against the bundled tournament file's top teams.
 */
class BattleScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun compareTeams() = snap("battle_compare") { CompareTeamsContent(RealData.data, BattleFixtures.compare, {}, {}, {}) }

    @Test fun metaCheck() = snap("battle_meta_check") { MetaCheckContent(RealData.data, BattleFixtures.metaCheck) {} }

    @Test fun battlePlan() = snap("battle_plan") {
        PlannerContent(RealData.data, BattleFixtures.plan, object : PlannerActions {}, BattleFixtures.roster)
    }
}

/** The battle screens' states, built once per test run (the brain's work is the slow part). */
private object BattleFixtures {
    private val data = RealData.data
    private val brain = BrainFixtures.brain()
    private val mine = Team("a", "Rain Balance", BrainFixtures.meta[1].slots)
    private val other = Team("b", "Sun Offense", BrainFixtures.meta[0].slots)
    private val teams = listOf(mine, other)

    val compare: CompareUiState by lazy {
        CompareUiState(teams, mine.id, other.id, compareSide(data, brain, mine), compareSide(data, brain, other), null)
    }

    val metaCheck by lazy {
        val tops = teamsToCheck(parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()), brain)
        val keys = tops.withIndex().mapNotNull { (i, t) -> t.foeKey?.let { i to it } }.toMap()
        metaCheckState(mine, brain, hasTeams = tops.isNotEmpty()) { t -> topMatchups(data, brain, sixSlots(t.slots), tops) }
            .copy(foeKeys = keys, tournament = keys.isNotEmpty())
    }

    val plan: PlannerUiState by lazy {
        val theirs = sixSlots(BrainFixtures.meta[3].slots)
        val index = theirs.indices.filter { theirs[it].speciesId != null }
        val foes = index.map(theirs::get)
        val ours = sixSlots(mine.slots)
        val bring = brain.bringFour(ours, foes)
        PlannerUiState(
            teams, mine, theirs, BrainFixtures.meta, doubles = true, message = null, plan = bring, opponentIndex = index,
            notes = planNotes(data, brain, ours, bring, foes),
        )
    }

    val roster by lazy { teamRoster(data) }
}
