package app.pokihelp.boards

import app.pokihelp.ui.Routes
import app.pokihelp.ui.BarTab
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.pokihelp.feature.battle.CompareTeamsContent
import app.pokihelp.feature.battle.MetaCheckContent
import app.pokihelp.feature.battle.PlannerActions
import app.pokihelp.feature.battle.PlannerContent
import app.pokihelp.feature.battle.PlannerUiState
import app.pokihelp.feature.teams.teamRoster
import org.junit.Test

/** V1 to V4: Battle plan with its grid, Meta check and Compare teams. */
class BattleBoardsTest(look: String) : BoardTest(look) {
    private val f = BattleFixtures
    private val actions = object : PlannerActions {}

    @Composable private fun Plan(state: PlannerUiState) = PlannerContent(f.data, state, actions, teamRoster(f.data))
    @Composable private fun TeamsPage(title: String, rail: Boolean = false, content: @Composable () -> Unit) = DexSubPage(title, rail, route = Routes.PLANNER, tab = BarTab.Teams, content = content)

    @Test @Board("V1-battle-plan") fun plan() = board { TeamsPage("Battle plan") { Plan(f.plan) } }
    @Test @Board("V1-battle-plan-font-1.3") fun planLargeText() = board { TeamsPage("Battle plan") { Plan(f.plan) } }
    @Test @Board("V1-battle-plan", extra = "320", width = 320, font = 1.3f) fun planNarrow() = board { TeamsPage("Battle plan") { Plan(f.plan) } }
    @Test @Board("V1-battle-plan-tablet") fun planTablet() {
        show { TeamsPage("Battle plan", rail = true) { Plan(f.plan) } }
        compose.onNodeWithContentDescription("Garchomp vs Mega Charizard Y", substring = true).performClick()
        compose.mainClock.advanceTimeBy(2_000)
        save()
    }
    @Test @Board("V1a-battle-plan-no-foe") fun noFoe() = board { TeamsPage("Battle plan") { Plan(f.noFoe) } }

    @Test @Board("V1b-battle-plan-clipboard") fun noTeamInClipboard() {
        show { Plan(f.noFoe) }
        compose.onNodeWithText("Paste their team", useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("The clipboard has no team").performScrollTo()
        save()
    }

    private fun grid(trickRoom: Boolean) {
        show { TeamsPage("Battle plan") { Plan(f.plan) } }
        compose.onNodeWithText("Matchup grid").performScrollTo().performClick()
        compose.waitForIdle()
        if (trickRoom) compose.onNodeWithText("Trick Room").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Garchomp vs Mega Charizard Y", substring = true).performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(2_000)
        save()
    }
    @Test @Board("V2-matchup-grid", height = 1400) fun grid() = grid(false)
    @Test @Board("V2a-matchup-grid-trick-room", height = 1400) fun gridInTrickRoom() = grid(true)

    @Test @Board("V3-meta-check") fun metaCheck() = board { TeamsPage("Meta check") { MetaCheckContent(f.data, f.metaCheck) {} } }
    @Test @Board("V3-meta-check", extra = "320", width = 320, font = 1.3f) fun metaCheckNarrow() = board { TeamsPage("Meta check") { MetaCheckContent(f.data, f.metaCheck) {} } }
    @Test @Board("V4-compare-teams") fun compare() = board { TeamsPage("Compare teams") { CompareTeamsContent(f.data, f.compare, {}, {}, {}) } }
    @Test @Board("V4-compare-teams", extra = "320", width = 320, font = 1.3f) fun compareNarrow() = board { TeamsPage("Compare teams") { CompareTeamsContent(f.data, f.compare, {}, {}, {}) } }
}
