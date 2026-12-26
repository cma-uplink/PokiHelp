package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.previewTeams
import app.pokihelp.feature.teams.teamListItems
import org.junit.Test

/** The Teams list, every team page tab and the slot editor page, from the team preview data (as TeamPage's previews). */
class TeamScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun teamsList() = snap("teams_list") { TeamsContent(teamListItems(previewTeams, previewTeamData), 1, {}, {}, {}, {}, {}, {}) }
    @Test fun teamsEmpty() = snap("teams_empty") { TeamsContent(emptyList(), 0, {}, {}, {}, {}, {}, {}) }

    @Test fun teamSummary() = page(TeamTab.SUMMARY)
    @Test fun teamDefense() = page(TeamTab.DEFENSE)
    @Test fun teamOffense() = page(TeamTab.OFFENSE)
    @Test fun teamThreats() = page(TeamTab.THREATS)
    @Test fun teamSpeed() = page(TeamTab.SPEED)
    @Test fun teamDamage() = page(TeamTab.DAMAGE)

    @Test fun slotEditor() = snap("slot_editor") {
        SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, null, null, TeamPageNav(), {}, {}, {})
    }

    private fun page(tab: TeamTab) {
        val analysis = ScreenFixtures.teamAnalysis
        snap("team_${tab.name.lowercase()}") { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true) }
    }
}
