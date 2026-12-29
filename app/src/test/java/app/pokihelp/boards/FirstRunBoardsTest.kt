package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.pokihelp.AppContainer
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.feature.firstrun.FirstRunFormatScreen
import app.pokihelp.feature.firstrun.FirstRunPicturesScreen
import app.pokihelp.feature.firstrun.FirstRunViewScreen
import app.pokihelp.feature.firstrun.TOUR_CARDS
import app.pokihelp.feature.firstrun.TourCardContent
import app.pokihelp.feature.firstrun.TourOverlay
import app.pokihelp.feature.firstrun.detailSamples
import app.pokihelp.feature.firstrun.shownSpot
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.analysisPart
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.LocalAppContainer
import org.junit.Test

/** Batch 1: the three first-run questions and the tour's three cards over the real screens. */
class FirstRunBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures

    @Test @Board("H5a-first-run-format") fun format() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail") fun detail() = board { Detail() }
    @Test @Board("H5c-first-run-pictures") fun pictures() = board { FirstRunPicturesScreen(18, {}, {}, {}) }

    // The same questions with large text and on the narrowest phone.
    @Composable private fun Detail() = FirstRunViewScreen(detailSamples(f.data, null, null).mapIndexed { i, s -> s.copy(rank = listOf(7, 2)[i], places = listOf(-2, -1)[i], item = listOf("Choice Scarf", "Sitrus Berry")[i]) }, {}, {})
    @Test @Board("H5a-first-run-format", extra = "font-1.3", font = 1.3f) fun formatLargeText() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5a-first-run-format", extra = "320", width = 320) fun formatNarrow() = board { FirstRunFormatScreen({}) }
    @Test @Board("H5b-first-run-detail", extra = "font-1.3", font = 1.3f) fun detailLargeText() = board { Detail() }
    @Test @Board("H5b-first-run-detail", extra = "320", width = 320) fun detailNarrow() = board { Detail() }
    @Test @Board("H5c-first-run-pictures", extra = "font-1.3", font = 1.3f) fun picturesLargeText() = board { FirstRunPicturesScreen(18, {}, {}, {}) }
    @Test @Board("H5c-first-run-pictures", extra = "320", width = 320) fun picturesNarrow() = board { FirstRunPicturesScreen(18, {}, {}, {}) }

    /** The app with the tour on card [index] over it, as the shell lays them out. */
    private fun tour(index: Int, app: @Composable () -> Unit) = board {
        Box(Modifier.fillMaxSize()) {
            app()
            val at = TOUR_CARDS[index].shownSpot()
            DisposableEffect(at) { TourSpots.lit = at; onDispose { TourSpots.lit = null } }
            TourOverlay(at?.let(TourSpots::boundsOf), {}, {}) { TourCardContent(index, {}, {}) }
        }
    }
    private val noTeam: @Composable () -> Unit = { TabPage(BarTab.Home) { HomeContent(f.data, HomeUiState(), HomePage(HomeTeams.Loaded(emptyList())), {}, onOpenUpdate = {}) } }

    @Test @Board("H6a-tour-build-a-team") fun tourBuildATeam() = tour(0, noTeam)
    @Test @Board("H6a-tour-build-a-team", extra = "with-team") fun tourBuildATeamWithATeam() = tour(0) { TabPage(BarTab.Home) { HomeContent(f.data, HomeUiState(), f.oneTeam, {}, onOpenUpdate = {}) } }
    @Test @Board("H6b-tour-improve") fun tourImprove() {
        val team = Team("rain", "Rain Balance", f.teams[0].slots)
        val input = AnalysisInput(f.data, setOf("garchomp", "incineroar"), team.slots, true, DefaultTeamBrain(BrainContext(f.data, true, emptyList(), emptyList())), Foes.Top(listOf("garchomp", "incineroar")))
        val analysis = TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }
        tour(1) {
            val container = LocalContext.current.let { c -> remember { AppContainer(c) } }
            CompositionLocalProvider(LocalAppContainer provides container) { Column(Modifier.fillMaxSize()) {
                TeamPage(buildEditorState(team, f.data), object : TeamEditorActions {}, analysis, TeamTab.SUMMARY, {}, Modifier.weight(1f), data = f.data)
                BottomBar(BarTab.Teams)
            } }
        }
    }
    @Test @Board("H6c-tour-calc") fun tourCalc() = tour(2, noTeam)
}
