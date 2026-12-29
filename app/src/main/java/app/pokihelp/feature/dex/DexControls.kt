package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.isLargeText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.teams.page.ItemCategory

/** B6: the Sort button's words, "Sort: No."; the chevron after them says it opens a list. */
internal fun sortButtonText(sort: DexOrder): String = "Sort: ${sort.label}"
internal val CATEGORIES = listOf("Physical", "Special", "Status")

/** "Search 370 Pokémon" with the real [count], "Search Pokémon" before the data is there, "Search moves" on the other tabs. */
internal fun dexSearchHint(tab: DexTab, count: Int = 0): String = when {
    tab != DexTab.POKEMON -> "Search " + tab.label.lowercase()
    count > 0 -> "Search $count ${tab.label}"
    else -> "Search ${tab.label}"
}

/** The parts of the move filter sheet, each with its own chip on the Moves tab, in the chips' order. */
enum class MovePart(val label: String) { CATEGORY("Category"), TYPE("Type"), KIND("Kind") }

/** What is picked in [part], in the order the sheet shows it. */
internal fun movePartPicks(part: MovePart, f: DexFilters): List<String> = when (part) {
    MovePart.CATEGORY -> CATEGORIES.filter { it in f.categories }
    MovePart.TYPE -> f.moveTypes.toList()
    MovePart.KIND -> MoveKind.entries.filter { it in f.kinds }.map { it.label }
}

/** A part's chip: its name while nothing is picked, the one picked ("Fire"), or how many ("Type: 2"). */
internal fun movePartLabel(part: MovePart, f: DexFilters): String =
    movePartPicks(part, f).let { when (it.size) { 0 -> part.label; 1 -> it[0]; else -> "${part.label}: ${it.size}" } }

/** A filter that is on, drawn as a removable chip. [type]: a type filter, with its symbol; [star]: Favourites; [category]: a move category, with its badge; [unknown]: typed, but not understood. */
internal data class ActiveChip(val label: String, val spoken: String, val type: String? = null, val star: Boolean = false, val unknown: Boolean = false, val category: String? = null, val remove: () -> Unit)

/** The chips under the Pokémon tab's controls: one for every filter that is on, so `activeChips(...).size == dexFilterCount(filters, f)`. */
internal fun activeChips(
    f: DexFilters, filters: List<QueryFilter>, onTypes: (Set<String>) -> Unit, onOwnedOnly: () -> Unit, onFavouritesOnly: () -> Unit, onRemoveQuery: (QueryFilter) -> Unit = {},
): List<ActiveChip> = if (f.tab != DexTab.POKEMON) emptyList() else
    f.pokemonTypes.map { t -> ActiveChip(t, "$t filter. Remove", type = t) { onTypes(f.pokemonTypes.toSet() - t) } } +
        filters.map { q ->
            ActiveChip(shortFilterLabel(q), "${shortFilterLabel(q)} filter. Remove", type = (q as? QueryFilter.Type)?.type, unknown = q is QueryFilter.Unknown) { onRemoveQuery(q) }
        } +
        listOfNotNull(
            if (f.ownedOnly) ActiveChip("Owned", "Owned filter. Remove", remove = onOwnedOnly) else null,
            if (f.favouritesOnly) ActiveChip("Favourites", "Favourites filter. Remove", star = true, remove = onFavouritesOnly) else null,
        )

/** Wave 3 item 13: the Filters button's words, "Filters" or "Filters: 2". */
internal fun dexFiltersText(n: Int): String = if (n == 0) "Filters" else "Filters: $n"

/** B5: the forms toggle's words (off by default). */
internal const val FORMS_TOGGLE = "Forms"

/**
 * The list controls: the search field, then one row of chips that never wraps or scrolls. Pokémon: Sort, Filters (ink with a count while
 * any is on) and Forms; Moves: Category, Type and Kind, each opening the filter sheet at its own part and showing what is picked; Items:
 * the item categories ([itemChips]) with "+N" for the ones that do not fit; Abilities: nothing. When Sort, Filters and Forms do not
 * fit (large text), first the Filters symbol goes, then the word "Sort:", and last the three share the row.
 */
@Composable
internal fun DexControlRow(
    f: DexFilters, filterCount: Int, onQuery: (String) -> Unit, onSearchUsed: (String) -> Unit, focus: FocusRequester,
    onFocusChange: (Boolean) -> Unit, onSort: () -> Unit, onFilters: () -> Unit,
    onShowForms: () -> Unit = {}, onMovePart: (MovePart) -> Unit = {}, itemChips: List<FilterOption> = emptyList(), onItemChips: () -> Unit = {}, count: Int = 0,
) {
    // A field scrolled away must not leave the recent list open.
    DisposableEffect(Unit) { onDispose { onFocusChange(false) } }
    Column(Modifier.fillMaxWidth()) {
        PixelSearchBar(f.query, onQuery, dexSearchHint(f.tab, count), onSearch = { onSearchUsed(f.query) }, focusRequester = focus, onFocusChange = onFocusChange)
        when (f.tab) {
            DexTab.POKEMON -> FirstThatFits(
                listOf(!isLargeText() to sortButtonText(f.sort), false to sortButtonText(f.sort), false to f.sort.label).map { (icon, sort) ->
                    { PokemonChips(f, filterCount, icon, sort, onSort, onFilters, onShowForms) }
                },
            ) { PokemonChips(f, filterCount, false, f.sort.label, onSort, onFilters, onShowForms, Modifier.fillMaxWidth()) { Modifier.weight(1f, fill = false) } }
            DexTab.MOVES -> ChipRow { MovePart.entries.forEach { p ->
                val picks = movePartPicks(p, f)
                PixelFilterChip(
                    movePartLabel(p, f), picks.isNotEmpty(), { onMovePart(p) }, Modifier.weight(1f, fill = false), opensList = true, role = Role.Button, maxLines = 1,
                    spoken = "${p.label}: ${picks.joinToString().ifEmpty { "any" }}. Change",
                )
            } }
            DexTab.ABILITIES -> Unit
            DexTab.ITEMS -> if (itemChips.isNotEmpty()) OneRowChips(itemChips.size, { "$it more kinds of item" }, onItemChips, Modifier.fillMaxWidth()) {
                itemChips.forEach { PixelFilterChip(it.label, it.selected, it.onClick, role = Role.RadioButton, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun ChipRow(modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable RowScope.() -> Unit) =
    Row(modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun PokemonChips(
    f: DexFilters, filterCount: Int, icon: Boolean, sort: String, onSort: () -> Unit, onFilters: () -> Unit, onShowForms: () -> Unit,
    modifier: Modifier = Modifier, share: RowScope.() -> Modifier = { Modifier },
) = ChipRow(modifier) {
    PixelFilterChip(sort, false, onSort, share(), opensList = true, role = Role.Button, maxLines = 1, spoken = "Sort by ${f.sort.spoken}. Change")
    PixelFilterChip(
        dexFiltersText(filterCount), filterCount > 0, onFilters, share(), role = Role.Button, maxLines = 1, leading = if (icon) ({ PixelGlyph(Glyphs.sliders) }) else null,
        spoken = if (filterCount == 0) "Add a filter" else "Filters, $filterCount on",
    )
    PixelFilterChip(FORMS_TOGGLE, f.showForms, onShowForms, share(), maxLines = 1, spoken = "Show forms")
}

/** The first of [choices] that fits the width on its own, else [last], which gets exactly that width. */
@Composable
private fun FirstThatFits(choices: List<@Composable () -> Unit>, last: @Composable () -> Unit) = SubcomposeLayout(Modifier.fillMaxWidth()) { k ->
    val fits = choices.indices.firstNotNullOfOrNull { i ->
        subcompose(i, choices[i]).map { it.measure(Constraints()) }.takeIf { ps -> ps.all { it.width <= k.maxWidth } }
    }
    val shown = fits ?: subcompose("last", last).map { it.measure(Constraints(maxWidth = k.maxWidth)) }
    layout(k.maxWidth, shown.maxOf { it.height }) { shown.forEach { it.placeRelative(0, 0) } }
}

/** The filters that are on, in one line of chips a tap removes; when they do not all fit, "+N" opens the filter sheet ([onMore]). */
@Composable
internal fun DexActiveChips(chips: List<ActiveChip>, onMore: () -> Unit, modifier: Modifier = Modifier) {
    if (chips.isEmpty()) return
    OneRowChips(chips.size, { "$it more filters" }, onMore, modifier.fillMaxWidth()) { chips.forEach { ActiveFilterChip(it) } }
}

@Composable
internal fun ActiveFilterChip(c: ActiveChip) = PixelFilterChip(
    c.label, !c.unknown, {}, maxLines = 1, spoken = c.spoken, onRemove = c.remove,
    leading = when {
        c.unknown -> ({ StatusMark(StatusTone.WARN) })
        c.type != null -> ({ TypeIcon(c.type, nameOnLongPress = false) })
        c.category != null -> ({ MoveCategorySymbol(c.category, nameOnLongPress = false) })
        c.star -> ({ PixelGlyph(Glyphs.star, 13.dp) })
        else -> null
    },
)

/** The Items tab's chips for the [present] categories, in the row's order: Popular, Choice and Berries first, the rest after them. */
internal fun dexItemChips(present: List<ItemCategory>): List<ItemCategory> =
    listOf(ItemCategory.POPULAR, ItemCategory.CHOICE, ItemCategory.BERRIES).filter { it in present }.let { first -> first + (present - first.toSet()) }
