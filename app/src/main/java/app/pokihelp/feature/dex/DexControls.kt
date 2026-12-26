package app.pokihelp.feature.dex

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.domain.QueryFilter

/** B6: the Sort button's words, "Sort: No."; the chevron after them says it opens a list. */
internal fun sortButtonText(sort: DexOrder): String = "Sort: ${sort.label}"
internal val CATEGORIES = listOf("Physical", "Special", "Status")

/** The search field needs [minSearchDp] beside the buttons; [filtersDp] is always the widest label ("Filters: 9") so a filter never flips the layout. */
internal fun dexControlsFit(availableDp: Float, sortDp: Float, filtersDp: Float, minSearchDp: Float = 120f, gapDp: Float = 8f): Boolean =
    dexOneRowFits(availableDp, listOf(sortDp, filtersDp), minSearchDp, gapDp)

internal enum class DexControl { SORT, FILTERS }

/** Which buttons sit beside the search field on each tab (Q64). */
/** "Search Pokémon", "Search moves": the tab name lower-cased, except Pokémon, which is a name and keeps its capital (item 35). */
internal fun dexSearchHint(tab: DexTab): String = "Search " + if (tab == DexTab.POKEMON) tab.label else tab.label.lowercase()

internal fun dexControls(tab: DexTab): List<DexControl> = when (tab) {
    DexTab.POKEMON -> listOf(DexControl.SORT, DexControl.FILTERS)
    DexTab.MOVES -> listOf(DexControl.FILTERS)
    DexTab.ABILITIES, DexTab.ITEMS -> emptyList()
}

/** A filter that is on, drawn as a removable chip. */
internal data class ActiveChip(val label: String, val spoken: String, val remove: () -> Unit)

/**
 * The chips under the control row. Typed query filters keep their own chips ([filters]); on the Pokémon tab
 * `activeChips(...).size + filters.size == dexFilterCount(filters, f)`.
 */
internal fun activeChips(
    f: DexFilters, filters: List<QueryFilter>, onTypes: (Set<String>) -> Unit, onOwnedOnly: () -> Unit, onFavouritesOnly: () -> Unit,
    onCategory: (String) -> Unit, onKind: (MoveKind) -> Unit = {},
): List<ActiveChip> = when (f.tab) {
    DexTab.POKEMON -> f.pokemonTypes.map { t -> ActiveChip(t, "$t filter. Remove") { onTypes(f.pokemonTypes.toSet() - t) } } +
        listOfNotNull(
            if (f.ownedOnly) ActiveChip("Owned", "Owned filter. Remove", onOwnedOnly) else null,
            if (f.favouritesOnly) ActiveChip("Favourites", "Favourites filter. Remove", onFavouritesOnly) else null,
        )
    DexTab.MOVES -> f.moveTypes.map { t -> ActiveChip(t, "$t filter. Remove") { onTypes(f.moveTypes - t) } } +
        CATEGORIES.filter { it in f.categories }.map { c -> ActiveChip(c, "$c filter. Remove") { onCategory(c) } } +
        MoveKind.entries.filter { it in f.kinds }.map { k -> ActiveChip(k.label, "${k.label} filter. Remove") { onKind(k) } }
    else -> emptyList()
}

/** Wave 3 item 13: the Filters button's words, "Filters" or "Filters: 2". */
internal fun dexFiltersText(n: Int): String = if (n == 0) "Filters" else "Filters: $n"

/** Whether the search field (at least [minSearchDp]) and every control of [controlDps] fit one row of [availableDp]. */
internal fun dexOneRowFits(availableDp: Float, controlDps: List<Float>, minSearchDp: Float = 200f, gapDp: Float = 8f): Boolean =
    controlDps.isEmpty() || minSearchDp + controlDps.sumOf { (it + gapDp).toDouble() }.toFloat() <= availableDp

/**
 * Wave 3 item 13: the list controls in one or two rows of one height (48 dp). The search field, then Sort ▾, Filters (sliders,
 * ink with its notch and a count while any is on), Forms (a toggle) and Column ▾, every one the same raised button. They join the
 * search row when all fit beside a 200 dp field (tablets); else they take one row under it that scrolls sideways at large text.
 * No intrinsic-height row: every piece is 48 dp at least on its own.
 */
@Composable
internal fun DexControlRow(
    f: DexFilters, filterCount: Int, onQuery: (String) -> Unit, onSearchUsed: (String) -> Unit, focus: FocusRequester,
    onFocusChange: (Boolean) -> Unit, onSort: () -> Unit, onFilters: () -> Unit,
    onShowForms: () -> Unit = {}, onColumn: () -> Unit = {},
) {
    val controls = dexControls(f.tab)
    val pokemon = f.tab == DexTab.POKEMON
    // Each button is as wide as its own label: the row stays as short as it can, so more of it shows before it scrolls.
    val sortDp = if (DexControl.SORT in controls) rememberDropButtonDp(listOf(sortButtonText(f.sort))) else 0f
    val filtersDp = if (DexControl.FILTERS in controls) rememberDropButtonDp(listOf(dexFiltersText(filterCount))) else 0f // the chevron's room holds the icon
    val formsDp = if (pokemon) rememberDropButtonDp(listOf(FORMS_TOGGLE)) - 22f else 0f // no chevron
    val columnDp = if (pokemon) rememberDropButtonDp(listOf(columnChipText(f.column))) else 0f
    val widths = listOf(sortDp, filtersDp, formsDp, columnDp).filter { it > 0f }.map { it + BUTTON_SLACK_DP }
    // A field scrolled away must not leave the recent list open.
    DisposableEffect(Unit) { onDispose { onFocusChange(false) } }
    val search: @Composable (Modifier) -> Unit = { m ->
        PixelSearchBar(
            f.query, onQuery, dexSearchHint(f.tab), m, onSearch = { onSearchUsed(f.query) },
            focusRequester = focus, onFocusChange = onFocusChange,
        )
    }
    // A button in the sideways scroll needs a bounded width, so its label (weighted, to end in "…" when squeezed) is drawn.
    fun w(dp: Float) = Modifier.width((dp + BUTTON_SLACK_DP).dp)
    val buttons: @Composable () -> Unit = {
        // "Sort" and its value are one label: the button takes one style.
        if (DexControl.SORT in controls) DropButton(sortButtonText(f.sort), onSort, w(sortDp), spoken = "Sort by ${f.sort.spoken}. Change")
        if (DexControl.FILTERS in controls) DropButton(
            dexFiltersText(filterCount), onFilters, w(filtersDp), on = filterCount > 0, icon = SlidersIcon, chevron = false,
            spoken = if (filterCount == 0) "Add a filter" else "Filters, $filterCount on",
        )
        if (pokemon) {
            DropButton(FORMS_TOGGLE, onShowForms, w(formsDp), on = f.showForms, chevron = false, toggle = true, spoken = "Show forms")
            DropButton(columnChipText(f.column), onColumn, w(columnDp), spoken = "Right column shows ${f.column.spoken}. Change")
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (dexOneRowFits(maxWidth.value, widths)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            search(Modifier.weight(1f))
            buttons()
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            search(Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) { buttons() }
        }
    }
}

/** Room for the buttons' 1 dp edges and rounding, so a measured label never ends in "…". */
private const val BUTTON_SLACK_DP = 4f

/** B5: the forms toggle's words (off by default). */
internal const val FORMS_TOGGLE = "Forms"

/** The filters that are on, as chips you tap to remove. Query chips come first (they remove their own text), then [chips]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DexActiveChips(filters: List<QueryFilter>, onRemoveQuery: (QueryFilter) -> Unit, chips: List<ActiveChip>, modifier: Modifier = Modifier) {
    if (filters.isEmpty() && chips.isEmpty()) return
    Column(modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchFilterChips(filters, onRemoveQuery)
        if (chips.isNotEmpty()) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LabelGroup(chips.map { it.label }) {
                chips.forEach { c ->
                    PixelFilterChip(c.label, true, c.remove, Modifier.asButton(c.spoken, c.remove), leading = { PixelIcon(PixelIcons.close, null) })
                }
            }
        }
    }
}
