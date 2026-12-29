package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.SampleMetaSource
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.PixelSnackbar
import app.pokihelp.feature.teams.FolderNameDialog
import app.pokihelp.feature.teams.MoveToFolderSheet
import app.pokihelp.feature.teams.RenameDialog
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.TeamNotesSheet
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.page.FoeChoices
import app.pokihelp.feature.teams.page.FoesSheets
import app.pokihelp.feature.teams.page.LearnState
import app.pokihelp.feature.teams.page.LocalLearnState
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.battleActions
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.ListDetailPanes
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.Routes
import app.pokihelp.ui.fillsWindow
import app.pokihelp.ui.paneLayoutFor
import org.junit.Test

/** The team page as the app shell shows it: its own bar over the bottom bar. */
@Composable
internal fun TeamPageBoard(
    tab: TeamTab = TeamTab.SUMMARY, analysis: TeamAnalysis? = TeamFixtures.full, slots: List<app.pokihelp.core.data.TeamSlot> = TeamFixtures.rain, name: String = "Rain Balance",
    canUndo: Boolean = true, canRedo: Boolean = false, saveFailed: Boolean = false, bars: Boolean = true, pair: app.pokihelp.feature.teams.page.DamagePair = app.pokihelp.feature.teams.page.DamagePair(),
    learn: LearnState = TeamFixtures.games,
    menu: app.pokihelp.feature.teams.page.TeamPageMenu = app.pokihelp.feature.teams.page.TeamPageMenu(),
) = CompositionLocalProvider(LocalLearnState provides learn) {
    Column(Modifier.fillMaxSize()) {
        TeamPage(
            TeamFixtures.state(slots, name), object : TeamEditorActions {}, analysis, tab, {}, Modifier.weight(1f), data = TeamFixtures.data, canUndo = canUndo, canRedo = canRedo, saveFailed = saveFailed,
            choices = FoeChoices(saved = listOf(TeamFixtures.team)), pair = pair, menu = menu,
        )
        if (bars) BottomBar(BarTab.Teams)
    }
}

/** A wide window with the rail at the left, and [route] as wide as the app shell draws it. */
@Composable
internal fun WithRail(route: String = Routes.TEAM, content: @Composable () -> Unit) = CompositionLocalProvider(LocalWidthClass provides WidthClass.Expanded, LocalWindowHeight provides 800.dp) {
    Row(Modifier.fillMaxSize()) {
        PixelNavigationRail(NAV, BarTab.Teams.ordinal, {})
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { Box((if (fillsWindow(route, WidthClass.Expanded, 800.dp)) Modifier else Modifier.widthIn(max = MaxContentWidth)).fillMaxSize()) { content() } }
    }
}

/** The Teams tab: the list, its menus, the team page's header and the menus of both. */
class TeamsBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures

    @Composable private fun TeamList(items: List<TeamListItem> = f.list, unreadable: Int = 0) = TeamsContent(
        items, unreadable, {}, {}, {}, {}, {}, {}, onBackup = {}, onRestore = {}, onOpenCollection = {}, onOpenBestSix = {}, battleActions = { battleActions(it, {}, {}, {}) },
    )
    @Composable private fun Teams(items: List<TeamListItem> = f.list, unreadable: Int = 0, bars: Boolean = true, over: @Composable () -> Unit = {}) =
        TabPage(BarTab.Teams, bars = bars, more = MoreAction("More") {}) { Box(Modifier.fillMaxSize()) { TeamList(items, unreadable); over() } }

    @Test @Board("T1-teams") fun list() = board { Teams() }
    @Test @Board("T1-teams-font-1.3") fun largeText() = board { Teams() }
    @Test @Board("T1-teams-tablet") fun tablet() = board { Beside { TeamPageBoard(bars = false) } }
    @Test @Board("T1a-teams-empty") fun empty() = board { Teams(emptyList()) }
    @Test @Board("T1b-teams-unread") fun unread() = board { TeamList(unreadable = 1) }
    @Test @Board("T1c-teams-row-menu") fun rowMenu() { show { Teams() }; compose.onNodeWithContentDescription("Options for Rain Balance").performClick(); save() }
    @Test @Board("T1c-teams-row-menu", extra = "edited") fun rowMenuEdited() { show { Teams(f.listWithLines) }; compose.onNodeWithContentDescription("Options for Rain Balance").performClick(); save() }
    @Test @Board("T1-teams", extra = "320", width = 320, height = 700) fun narrowList() = board { Teams() }
    @Test @Board("T1d-teams-folder-menu") fun folderMenu() {
        show { Teams() }
        compose.onNode(hasContentDescription("December, 5 teams")).performTouchInput { down(center); advanceEventTime(800); up() }
        save()
    }
    @Test @Board("T1e-teams-deleted") fun deleted() {
        show {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) { TeamList(f.list.filter { it.id != "sun" }); PixelSnackbar("Deleted Sun Offense", actionLabel = "Undo", onAction = {}) }
                BottomBar(BarTab.Teams)
            }
        }
        // The board starts at the first team.
        val first = compose.onNodeWithText("Rain Balance", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        compose.onAllNodes(hasScrollToIndexAction()).onLast().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, first - 24) }
        save()
    }

    /** The list with a team open beside it. */
    @Composable private fun Beside(page: @Composable () -> Unit) = WithRail(Routes.TEAMS) {
        ListDetailPanes(paneLayoutFor(WidthClass.Expanded, 1200.dp), 1200.dp, { CompositionLocalProvider(LocalOpenBeside provides "rain") { Teams(bars = false) } }) {
            CompositionLocalProvider(LocalPageBeside provides true) { page() }
        }
    }

    @Test @Board("T2-team-header") fun header() = board { TeamPageBoard(bars = false) }
    @Test @Board("T2a-team-header-small") fun smallHeader() {
        show { TeamPageBoard(bars = false) }
        compose.onRoot().performTouchInput { down(bottomCenter - Offset(0f, 4f)); repeat(20) { moveBy(Offset(0f, -16f)) }; up() }
        save()
    }
    @Test @Board("T2b-team-header-drag") fun drag() {
        show { TeamPageBoard(bars = false) }
        compose.onNodeWithContentDescription("Slot 2", substring = true).performTouchInput { down(center); advanceEventTime(700); moveBy(Offset(100f, 0f)); moveBy(Offset(82f, 0f)) }
        save()
    }
    @Test @Board("T2c-team-header-save-failed") fun saveFailed() = board { TeamPageBoard(saveFailed = true, bars = false) }
    @Test @Board("T2f-team-header-empty-slots") fun freeSlots() = board { TeamPageBoard(slots = f.four, analysis = f.analysis(f.four, TeamTab.SUMMARY), name = "Sand Rush", canUndo = false, bars = false) }
    @Test @Board("TE-team-empty") fun emptyTeam() = board { TeamPageBoard(slots = f.empty, analysis = null, name = "New team", canUndo = false) }

    private fun menu(vararg taps: String) {
        show { TeamPageBoard(canRedo = true) }
        compose.onNodeWithContentDescription("Team menu").performClick()
        taps.forEach { compose.onNodeWithText(it).performClick() }
        save()
    }
    @Test @Board("TMa-menu") fun pageMenu() = menu()
    @Test @Board("TMb-menu-tools") fun tools() = menu("Tools")
    @Test @Board("TMc-menu-rename") fun rename() { show { TeamPageBoard(bars = false); RenameDialog("Rain Balance", {}, {}) }; save() }
    @Test @Board("TMd-menu-notes") fun notes() { show { TeamPageBoard(); TeamNotesSheet("Lead Pelipper and Basculegion-M against slow teams. Keep Incineroar back for Kingambit.", {}, {}) }; save() }
    @Test @Board("TMe-menu-move") fun move() { show { TeamPageBoard(); MoveToFolderSheet("December", f.folders, {}, {}) }; save() }
    @Test @Board("TMe2-menu-new-folder") fun newFolder() { show { TeamPageBoard(bars = false); FolderNameDialog(null, {}, {}) }; save() }
    /** With tournament teams loaded the sheet has their row too, which the board draws. */
    @Test @Board("TMf-menu-check-against", extra = "tournament") fun checkAgainstTournament() {
        show { CompositionLocalProvider(LocalMetaSource provides SampleMetaSource.copy(isSample = false)) { TeamPageBoard(); FoesSheets(f.data, f.foes, listOf(MetaTeam("Sample Cup", f.rain)), FoeChoices(saved = listOf(f.team)), true) {} } }
        save()
    }
    @Test @Board("TMf-menu-check-against") fun checkAgainst() {
        show { TeamPageBoard(); FoesSheets(f.data, f.foes, f.brain.context.metaTeams, FoeChoices(saved = listOf(f.team)), true) {} }
        save()
    }
}
