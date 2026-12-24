package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.DexSort
import app.pokihelp.core.domain.QueryFilter

internal val SORTS = listOf(DexSort.NUMBER to "No.", DexSort.NAME to "Name", DexSort.BST to "BST", DexSort.SPEED to "Speed")
internal val SORT_SPOKEN = listOf("Dex number", "Name", "Base stat total", "Speed")
internal val CATEGORIES = listOf("Physical", "Special", "Status")

/** The search field needs [minSearchDp] beside the buttons; [filtersDp] is always the widest label ("Filters: 9") so a filter never flips the layout. */
internal fun dexControlsFit(availableDp: Float, sortDp: Float, filtersDp: Float, minSearchDp: Float = 120f, gapDp: Float = 8f): Boolean =
    minSearchDp + gapDp + sortDp + gapDp + filtersDp <= availableDp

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

/** The widest of [texts] as a button draws it: label width, side padding and (with an icon) 20 dp glyph and its 8 dp gap. */
@Composable
private fun rememberWidestButtonDp(texts: List<String>, icon: Boolean): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val label = MaterialTheme.pokiType.label
    val pad = narrowPad(14.dp, 10.dp)
    return remember(texts, icon, label, pad, density, measurer) {
        val widest = texts.maxOf { measurer.measure(it, label.forLabel(it), softWrap = false, maxLines = 1).size.width }
        with(density) { widest.toDp().value } + pad.value * 2 + if (icon) 28f else 0f
    }
}

/**
 * Search, Sort and Filters in one row. Where they do not fit (large text, 320 dp) Sort and Filters go under the field as equal halves.
 * The width is measured outside the intrinsic-height Row, so no constraints reader sits inside it.
 */
@Composable
internal fun DexControlRow(
    f: DexFilters, filterCount: Int, onQuery: (String) -> Unit, onSearchUsed: (String) -> Unit, focus: FocusRequester,
    onFocusChange: (Boolean) -> Unit, onSort: () -> Unit, onFilters: () -> Unit,
) {
    val controls = dexControls(f.tab)
    val sortShort = SORTS.first { it.first == f.sort }.second
    val sortDp = if (DexControl.SORT in controls) rememberWidestButtonDp(SORTS.map { "Sort ${it.second}" }, icon = false) else 0f
    val filtersDp = if (DexControl.FILTERS in controls) rememberWidestButtonDp(listOf("Filters: 9"), icon = true) else 0f
    // A field scrolled away must not leave the recent list open.
    DisposableEffect(Unit) { onDispose { onFocusChange(false) } }
    val search: @Composable (Modifier) -> Unit = { m ->
        PixelSearchBar(
            f.query, onQuery, dexSearchHint(f.tab), m, onSearch = { onSearchUsed(f.query) },
            focusRequester = focus, onFocusChange = onFocusChange,
        )
    }
    val sortButton: @Composable (Modifier) -> Unit = { m ->
        // "Sort" and its value are one label: the button takes one style.
        PixelButton(
            "Sort $sortShort", onSort, m, PixelButtonStyle.Secondary,
            spokenText = "Sort by ${SORT_SPOKEN[SORTS.indexOfFirst { it.first == f.sort }]}. Change",
        )
    }
    val filtersButton: @Composable (Modifier) -> Unit = { m ->
        PixelButton(
            if (filterCount == 0) "Filters" else "Filters: $filterCount", onFilters, m,
            if (filterCount == 0) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, icon = PixelIcons.plus,
            spokenText = if (filterCount == 0) "Add a filter" else "Filters, $filterCount on",
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        // With no Sort button there is one gap fewer: add it back so the same formula holds.
        val room = maxWidth.value + if (DexControl.SORT in controls) 0f else 8f
        val fits = controls.isEmpty() || dexControlsFit(room, sortDp, filtersDp)
        if (fits) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            search(Modifier.weight(1f).fillMaxHeight())
            if (DexControl.SORT in controls) sortButton(Modifier.fillMaxHeight())
            if (DexControl.FILTERS in controls) filtersButton(Modifier.fillMaxHeight())
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            search(Modifier)
            ButtonPair(Modifier) { m ->
                if (DexControl.SORT in controls) sortButton(m)
                if (DexControl.FILTERS in controls) filtersButton(m)
            }
        }
    }
}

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
                    PixelFilterChip(c.label, true, c.remove, Modifier.asButton(c.spoken, c.remove), leading = { PixelIcon(PixelIcons.cross, null) })
                }
            }
        }
    }
}
