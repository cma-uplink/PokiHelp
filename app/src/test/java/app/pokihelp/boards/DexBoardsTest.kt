package app.pokihelp.boards

import app.pokihelp.feature.dex.MoveHalfSheet
import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.pokihelp.RealData
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.feature.dex.AbilityContent
import app.pokihelp.feature.dex.DexContent
import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.DexOrder
import app.pokihelp.feature.dex.DexTab
import app.pokihelp.feature.dex.ItemContent
import app.pokihelp.feature.dex.MoveContent
import app.pokihelp.feature.dex.MoveKind
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.ListDetailPanes
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.PaneLayout
import java.io.File
import org.junit.Test

/** The Dex's lists, filters and pages with the real game data and one month of Smogon usage. */
class DexBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val best: BestUsage by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true) }

    @Composable
    private fun Dex(start: DexFilters = DexFilters(), data: GameData = this.data, loading: Boolean = false) {
        var f by remember { mutableStateOf(start) }
        DexContent(
            data, f, { f = f.copy(tab = it) }, { f = f.copy(query = it) }, { f = f.copy(sort = it) }, { f = if (f.tab == DexTab.POKEMON) f.copy(pokemonTypes = it.toList()) else f.copy(moveTypes = it) },
            { f = f.copy(categories = f.categories + it) }, {}, {}, onKind = { f = f.copy(kinds = f.kinds + it) }, best = best, loading = loading, onPicked = { f = f.copy(picked = it) },
        )
    }

    private fun dex(start: DexFilters = DexFilters(), pro: Boolean = false) =
        show { CompositionLocalProvider(LocalProMode provides pro) { DexPage { Dex(start) } } }

    /** The Dex in the shell; the "?" stands in the bar only when the screen itself puts its help there. */
    @Composable
    private fun DexPage(rail: Boolean = false, content: @Composable () -> Unit) {
        val help = remember { TopBarHelp() }
        CompositionLocalProvider(LocalTopBarHelp provides help) { TabPage(BarTab.Dex, help.current, rail = rail, content = content) }
    }

    private val fireFast = DexFilters(pokemonTypes = listOf("Fire"), picked = "spe>=100", sort = DexOrder.SPEED, column = app.pokihelp.feature.dex.DexColumn.SPE)

    @Test @Board("D1-dex-pokemon") fun pokemon() { dex(); save() }
    @Test @Board("D1-dex-pokemon-font-1.3") fun pokemonLargeText() { dex(); save() }
    @Test @Board("D1-dex-pokemon-tablet") fun pokemonTablet() { show {
        DexPage(rail = true) {
            ListDetailPanes(PaneLayout(true, app.pokihelp.ui.LIST_PANE_MAX_WIDTH), app.pokihelp.ui.LIST_PANE_MAX_WIDTH, { CompositionLocalProvider(LocalOpenBeside provides "garchomp") { Dex() } }) {}
        } }
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Garchomp")); save()
    }
    @Test @Board("D1a-dex-filtered") fun filtered() { dex(fireFast); save() }
    @Test @Board("D1b-dex-pro-mode") fun pro() { dex(pro = true); save() }
    @Test @Board("D1c-dex-nothing-found", 554) fun nothingFound() { dex(DexFilters(query = "garch", picked = "spe>=100", pokemonTypes = listOf("Fire"))); save() }
    @Test @Board("D1d-dex-favourites-empty", 490) fun noFavourites() { dex(DexFilters(favouritesOnly = true)); save() }
    @Test @Board("D1e-dex-loading") fun loading() { show {
        DexPage { Dex(data = GameData(0, 0, "", "", "", Rules(50, 32, 66), emptyList(), emptyList(), emptyList(), emptyList(), emptyMap()), loading = true) }
        }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); save()
    }
    @Test @Board("D2-dex-moves") fun moves() { dex(DexFilters(DexTab.MOVES)); save() }
    @Test @Board("D3-dex-abilities") fun abilities() { dex(DexFilters(DexTab.ABILITIES)); save() }
    @Test @Board("D4-dex-items") fun items() { dex(DexFilters(DexTab.ITEMS)); save() }
    @Test @Board("D5-dex-sort") fun sort() { dex(); compose.onNodeWithContentDescription("Sort by Dex number. Change").performClick(); save() }

    private val oneFast = DexFilters(pokemonTypes = listOf("Fire"), picked = "spe>=100")
    private fun filterSheet(f: DexFilters, row: String? = null) {
        dex(f)
        compose.onNodeWithContentDescription(if (f == DexFilters()) "Add a filter" else "Filters, 2 on").performClick()
        compose.waitForIdle()
        if (row != null) compose.onNode(hasText(row)).performClick()
    }
    @Test @Board("D6-dex-filter-sheet") fun filterSheet() { filterSheet(oneFast); save() }
    @Test @Board("D7-dex-stat-filter") fun statFilter() { filterSheet(DexFilters(), "Stat"); save() }
    @Test @Board("D8-dex-name-filter") fun nameFilter() { filterSheet(DexFilters(), "Move"); save() }
    @Test @Board("D8a-dex-name-filter-results") fun nameResults() {
        filterSheet(DexFilters(), "Move"); compose.waitForIdle()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("earth"); save()
    }
    @Test @Board("D9a-type-picker-one") fun oneType() = board { DexPage { Dex(); TypePickerSheet(setOf("Fire"), 1) {} } }
    @Test @Board("D9b-type-picker-two") fun twoTypes() = board { DexPage { Dex(); TypePickerSheet(setOf("Fire"), 2) {} } }

    @Test @Board("D10-move-filter-sheet") fun moveSheet() {
        dex(DexFilters(DexTab.MOVES, moveTypes = setOf("Fire"))); compose.onNodeWithContentDescription("Kind: any. Change").performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Kind")).onLast().performClick(); compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); save()
    }
    @Test @Board("D10a-move-filter-type-open") fun moveSheetType() { dex(DexFilters(DexTab.MOVES, moveTypes = setOf("Fire"))); compose.onNodeWithContentDescription("Type: Fire. Change").performClick(); save() }
    @Test @Board("D10b-move-filter-kind-open") fun moveSheetKind() {
        dex(DexFilters(DexTab.MOVES, moveTypes = setOf("Fire"), categories = setOf("Physical", "Special"), kinds = setOf(MoveKind.SPREAD)))
        compose.onNodeWithContentDescription("Kind: Spread. Change").performClick(); save()
    }
    @Test @Board("D11-move-page") fun movePage() = board { DexSubPage { MoveContent(data, "flareblitz", best, {}) } }
    @Test @Board("D11a-move-half-sheet") fun moveHalf() = board {
        DexSubPage {}
        MoveHalfSheet(data.movesById.getValue("flareblitz"), data, best = best) {}
    }
    @Test @Board("D12-ability-page") fun ability() = board { DexSubPage { AbilityContent(data, "intimidate", best, {}) } }
    @Test @Board("D12a-ability-no-holders", 290) fun abilityNone() = board { DexSubPage { AbilityContent(data, "asonespectrier", best, {}) } }
    @Test @Board("D13-item-page") fun item() = board { DexSubPage { ItemContent(data, "choicescarf", best, {}) } }
}
