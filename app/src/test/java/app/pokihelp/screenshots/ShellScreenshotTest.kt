package app.pokihelp.screenshots

import app.pokihelp.feature.dex.DexColumn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DexPokemonRow
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.previewDetailState
import app.pokihelp.feature.firstrun.TOUR_CARDS
import app.pokihelp.feature.firstrun.TourCardContent
import app.pokihelp.feature.firstrun.TourOverlay
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomePage
import app.pokihelp.feature.home.HomeTeams
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.ui.ListWithPageBeside
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.core.designsystem.components.NothingSelected
import app.pokihelp.ui.openBesideMark
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Wave 3 items 3, 9 and 15: the tour's coach mark on a phone (pointing at Home's Best 6, then at the Calc tab), and a tablet's
 * list with the page beside it (the open row marked, the page collapsed, no back arrow, the rail's ink edge).
 */
@Config(qualifiers = "w360dp-h720dp-mdpi")
class ShellScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val tabs = listOf(
        PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
        PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
    )

    /** Home with no team above the bottom bar, the tour on card [index] over it, as the app shell lays them out. */
    @Composable
    private fun HomeWithTour(index: Int) = Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            HomeContent(previewDetailData, HomeUiState(), HomePage(HomeTeams.Loaded(emptyList())), {}, Modifier.weight(1f), onOpenUpdate = {})
            PixelNavigationBar(tabs, 0, {})
        }
        TourOverlay(TourSpots.boundsOf(TOUR_CARDS[index].spot), {}, {}) { TourCardContent(index, {}, {}) }
    }

    @Test fun tourPointsAtBuildATeam() = snap("tour_build") { HomeWithTour(0) }

    @Test fun tourPointsAtTheCalcTab() = snap("tour_calc") { HomeWithTour(2) }

    @Test @Config(qualifiers = "w1000dp-h700dp-mdpi")
    fun pageBesideTheList() {
        val species = previewDetailData.species
        show {
            CompositionLocalProvider(LocalWidthClass provides WidthClass.Expanded, LocalWindowHeight provides 700.dp) {
                Row(Modifier.fillMaxSize()) {
                    PixelNavigationRail(tabs, 1, {})
                    ListWithPageBeside(
                        "dex", onOpenPage = {}, onKeepPage = {},
                        empty = { NothingSelected("Pick a Pokémon. Its page opens here.") },
                        page = { id, close -> DetailContent(previewDetailState(id = id), previewDetailData, object : DetailActions {}, close, {}, {}) },
                    ) { open ->
                        Column(Modifier.fillMaxWidth()) {
                            species.forEach { s -> DexPokemonRow(s, DexColumn.BST, emptyMap(), owned = false, onClick = { open(s.id) }, modifier = Modifier.openBesideMark(s.id)) }
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Garchomp").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$GOLDENS/two_pane-${look.tag}.png")
    }
}
