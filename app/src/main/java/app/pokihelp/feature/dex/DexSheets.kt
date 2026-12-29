package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.LocalProMode
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.ChoiceGrid
import app.pokihelp.core.designsystem.components.FilterSwitchRow
import app.pokihelp.core.designsystem.components.FilterValueRow
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PickLine
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TypeChoiceGrid
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY

/**
 * The Sort pop-up: what to sort by, read down and then across, and which way round. A tap sorts at once; the pop-up stays open so both can be
 * changed. "Shown value", closed at first, picks what stands at the end of the rows without changing the order.
 */
@Composable
internal fun DexSortDialog(
    f: DexFilters, onSort: (DexOrder) -> Unit, onHighFirst: (Boolean) -> Unit, onDismiss: () -> Unit, onColumn: (DexColumn) -> Unit = {}, pro: Boolean = LocalProMode.current,
) = PickerDialog("Sort", onDismiss) {
    // The last rows keep 4 dp of their touch target below and above the drawn tile, so the paddings around them are 4 less.
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = 12.dp)) {
        SectionLabel("Column")
        val half = (DexOrder.entries.size + 1) / 2
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DexOrder.entries.chunked(half).forEach { side ->
                Column(Modifier.weight(1f)) { side.forEach { o -> PickLine(o.title, o == f.sort, { onSort(o) }, Modifier.fillMaxWidth()) } }
            }
        }
        SectionLabel("Order", Modifier.padding(top = Spacing.sm).offset(y = Spacing.xs)) // the tiles under it have their own 4 dp above
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PickLine("Low to high", !f.highFirst, { onHighFirst(false) }, Modifier.weight(1f))
            PickLine("High to low", f.highFirst, { onHighFirst(true) }, Modifier.weight(1f))
        }
        var open by rememberSaveable { mutableStateOf(false) }
        SectionLabel(SHOWN_VALUE, open = open, onToggle = { open = !open })
        // The Pro rows hold the six stats already.
        if (open) Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val shown = DexColumn.entries.filter { !pro || it !in PRO_STATS }
            shown.chunked((shown.size + 1) / 2).forEach { side ->
                Column(Modifier.weight(1f)) { side.forEach { c -> PickLine(c.title, c == dexShownColumn(f.column, pro), { onColumn(c) }, Modifier.fillMaxWidth()) } }
            }
        }
    }
}

/** The Sort pop-up's closed part: what stands at the end of the rows. */
internal const val SHOWN_VALUE = "Shown value"

/** The frame of the Dex's two filter sheets: [title], "Clear" while something [on] can be cleared, the rows, and the gold button that shows what is left. */
@Composable
private fun FilterSheetFrame(title: String, on: Boolean, onClear: () -> Unit, show: String, empty: Boolean, onDismiss: () -> Unit, rows: @Composable ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss, title = title, titleAction = if (on) ({ TextLink("Clear", onClear, Modifier.padding(horizontal = 12.dp), spoken = "Clear all filters") }) else null) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg), content = rows)
        PixelButton(show, onDismiss, Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Rhythm.block, bottom = Spacing.lg), enabled = !empty)
    }

/** "Show 24 Pokémon", "Show 1 move", "No moves found"; "Show moves" while the count is not known yet (null). */
internal fun showResultsText(n: Int?, one: String, many: String): String = when (n) { null -> "Show $many"; 0 -> "No $many found"; 1 -> "Show 1 $one"; else -> "Show $n $many" }

/**
 * The Pokémon tab's filter sheet: one row for each kind with what is set, two switches, and how many Pokémon are left. [filters] are the ones
 * in the search text; each row opens its own picker, which comes back here.
 */
@Composable
internal fun DexFilterSheet(
    f: DexFilters, filters: List<QueryFilter>, results: Int?, onType: () -> Unit, onGroup: (FilterGroup) -> Unit, onOpenMatchFinder: () -> Unit,
    onOwnedOnly: () -> Unit, onFavouritesOnly: () -> Unit, onClear: () -> Unit, onDismiss: () -> Unit,
) = FilterSheetFrame("Filter Pokémon", dexFilterCount(filters, f) > 0, onClear, showResultsText(results, "Pokémon", "Pokémon"), results == 0, onDismiss) {
    FilterValueRow("Type", null, onType, types = (f.pokemonTypes + filters.filterIsInstance<QueryFilter.Type>().map { it.type }).distinct())
    FilterGroup.entries.forEach { g ->
        PixelDivider()
        FilterValueRow(g.label, filterValueText(g, filters), { onGroup(g) })
    }
    if (WEAKNESS_READY) { PixelDivider(); FilterValueRow("By matchup", null, onOpenMatchFinder) }
    if (COLLECTION_READY) { PixelDivider(); FilterSwitchRow("Owned only", f.ownedOnly, { onOwnedOnly() }) }
    PixelDivider()
    FilterSwitchRow("Favourites only", f.favouritesOnly, { onFavouritesOnly() })
}

/**
 * The Moves tab's filter sheet: Type, Category and Kind, each opening in place, one at a time. [start]: the part whose chip was tapped.
 * [common] adds the switch for the moves most of its sets carry (the Pokémon page; null: no such numbers).
 */
@Composable
internal fun MoveFilterSheet(
    f: DexFilters, start: MovePart?, kinds: List<Pair<MoveKind, Int>>, results: Int?, onTypes: (Set<String>) -> Unit, onCategory: (String) -> Unit, onKind: (MoveKind) -> Unit,
    onClear: () -> Unit, common: Boolean? = null, onCommon: () -> Unit = {}, onDismiss: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(start) }
    FilterSheetFrame("Filter moves", common == true || MovePart.entries.any { movePartPicks(it, f).isNotEmpty() }, onClear, showResultsText(results, "move", "moves"), results == 0, onDismiss) {
        listOf(MovePart.TYPE, MovePart.CATEGORY, MovePart.KIND).forEachIndexed { i, part ->
            if (i > 0) PixelDivider()
            val picks = movePartPicks(part, f)
            val on = open == part
            // Open, a part with many choices says how many are picked: the chips under it show which.
            val value = if (on && part == MovePart.TYPE && picks.isNotEmpty()) "${picks.size} picked" else picks.joinToString().ifEmpty { null }
            FilterValueRow(part.label, value, { open = if (on) null else part }, types = if (part == MovePart.TYPE && !on) picks else emptyList(), open = on)
            if (on) MovePartChoices(part, f, kinds, onTypes, onCategory, onKind)
        }
        if (common != null) {
            PixelDivider()
            FilterSwitchRow("Common moves only", common, { onCommon() })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovePartChoices(part: MovePart, f: DexFilters, kinds: List<Pair<MoveKind, Int>>, onTypes: (Set<String>) -> Unit, onCategory: (String) -> Unit, onKind: (MoveKind) -> Unit) {
    val room = Modifier.padding(bottom = Rhythm.block)
    when (part) {
        MovePart.TYPE -> TypeChoiceGrid(f.moveTypes, { onTypes(if (it in f.moveTypes) f.moveTypes - it else f.moveTypes + it) }, room)
        MovePart.CATEGORY -> ChoiceGrid(CATEGORIES, 3, room) { c, m ->
            PixelFilterChip(c, c in f.categories, { onCategory(c) }, m, maxLines = 1, pad = 2.dp, leading = { MoveCategorySymbol(c, nameOnLongPress = false) })
        }
        MovePart.KIND -> FlowRow(room.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Every kind shows; one without a move is off, unless it is picked and has to come off.
            kinds.forEach { (k, n) -> PixelFilterChip(k.label, k in f.kinds, { onKind(k) }, Modifier.semantics { contentDescription = k.label }, enabled = n > 0 || k in f.kinds, maxLines = 1) }
        }
    }
}
