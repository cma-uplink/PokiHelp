package app.pokihelp.feature.dex

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Usage tab credits the numbers it shows, and says the real reason when there are none. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class UsageTabSourcesTest {
    @get:Rule val compose = createComposeRule()

    private val cup = TourPresence(
        9, 96, 3, listOf("1st · Cup"), 4, moves = listOf(ShareLine("protect", "Protect", 0.5)),
        label = "Limitless", source = "Limitless tournament results", url = "https://play.limitlesstcg.com/",
    )
    /** A Mega while live data shows: the live list has none. */
    private fun mega(tour: TourPresence?) = UsageView(
        "Doubles", BATTLE_DATA_NAME, "$BATTLE_DATA_CREDIT · updated 26 Dec 2026", BATTLE_DATA_SITE, "2026-12-26", null, null, tour, rankOnly = true, notInLiveList = true,
    )
    private fun show(usage: UsageView) = compose.setContent { PokiHelpTheme { Column { UsageTab(usage, "Mega Garchomp") } } }

    @Test fun aMegaOnLiveDataSaysSoAndOffersItsTournamentTeams() {
        show(mega(cup))
        compose.onNodeWithText(NOT_IN_LIVE_LIST).assertExists()
        compose.onNodeWithText("Too few teams use it").assertDoesNotExist()
        compose.onNodeWithText(BATTLE_DATA_CREDIT, substring = true).assertExists()
        compose.onNodeWithText("Tournament").performClick()
        compose.onNodeWithText("On 9 of 96 top teams").assertExists()
        compose.onNodeWithText("Limitless tournament results", substring = true).assertExists()
        compose.onNodeWithText(BATTLE_DATA_CREDIT, substring = true).assertDoesNotExist()
    }

    @Test fun withoutTournamentTeamsTheSourceStays() {
        show(mega(cup.copy(teams = 0)))
        compose.onNodeWithText("Tournament").assertDoesNotExist()
        compose.onNodeWithText(NOT_IN_LIVE_LIST).assertExists()
        compose.onNodeWithText(BATTLE_DATA_CREDIT, substring = true).assertExists()
    }
}
