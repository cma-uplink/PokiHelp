package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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

/** Whether buttons of [widthsDp] fit side by side, [gapDp] apart, in [availableDp]. */
internal fun dexButtonsFit(availableDp: Float, widthsDp: List<Float>, gapDp: Float = 8f): Boolean =
    widthsDp.sum() + gapDp * (widthsDp.size - 1).coerceAtLeast(0) <= availableDp

/**
 * Wave 3 item 13: the list controls in one or two rows of one height (48 dp). The search field, then Sort ▾ (wave 3 follow-up:
 * its sheet also picks the right column), Filters (sliders, ink with its notch and a count while any is on) and Forms (a toggle),
 * every one the same raised button. They join the search row when all fit beside a 200 dp field (tablets); else they take one
 * row under it that never scrolls: each button as wide as its label; when that is too wide, Sort drops its "Sort: " word, and
 * when even that is too wide, the buttons share the row by their widths and a label ends in "…" (spoken whole).
 * No intrinsic-height row: every piece is 48 dp at least on its own.
 */
@Composable
internal fun DexControlRow(
    f: DexFilters, filterCount: Int, onQuery: (String) -> Unit, onSearchUsed: (String) -> Unit, focus: FocusRequester,
    onFocusChange: (Boolean) -> Unit, onSort: () -> Unit, onFilters: () -> Unit,
    onShowForms: () -> Unit = {},
) {
    val controls = dexControls(f.tab)
    val pokemon = f.tab == DexTab.POKEMON
    val sort = DexControl.SORT in controls
    // Each button is as wide as its own label: the row stays as short as it can.
    val sortDp = if (sort) rememberDropButtonDp(listOf(sortButtonText(f.sort))) else 0f
    val sortShortDp = if (sort) rememberDropButtonDp(listOf(f.sort.label)) else 0f
    val filtersDp = if (DexControl.FILTERS in controls) rememberDropButtonDp(listOf(dexFiltersText(filterCount))) else 0f // the chevron's room holds the icon
    val formsDp = if (pokemon) rememberDropButtonDp(listOf(FORMS_TOGGLE)) - 22f else 0f // no chevron
    fun slack(dps: List<Float>) = dps.filter { it > 0f }.map { it + BUTTON_SLACK_DP }
    val widths = slack(listOf(sortDp, filtersDp, formsDp))
    val shortWidths = slack(listOf(sortShortDp, filtersDp, formsDp))
    // A field scrolled away must not leave the recent list open.
    DisposableEffect(Unit) { onDispose { onFocusChange(false) } }
    val search: @Composable (Modifier) -> Unit = { m ->
        PixelSearchBar(
            f.query, onQuery, dexSearchHint(f.tab), m, onSearch = { onSearchUsed(f.query) },
            focusRequester = focus, onFocusChange = onFocusChange,
        )
    }
    // [size] gives each button its width from its measured label: fixed, or its share of a row too short for them all.
    val buttons: @Composable RowScope.(shortSort: Boolean, size: RowScope.(Float) -> Modifier) -> Unit = { shortSort, size ->
        // "Sort" and its value are one label: the button takes one style.
        if (sort) DropButton(
            if (shortSort) f.sort.label else sortButtonText(f.sort), onSort, size(if (shortSort) sortShortDp else sortDp),
            spoken = "Sort by ${f.sort.spoken}. Change",
        )
        if (DexControl.FILTERS in controls) DropButton(
            dexFiltersText(filterCount), onFilters, size(filtersDp), on = filterCount > 0, icon = SlidersIcon, chevron = false,
            spoken = if (filterCount == 0) "Add a filter" else "Filters, $filterCount on",
        )
        if (pokemon) DropButton(FORMS_TOGGLE, onShowForms, size(formsDp), on = f.showForms, chevron = false, toggle = true, spoken = "Show forms")
    }
    val fixed: RowScope.(Float) -> Modifier = { dp -> Modifier.width((dp + BUTTON_SLACK_DP).dp) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val avail = maxWidth.value
        if (dexOneRowFits(avail, widths)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            search(Modifier.weight(1f))
            buttons(false, fixed)
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            search(Modifier.fillMaxWidth())
            val shortSort = !dexButtonsFit(avail, widths)
            val squeeze = shortSort && !dexButtonsFit(avail, shortWidths)
            val shared: RowScope.(Float) -> Modifier = { dp -> Modifier.weight(dp + BUTTON_SLACK_DP) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                buttons(shortSort, if (squeeze) shared else fixed)
            }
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
