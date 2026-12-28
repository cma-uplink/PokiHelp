package app.pokihelp.boards

import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.screenshots.ScreenFixtures
import app.pokihelp.ui.BarTab
import org.junit.Test

class HomeBoardsTest(look: String) : BoardTest(look) {
    @Test @Board("H1-home") fun home() = board {
        TabPage(BarTab.Home, newsDot = true) { HomeContent(previewDetailData, HomeUiState(), ScreenFixtures.homePage, {}, onOpenUpdate = {}) }
    }
}
