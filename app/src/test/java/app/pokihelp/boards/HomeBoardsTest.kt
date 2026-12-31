package app.pokihelp.boards

import app.pokihelp.feature.home.QuizNow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Release
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.homeCue
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.feature.home.WhatsNewSheet
import app.pokihelp.feature.regulation.RegulationNews
import app.pokihelp.feature.regulation.regulationDates
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.BattleFormatDialog
import app.pokihelp.ui.LocalWindowHeight
import org.junit.Test

class HomeBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures

    @Composable private fun Home(page: HomePage?, update: UpdateState = UpdateState.Idle, offline: Boolean = false, news: Boolean = false, rail: Boolean = false, bars: Boolean = true, mascot: MascotCue? = null) =
        TabPage(BarTab.Home, newsDot = news, rail = rail, bars = bars) { HomeContent(f.data, HomeUiState(update), page, {}, onOpenUpdate = {}, offline = offline, mascot = mascot) }

    @Test @Board("H1-home") fun home() = board { Home(f.page, f.update, news = true) }
    @Test @Board("H1-home", extra = "regulation") fun newRegulation() = board {
        TabPage(BarTab.Home) {
            HomeContent(f.data, HomeUiState(UpdateState.Idle), f.page, {}, onOpenUpdate = {}, news = RegulationNews("regme", "Regulation M-E has started", "12 new Pokémon, 1 removed. Rain Balance needs a change: Incineroar."))
        }
    }
    @Test @Board("H1-home-font-1.3") fun largeText() = board { Home(f.page.copy(meta = f.smogon), f.update, news = true) }
    @Test @Board("H1-home-tablet") fun tablet() = board {
        CompositionLocalProvider(LocalWidthClass provides WidthClass.Expanded, LocalWindowHeight provides 800.dp) { Home(f.page.copy(meta = f.smogon), f.update, news = true, rail = true) }
    }
    @Test @Board("H1a-home-no-team") fun noTeam() = board { Home(HomePage(HomeTeams.Loaded(emptyList()), meta = f.smogon, quiz = QuizNow())) }
    @Test @Board("H1b-home-one-team") fun oneTeam() = board {
        Home(f.oneTeam)
    }

    @Test @Board("H1-home", extra = "today-320", width = 320) fun todayNarrow() = board { Home(f.page.copy(battle = null, quiz = QuizNow(streak = 12, answered = 3))) }
    @Test @Board("H1-home", extra = "today-320-font-1.3", width = 320, font = 1.3f) fun todayNarrowLargeText() = board { Home(f.page.copy(battle = null, quiz = QuizNow(streak = 12, answered = 3))) }

    /** The app's Home always has the mascot in the first card, greeting once per start; the boards leave it out. Its first cue never speaks, so it is idle first. */
    private fun greeting(page: HomePage, update: UpdateState = UpdateState.Idle) {
        var cue by mutableStateOf(MascotCue(BittoPose.Idle, null))
        show { Home(page, update, news = update != UpdateState.Idle, mascot = cue) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        cue = homeCue(9, newData = false, greeted = false)
        compose.mainClock.advanceTimeBy(1_500)
        save()
    }
    @Test @Board("H1-home", extra = "mascot") fun homeMascot() = greeting(f.page, f.update)
    @Test @Board("H1-home", extra = "mascot-font-1.3", font = 1.3f) fun homeMascotLargeText() = greeting(f.page, f.update)
    @Test @Board("H1-home", extra = "mascot-320", width = 320) fun homeMascotNarrow() = greeting(f.page, f.update)
    @Test @Board("H1-home", extra = "mascot-320-font-1.3", width = 320, font = 1.3f) fun homeMascotNarrowLargeText() = greeting(f.page, f.update)
    @Test @Board("H1b-home-one-team", extra = "mascot") fun oneTeamMascot() = greeting(f.oneTeam)
    @Test @Board("H1b-home-one-team", extra = "mascot-font-1.3", font = 1.3f) fun oneTeamMascotLargeText() = greeting(f.oneTeam)
    @Test @Board("H1b-home-one-team", extra = "mascot-320", width = 320) fun oneTeamMascotNarrow() = greeting(f.oneTeam)
    @Test @Board("H1c-home-loading") fun loading() { compose.mainClock.autoAdvance = false; show { Home(null) }; compose.mainClock.advanceTimeBy(1_250); save() }
    @Test @Board("H1d-home-teams-error") fun teamsError() = board { Home(f.page.copy(teams = HomeTeams.Error, battle = null), bars = false) }
    @Test @Board("H1e-home-offline") fun offline() = board { Home(f.page.copy(battle = null), f.update, offline = true, bars = false) }

    /** Home with the what's new sheet over it. */
    private fun whatsNew(notes: Release? = f.notes) = show {
        Home(f.page.copy(battle = null, season = null, meta = f.smogon), news = true)
        WhatsNewSheet("0.51.0", notes to f.older, {}, {})
    }
    @Test @Board("H2-whats-new") fun whatsNewNotes() { whatsNew(); save() }
    @Test @Board("H2a-whats-new-version-open") fun olderVersionOpen() { whatsNew(); compose.onNodeWithText("0.50.0").performSemanticsAction(SemanticsActions.OnClick); save() }
    @Test @Board("H2b-whats-new-no-notes") fun noNotes() { whatsNew(null); save() }

    @Test @Board("H3-format") fun battleFormat() = board {
        Home(f.page.copy(battle = null, season = null, meta = f.smogon), news = true)
        BattleFormatDialog(BattleFormat.DOUBLES, "M-D", regulationDates("2026-12-01", "2027-01-31"), {}, {}, {})
    }
}
