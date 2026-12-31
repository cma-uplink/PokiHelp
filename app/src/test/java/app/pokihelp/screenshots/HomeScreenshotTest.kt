package app.pokihelp.screenshots

import app.pokihelp.feature.home.QuizNow
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.HomeUiState
import org.junit.Test

class HomeScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun home() = snap("home") { HomeContent(previewDetailData, HomeUiState(), ScreenFixtures.homePage, {}, onOpenUpdate = {}) }

    @Test fun homeNoTeam() = snap("home_no_team") {
        HomeContent(previewDetailData, HomeUiState(), HomePage(HomeTeams.Loaded(emptyList()), quiz = QuizNow()), {}, onOpenUpdate = {})
    }
}
