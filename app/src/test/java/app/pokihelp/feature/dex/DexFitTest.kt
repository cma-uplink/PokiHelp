package app.pokihelp.feature.dex

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.SemanticsMatcher
import app.pokihelp.core.domain.displayName
import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.page.ItemCategory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Dex drawn in small windows with large text: names stay whole, the chips stay in one row; and what its controls say and do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w900dp-h1200dp-mdpi", application = Application::class)
class DexFitTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val best: BestUsage by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).asBest(true) }

    private fun show(width: Dp, scale: Float, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) { PokiHelpTheme(darkTheme = false) { Surface { Box(Modifier.width(width)) { content() } } } }
    }

    /** How wide each of [texts] is with all the room it wants. */
    @Composable
    private fun Rulers(texts: List<String>, style: TextStyle) = Column { texts.forEach { Text(it, style = style, maxLines = 1, softWrap = false) } }

    private fun widths(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).let { all -> List(all.fetchSemanticsNodes().size) { all[it].getUnclippedBoundsInRoot().let { b -> b.right - b.left } } }

    private fun wholeNames(names: List<String>, rows: @Composable () -> Unit) {
        show(320.dp, 1.3f) { Column { Rulers(names, MaterialTheme.pokiType.cardTitle); rows() } }
        names.forEach { n -> widths(n).let { w -> assertTrue("$n: $w", w.size >= 2 && w.drop(1).all { it >= w[0] - 1.dp }) } }
    }

    @Test fun namesStayWholeInTheList() {
        val shown = listOf("venusaur", "charizard", "blastoise", "beedrill").map(data.speciesById::getValue)
        wholeNames(shown.map { displayName(it) }) { Column(Modifier.width(288.dp)) { shown.forEach { DexPokemonRow(it, DexColumn.BST, emptyMap(), false, {}, hidden = 2) } } }
        assertTrue(widths("+2").isNotEmpty() || compose.onAllNodesWithText("+2 forms").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun namesStayWholeOnTheItemPage() {
        val names = itemUsers(best.format!!, "choicescarf", data).sortedByDescending { it.share }.take(4).map { displayName(it.species) }
        wholeNames(names) { ItemContent(data, "choicescarf", best, {}) }
    }

    @Test fun factLabelsStayWhole() {
        val labels = moveFacts(data.movesById.getValue("flareblitz")).columns.map { it.second }
        show(320.dp, 1.3f) { Column {
            val style = MaterialTheme.pokiType.caption
            Rulers(labels, style)
            EvenCells(Modifier.width(288.dp)) { labels.forEach { Text(it, style = style, maxLines = 1, softWrap = false) } }
        } }
        labels.forEach { l -> widths(l).let { (own, cell) -> assertTrue("$l: $own in $cell", cell >= own - 1.dp) } }
    }

    /** The row measures more than one form of its chips; only the one shown is placed. */
    private val placed = SemanticsMatcher("is placed") { it.layoutInfo.isPlaced }

    private fun controls(width: Dp, scale: Float, f: DexFilters, count: Int): List<androidx.compose.ui.unit.DpRect> {
        show(width, scale) { DexControlRow(f, count, {}, {}, remember { FocusRequester() }, {}, {}, {}, count = 383) }
        val chips = if (f.tab == DexTab.POKEMON) listOf("Sort by ${f.sort.spoken}. Change", if (count == 0) "Add a filter" else "Filters, $count on", "Show forms")
        else MovePart.entries.map { p -> "${p.label}: ${movePartPicks(p, f).joinToString().ifEmpty { "any" }}. Change" }
        val nodes = chips.map { compose.onNode(hasContentDescription(it) and placed) }
        val b = nodes.map { it.getUnclippedBoundsInRoot() }
        assertEquals("one row", 1, b.map { it.top }.toSet().size)
        b.zipWithNext { l, r -> assertTrue("$l $r", r.left >= l.right) }
        assertTrue("$b in $width", b.last().right <= width + 1.dp)
        nodes.forEach { n -> n.fetchSemanticsNode().touchBoundsInRoot.let { assertTrue("$it", it.height >= 48f) } }
        return b + compose.onNode(hasSetTextAction(), useUnmergedTree = true).getUnclippedBoundsInRoot()
    }

    private val busy = DexFilters(sort = DexOrder.NUMBER, pokemonTypes = listOf("Fire"), picked = "spe>=100")
    private val moves = DexFilters(DexTab.MOVES, moveTypes = setOf("Fighting"), categories = setOf("Physical", "Special"), kinds = setOf(MoveKind.SPEED_CONTROL))

    @Test fun chipsFitAt320WithLargeText() { controls(288.dp, 1.3f, busy, 2) }
    @Test fun chipsFitAt320() { controls(288.dp, 1f, busy.copy(sort = DexOrder.DEF), 2) }
    @Test fun chipsFitAtTheLargestText() { controls(328.dp, 2f, busy, 9) }
    @Test fun moveChipsFitAt320WithLargeText() { controls(288.dp, 1.3f, moves, 4) }

    @Test fun aWideWindowHasOneRow() = controls(800.dp, 1f, busy, 2).let { assertTrue("$it", it.last().right <= it.first().left && it.last().top < it.first().bottom && it.last().bottom > it.first().top) }
    @Test fun aWideWindowHasOneRowOnMoves() = controls(800.dp, 1f, moves, 4).let { assertTrue("$it", it.last().right <= it.first().left) }

    @Composable
    private fun Dex(f: DexFilters, onItemCategory: (ItemCategory?) -> Unit = {}, d: app.pokihelp.core.data.GameData = data, loading: Boolean = false) =
        DexContent(d, f, {}, {}, {}, {}, {}, {}, {}, best = if (loading) null else best, onItemCategory = onItemCategory, loading = loading)

    @Test fun aNameThatFindsNothingOnAbilitiesLeavesTheMoveFiltersAlone() {
        show(400.dp, 1f) { Dex(DexFilters(DexTab.ABILITIES, "zzzzzz", moveTypes = setOf("Fire"), kinds = setOf(MoveKind.SPREAD))) }
        compose.onNodeWithText("Check the spelling or try a shorter name.").assertExists()
        compose.onNodeWithText("Clear filters").assertDoesNotExist()
    }

    @Test fun aNameInsideAnItemCategoryNamesIt() {
        var picked: ItemCategory? = ItemCategory.CHOICE
        show(400.dp, 1f) { Dex(DexFilters(DexTab.ITEMS, "leftovers", itemCategory = ItemCategory.CHOICE), { picked = it }) }
        compose.onNodeWithText("The Choice filter is on").assertExists()
        compose.onNodeWithText("Clear filter").performClick()
        assertEquals(null, picked)
    }

    @Test fun popularIsOffWhileANameIsTyped() {
        show(400.dp, 1f) { Dex(DexFilters(DexTab.ITEMS, "orb")) }
        compose.onAllNodesWithText("Popular").onFirst().assertIsNotEnabled()
    }

    /** The game data lands while the player types and while a sheet is open: both stay. */
    @Test fun theSearchKeepsTheKeyboardWhenTheDataLands() {
        var loading by mutableStateOf(true)
        show(400.dp, 1f) { Dex(DexFilters(picked = "move:earthquake"), d = if (loading) NO_DATA else data, loading = loading) }
        compose.onNodeWithText("move:earthquake", substring = true).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performClick(); compose.waitForIdle()
        loading = false; compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.onNodeWithContentDescription("Learns Earthquake filter. Remove").assertExists()
    }

    @Test fun anOpenSheetStaysWhenTheDataLands() {
        var loading by mutableStateOf(true)
        show(400.dp, 1f) { Dex(DexFilters(), d = if (loading) NO_DATA else data, loading = loading) }
        compose.onNodeWithContentDescription("Add a filter").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Show Pokémon").assertExists()
        loading = false; compose.waitForIdle()
        compose.onNodeWithText("Filter Pokémon").assertExists()
        compose.onNodeWithText("Show Pokémon").assertDoesNotExist()
    }

    /** Live data has no shares: the move pop-up shows places instead. */
    @Test fun theMovePopUpShowsPlacesWithLiveData() {
        val live = best.format!!.copy(rankOnly = true)
        show(400.dp, 1f) { NameFilterSheet(FilterGroup.MOVE, data, live, {}, {}) }
        compose.onNodeWithText("used #1", useUnmergedTree = true).assertExists()
    }
}
