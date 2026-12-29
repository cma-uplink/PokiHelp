package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.feature.dex.CompareScreen
import app.pokihelp.feature.dex.DEX_HELP
import app.pokihelp.feature.dex.DexContent
import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.SpriteViewerPage
import app.pokihelp.FakeShiny
import app.pokihelp.installFakeSprites
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.Routes
import org.junit.Test

/** Compare and the picture viewer. */
class CompareBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data

    @Composable
    private fun Compare(b: String?) = DexSubPage("Compare") { CompareScreen(data, "garchomp", b) }

    @Test @Board("D14-compare-choose") fun choose() = board { Compare(null) }
    @Test @Board("D15-compare-result") fun result() = board { Compare("rillaboom") }
    @Test @Board("D15-compare-result-tablet") fun resultTablet() = board { DexSubPage("Compare", rail = true, route = Routes.COMPARE) { CompareScreen(data, "garchomp", "rillaboom") } }

    @Composable
    private fun Viewer(shiny: Boolean) = Box {
        TabPage(BarTab.Dex, DEX_HELP) { DexContent(data, DexFilters(), {}, {}, {}, {}, {}, {}, {}) }
        SpriteViewerPage(data, data.speciesById.getValue("garchomp"), shiny) {}
    }

    @Test @Board("D16-picture-viewer") fun viewer() = board { Viewer(false) }
    @Test @Board("D16a-picture-viewer-no-shiny") fun viewerNoShiny() {
        installFakeSprites(FakeShiny.MISSING)
        show { Viewer(false) }
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Shiny") and hasClickAction()).performClick()
        save()
    }
}
