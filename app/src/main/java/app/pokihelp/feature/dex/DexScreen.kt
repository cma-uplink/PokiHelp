package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning


import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.layout
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MoveCategoryTile
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.DexSort
import app.pokihelp.core.domain.ParsedQuery
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import app.pokihelp.core.data.ownedKey
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.core.domain.removeToken
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import app.pokihelp.core.designsystem.components.TypeFilterButton
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.core.designsystem.components.AppIcon

private val SORTS = listOf(DexSort.NUMBER to "No.", DexSort.NAME to "Name", DexSort.BST to "BST", DexSort.SPEED to "Speed")
private val SORT_SPOKEN = listOf("Dex number", "Name", "Base stat total", "Speed")
private val CATEGORIES = listOf("Physical", "Special", "Status")
/** Short windows (under 480dp, e.g. landscape phones) and Compact widths scroll the filters with the list. Pass the height without the IME. */
fun dexHeaderScrolls(heightDp: Float): Boolean = heightDp < 480f

/** Under this many dp per unit of font scale the sort bar, the chip row and the search field are too much above a list. */
fun dexHeaderIsTight(widthDp: Float, fontScale: Float): Boolean = widthDp / fontScale < 380f


@Composable
fun DexScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
    searchRequests: Flow<String> = emptyFlow(), focusRequests: Flow<Unit> = emptyFlow(),
    // Team brain hooks for SP1 (spec 6.3): the empty Owned list's "Open My Pokémon" and the "By matchup" chip.
    onOpenCollection: () -> Unit = {}, onOpenMatchFinder: () -> Unit = {},
    onOpenAbility: (String) -> Unit = {}, onOpenItem: (String) -> Unit = {},
) {
    val vm: DexViewModel = viewModel()
    val f by vm.filters.collectAsStateWithLifecycle()
    // Home's "Open in Dex" hands its query over here.
    LaunchedEffect(searchRequests) { searchRequests.collect(vm::openSearch) }
    val recents = rememberRecentSearches()
    val container = LocalAppContainer.current
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val favourites by container.preferences.favoriteSpecies.collectAsStateWithLifecycle(emptySet())
    val shinySpecies by container.preferences.shinySpecies.collectAsStateWithLifecycle(emptySet())
    DexContent(
        data, f, vm::onTab, vm::onQuery, vm::onSort, vm::onTypes, vm::onCategory, vm::clearFilters, onOpenPokemon, modifier,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, focusRequests = focusRequests,
        owned = owned, onOwnedOnly = vm::onOwnedOnly, onOpenCollection = onOpenCollection, onOpenMatchFinder = onOpenMatchFinder,
        onOpenAbility = onOpenAbility, onOpenItem = onOpenItem, favourites = favourites, onFavouritesOnly = vm::onFavouritesOnly,
        shinySpecies = shinySpecies,
    )
}

@Composable
fun DexContent(
    data: GameData,
    f: DexFilters,
    onTab: (DexTab) -> Unit,
    onQuery: (String) -> Unit,
    onSort: (DexSort) -> Unit,
    onTypes: (Set<String>) -> Unit,
    onCategory: (String) -> Unit,
    onClear: () -> Unit,
    onOpenPokemon: (String) -> Unit,
    modifier: Modifier = Modifier,
    recentSearches: List<String> = emptyList(),
    onSearchUsed: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    focusRequests: Flow<Unit> = emptyFlow(),
    owned: Set<String> = emptySet(), // My Pokémon ids: the row badge and the Owned chip (spec 6.3)
    onOwnedOnly: () -> Unit = {},
    onOpenCollection: () -> Unit = {},
    onOpenMatchFinder: () -> Unit = {},
    onOpenAbility: (String) -> Unit = {},
    onOpenItem: (String) -> Unit = {},
    favourites: Set<String> = emptySet(), // starred ids: the Favourites chip
    onFavouritesOnly: () -> Unit = {},
    shinySpecies: Set<String> = emptySet(), // Dex rows the user keeps shiny: the row sprite shows it
) {
    var moveId by rememberSaveable { mutableStateOf<String?>(null) }
    val pokemonTab = f.tab == DexTab.POKEMON
    if (pokemonTab) HelpInTopBar(DEX_HELP)
    // Parsed once per keystroke; only the Pokémon tab understands filters.
    val parsed = remember(data, f.query, pokemonTab) { if (pokemonTab) parseQuery(f.query, data) else ParsedQuery(f.query, emptyList()) }
    val rows = remember(data, f, parsed, owned, favourites) { dexRows(data, f, parsed, owned, favourites) }
    val filters = parsed.filters
    var focused by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    // The Search app shortcut focuses the box and raises the keyboard. The box may sit in the list's lazy header, which is
    // composed a frame or more later (or scrolled away on a warm start), so go to the top and retry until it takes focus.
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusRequests) {
        focusRequests.collect {
            // Only a laid-out grid: scrolling one that isn't shown (empty state on tablets) would wait, then grab focus much later.
            if (grid.layoutInfo.totalItemsCount > 0) runCatching { grid.scrollToItem(0) }
            for (frame in 0 until 10) {
                if (focused) break
                runCatching { focus.requestFocus() }
                withFrameNanos {}
            }
            if (focused) keyboard?.show()
        }
    }
    var sheet by rememberSaveable { mutableStateOf<FilterKind?>(null) }
    @OptIn(ExperimentalLayoutApi::class) val imeOpen = WindowInsets.isImeVisible
    val focusManager = LocalFocusManager.current
    LaunchedEffect(sheet) { if (sheet != null) focusManager.clearFocus() } // a picker takes over from the search field
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    // A search counts as used when a Pokémon is opened from it.
    val openFromList: (String) -> Unit = { id -> if (f.query.isNotBlank()) onSearchUsed(f.query); onOpenPokemon(id) }
    val (species, moves, abilities, items) = rows
    val pad = screenPadding()
    val rowPad = Modifier.padding(horizontal = pad)

    // [tight]: no room for the sort bar and the chip row, so two buttons open the same choices (see [dexHeaderIsTight]).
    val header: @Composable (Boolean) -> Unit = { tight ->
        // Compact header: voxel identity beside the search field, tight vertical gaps, one-row sort and a scrolling chip row.
        Row(Modifier.padding(start = pad, end = pad, top = Spacing.sm, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (!tight) AppIcon(IconMeaning.Dex, null) // the tab bar already shows it
            PixelSearchBar(
                f.query, onQuery, "Search ${f.tab.label.lowercase()}", Modifier.weight(1f), onSearch = { onSearchUsed(f.query) },
                focusRequester = focus, onFocusChange = { focused = it },
            )
            // The header scrolls with the list on phones: a field scrolled away must not leave the recent list open.
            DisposableEffect(Unit) { onDispose { focused = false } }
        }
        // Only while typing: a field left focused after the keyboard closed must not keep pushing the list down.
        if (pokemonTab && focused && imeOpen && f.query.isEmpty()) {
            RecentSearches(recentSearches.take(4), onQuery, onClearRecentSearches, rowPad.padding(bottom = Spacing.sm), showHint = false)
        }
        SearchFilterChips(filters, { onQuery(removeToken(f.query, it)) }, rowPad.padding(bottom = Spacing.xs))
        emptyStatRange(filters)?.let { stat ->
            Row(rowPad.padding(bottom = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.warn, null)
                Text("No Pokémon fits both ${stat.label} filters. Remove one.", style = MaterialTheme.pokiType.body)
            }
        }
        if (tight && pokemonTab) ButtonPair(rowPad) { m ->
            PixelButton("Sort: ${SORTS.first { it.first == f.sort }.second}", { sheet = FilterKind.SORT }, m, PixelButtonStyle.Secondary, spokenText = "Sort by ${SORT_SPOKEN[SORTS.indexOfFirst { it.first == f.sort }]}. Change")
            val n = dexFilterCount(filters, f)
            PixelButton(if (n == 0) "Filters" else "Filters: $n", { sheet = FilterKind.ALL }, m, if (n == 0) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, icon = PixelIcons.plus, spokenText = if (n == 0) "Add a filter" else "Filters, $n on")
        }
        if (tight && f.tab == DexTab.MOVES) ButtonPair(rowPad) { m ->
            val types = f.moveTypes.size
            PixelButton(if (types == 0) "All types" else "Types: $types", { sheet = FilterKind.TYPE }, m, if (types == 0) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, spokenText = "Filter by type, ${if (types == 0) "all" else "$types on"}")
            val cats = CATEGORIES.filter { it in f.categories }
            PixelButton(categoryLabel(cats), { sheet = FilterKind.CATEGORY }, m, if (cats.isEmpty()) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, spokenText = "Filter by category, ${cats.joinToString().ifEmpty { "all" }}")
        }
        if (!tight && f.tab == DexTab.POKEMON) SegmentedControl(
            SORTS.map { it.second }, SORTS.indexOfFirst { it.first == f.sort }, { onSort(SORTS[it].first) }, rowPad,
            contentDescriptions = SORT_SPOKEN.map { "Sort by $it" },
        )
        // One compact chip bar: each chip opens a small picker; what it adds shows as a removable chip above.
        if (!tight && pokemonTab) LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "type") { TypeFilterButton(f.pokemonTypes.toSet(), { sheet = FilterKind.TYPE }) }
            item(key = "stat") { AddChip(FilterGroup.STAT, filters) { sheet = FilterKind.STAT } }
            item(key = "move") { AddChip(FilterGroup.MOVE, filters) { sheet = FilterKind.MOVE } }
            item(key = "ability") { AddChip(FilterGroup.ABILITY, filters) { sheet = FilterKind.ABILITY } }
            if (COLLECTION_READY) item(key = "owned") { PixelFilterChip("Owned", f.ownedOnly, onOwnedOnly, Modifier.semantics { contentDescription = "Only My Pokémon" }) }
            item(key = "favourites") { PixelFilterChip("Favourites", f.favouritesOnly, onFavouritesOnly, Modifier.semantics { contentDescription = "Only favourites" }) }
            if (WEAKNESS_READY) item(key = "matchup") { PixelFilterChip("By matchup", false, onOpenMatchFinder, Modifier.asButton("Find by matchup") { onOpenMatchFinder() }, leading = { PixelIcon(PixelIcons.shield, null) }) }
        }
        if (!tight && f.tab == DexTab.MOVES) LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item(key = "type") { TypeFilterButton(f.moveTypes, { sheet = FilterKind.TYPE }) }
            items(CATEGORIES, key = { it }) { o -> PixelFilterChip(o, o in f.categories, { onCategory(o) }, Modifier.semantics { contentDescription = "Filter by category $o" }) }
        }
        if (f.tab == DexTab.POKEMON && f.pokemonTypes.size == MAX_POKEMON_TYPES) Row(
            rowPad.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) { PixelIcon(PixelIcons.check, null); Text("Has all selected types", style = MaterialTheme.pokiType.body) }
    }
    val columns = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1

    // Measured outside imePadding so the keyboard never flips the layout (and disposes the search field) mid-typing.
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Short windows (landscape phones): the filters scroll away with the list instead of eating the screen.
        val compact = LocalWidthClass.current == WidthClass.Compact
        val scrollHeader = dexHeaderScrolls(maxHeight.value) || compact
        val tight = dexHeaderIsTight(maxWidth.value, LocalDensity.current.fontScale)
        Column(Modifier.fillMaxSize().imePadding()) {
            // A new tab starts unfocused: a field still focused from the last tab would raise the keyboard by itself.
            PixelTabRow(DexTab.entries.map { it.label }, f.tab.ordinal, { focusManager.clearFocus(); onTab(DexTab.entries[it]) }, scrollable = true)
            if (!scrollHeader) header(tight)

            val empty: @Composable () -> Unit = {
                // Spec 6.3: the Owned filter with nothing marked points at My Pokémon instead of "Nothing found".
                if (pokemonTab && f.ownedOnly && owned.isEmpty()) EmptyState(
                    BittoPose.Searching, "No Pokémon marked", "You haven't marked any Pokémon yet.",
                    action = { PixelButton("My Pokémon", onOpenCollection, icon = appIconVector(IconMeaning.Collection), spokenText = "Open My Pokémon") },
                ) else if (pokemonTab && f.favouritesOnly && favourites.isEmpty()) EmptyState(
                    BittoPose.Searching, "No favourites yet", "Tap the star on a Pokémon's page to keep it here.",
                    action = { PixelButton("Show all", onFavouritesOnly, spokenText = "Show all Pokémon") },
                ) else EmptyState(
                    BittoPose.NoResults, "Nothing found", "Check the spelling or clear filters.",
                    action = if (f.active) ({ PixelButton("Clear filters", { onQuery(""); onClear() }) }) else null,
                )
            }
            if (rows.isEmpty && !scrollHeader) empty() else LazyVerticalGrid(
                GridCells.Fixed(columns), Modifier.fillMaxWidth().weight(1f), state = grid,
                contentPadding = PaddingValues(horizontal = pad, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                if (scrollHeader) item(key = "header", span = { GridItemSpan(maxLineSpan) }) { Column(Modifier.bleed(pad).padding(bottom = Spacing.xs)) { header(tight) } }
                if (rows.isEmpty) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { empty() }
                items(species, key = { it.id }) { s ->
                    Column {
                        PokemonListRow(
                            s.num, displayName(s), s.types, s.spriteId, onClick = { openFromList(s.id) },
                            trailingValue = (if (f.sort == DexSort.SPEED) s.baseStats.spe else s.baseStats.total).toString(),
                            trailingLabel = if (f.sort == DexSort.SPEED) "SPE" else "BST",
                            owned = ownedKey(s) in owned, shiny = s.id in shinySpecies,
                        )
                        PixelDivider()
                    }
                }
                items(moves, key = { it.id }) { m ->
                    Column {
                        MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { moveId = m.id })
                        PixelDivider()
                    }
                }
                items(abilities, key = { it.id }) { a -> TextRow(a.name, shortDesc(a.desc), { onOpenAbility(a.id) }, notInChampions = !a.champions) }
                items(items, key = { it.id }) { i ->
                    TextRow(i.name, shortDesc(i.desc), { onOpenItem(i.id) }, notInChampions = i.id in data.notInChampionsItems) { ItemTile(i.id, megaTypes[i.id]) }
                }
            }
        }
    }

    val onAddFilter: (String) -> Unit = { token -> onQuery(addFilter(f.query, token, data)); sheet = null }
    val onRemoveFilter: (QueryFilter) -> Unit = { onQuery(removeToken(f.query, it)) }
    fun clearGroup(g: FilterGroup): () -> Unit = { onQuery(clearFilterGroup(f.query, g, data)) }
    when (sheet) {
        FilterKind.SORT -> PickSheet("Sort by", SORTS.mapIndexed { i, s -> s.first to SORT_SPOKEN[i] }, { it == f.sort }, { sheet = null }, single = true) { onSort(it); sheet = null }
        FilterKind.CATEGORY -> PickSheet("Move category", CATEGORIES.map { it to it }, { it in f.categories }, { sheet = null }, onPick = onCategory)
        FilterKind.ALL -> ActionSheet("Filter Pokémon", listOfNotNull(
            SheetAction("Type", PixelIcons.plus, f.pokemonTypes.joinToString().ifEmpty { null }) { sheet = FilterKind.TYPE },
            SheetAction("Stat", PixelIcons.plus, "Speed at least 100") { sheet = FilterKind.STAT },
            SheetAction("Move", PixelIcons.plus, "Pokémon that can learn it") { sheet = FilterKind.MOVE },
            SheetAction("Ability", PixelIcons.plus, "Pokémon that can have it") { sheet = FilterKind.ABILITY },
            if (COLLECTION_READY) SheetAction(if (f.ownedOnly) "Show all Pokémon" else "Owned only", if (f.ownedOnly) PixelIcons.cross else PixelIcons.check, "The ones you marked in My Pokémon") { onOwnedOnly() } else null,
            SheetAction(if (f.favouritesOnly) "Show all, not only favourites" else "Favourites only", if (f.favouritesOnly) PixelIcons.cross else PixelIcons.star, "The ones you starred") { onFavouritesOnly() },
            if (WEAKNESS_READY) SheetAction("By matchup", IconMeaning.Matchup, "Pokémon that answer types you pick") { onOpenMatchFinder() } else null,
        )) { if (sheet == FilterKind.ALL) sheet = null }
        FilterKind.TYPE -> TypePickerSheet(if (pokemonTab) f.pokemonTypes.toSet() else f.moveTypes, if (pokemonTab) MAX_POKEMON_TYPES else ALL_TYPES.size) { onTypes(it); sheet = null }
        FilterKind.STAT -> StatFilterSheet(onAddFilter, { sheet = null }, filters.filter(FilterGroup.STAT::has), onRemoveFilter, clearGroup(FilterGroup.STAT))
        FilterKind.MOVE -> NameFilterSheet(
            "Learns a move", "Move name", remember(data) { data.moves.map { it.id to it.name } }, "move", onAddFilter, { sheet = null },
            filters.filter(FilterGroup.MOVE::has), onRemoveFilter, clearGroup(FilterGroup.MOVE), rememberPopularIds(data, abilities = false),
        )
        FilterKind.ABILITY -> NameFilterSheet(
            "Has an ability", "Ability name", remember(data) { data.abilities.map { it.id to it.name } }, "ability", onAddFilter, { sheet = null },
            filters.filter(FilterGroup.ABILITY::has), onRemoveFilter, clearGroup(FilterGroup.ABILITY), rememberPopularIds(data, abilities = true),
        )
        null -> Unit
    }
    data.movesById[moveId]?.let { m ->
        DexSheet(onDismiss = { moveId = null }) { MoveSheet(m, legalLearners(data, m.id), onOpenPokemon, shinySpecies) }
    }
}

/** Cancels the list's own horizontal content padding so a header with its own padding lines up. */
private fun Modifier.bleed(pad: Dp) = layout { m, c ->
    val p = pad.roundToPx()
    val w = c.maxWidth + 2 * p
    val pl = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(c.maxWidth, pl.height) { pl.place(-p, 0) }
}

/** Which chip-bar picker is open. */
private enum class FilterKind { TYPE, STAT, MOVE, ABILITY, SORT, CATEGORY, ALL }

/** Filters on the Pokémon list: the query's, the picked types, Owned and Favourites. */
internal fun dexFilterCount(filters: List<QueryFilter>, f: DexFilters): Int = filters.size + f.pokemonTypes.size + listOf(f.ownedOnly, f.favouritesOnly).count { it }

/** "Category", the one picked, or how many. */
internal fun categoryLabel(picked: List<String>): String = when (picked.size) { 0 -> "Category"; 1 -> picked[0]; else -> "Category: ${picked.size}" }

/** Two equal buttons across the row. */
@Composable
internal fun ButtonPair(modifier: Modifier, buttons: @Composable RowScope.(Modifier) -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) { buttons(Modifier.weight(1f)) }

/** A short list of choices as full-width chips, the chosen ones gold with a check. The caller decides when it closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> PickSheet(title: String, options: List<Pair<T, String>>, on: (T) -> Boolean, onDismiss: () -> Unit, single: Boolean = false, onPick: (T) -> Unit) = PixelBottomSheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        Text(title, Modifier.semantics { heading() }.padding(bottom = Rhythm.header), style = MaterialTheme.pokiType.title)
        options.forEach { (value, label) ->
            PixelFilterChip(label, on(value), { onPick(value) }, Modifier.fillMaxWidth(), role = if (single) Role.RadioButton else Role.Checkbox)
        }
    }
}

/** "+ Stat": opens its picker; highlighted while a filter of that kind is set. Reads as a button. */
@Composable
private fun AddChip(group: FilterGroup, filters: List<QueryFilter>, onClick: () -> Unit) {
    // Set, the chip names what is set and its sheet can remove it; the + only shows while there is nothing to remove.
    val on = filters.any(group::has)
    val text = filterChipLabel(group, filters)
    PixelFilterChip(
        text, on, onClick, Modifier.asButton(if (on) "$text. Change or remove" else "Add a ${group.label.lowercase()} filter", onClick),
        leading = if (on) null else ({ PixelIcon(PixelIcons.plus, null) }),
    )
}

@Composable
private fun TextRow(name: String, desc: String, onClick: (() -> Unit)?, notInChampions: Boolean = false, leading: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.pokiType.cardTitle, color = if (notInChampions) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
            if (notInChampions) NotInChampionsTag()
            Text(desc, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    PixelDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DexSheet(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss, content = content)

/** One scrolling list: header, then the Pokémon, so a long description or a big font never hides the learners. */
@Composable
private fun SheetList(title: String, listTitle: String, list: List<Species>, onOpen: (String) -> Unit, shiny: Set<String>, header: @Composable () -> Unit) =
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
                header()
                Text(listTitle, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
                if (list.isEmpty()) Text("No legal Pokémon.", style = MaterialTheme.pokiType.body)
            }
        }
        items(list, key = { it.id }) { s ->
            PokemonListRow(s.num, displayName(s), s.types, s.spriteId, onClick = { onOpen(s.id) }, shiny = s.id in shiny)
            PixelDivider()
        }
    }

@Composable
internal fun MoveSheet(m: Move, learners: List<Species>, onOpen: (String) -> Unit, shiny: Set<String> = emptySet()) =
    SheetList(m.name, "Learned by ${learners.size}", learners, onOpen, shiny) {
        TypeChipFlow(gap = 8.dp) {
            TypeChip(m.type, size = ChipSize.Full); MoveCategoryTile(m.category)
            Text(
                "Power ${if (m.power > 0) m.power else "—"} · Acc ${m.accuracy ?: "—"} · PP ${m.pp}",
                Modifier.semantics { contentDescription = "Power ${if (m.power > 0) m.power else "none"}, accuracy ${m.accuracy ?: "never misses"}, ${m.pp} PP" },
                style = MaterialTheme.pokiType.numberDense,
            )
        }
        Text(m.desc.ifBlank { "No additional effect." }, style = MaterialTheme.pokiType.body)
    }

/** Route MOVE (global search): the move sheet's content as a page. */
@Composable
fun MovePage(data: GameData, moveId: String, onOpenPokemon: (String) -> Unit) {
    val m = data.movesById[moveId] ?: return EmptyState(BittoPose.NoResults, "Move not found", "It may have left the game data.")
    val shiny by LocalAppContainer.current.preferences.shinySpecies.collectAsStateWithLifecycle(emptySet())
    MoveSheet(m, remember(data, moveId) { legalLearners(data, moveId) }, onOpenPokemon, shiny)
}

/** Cross icon and words: this ability is in Gen 9 but not in Champions yet (the damage calc can still try it). */
@Composable
internal fun NotInChampionsTag() = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(PixelIcons.cross, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Not in Champions yet", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PreviewDex(dark: Boolean, f: DexFilters) = PokiHelpTheme(darkTheme = dark) {
    Surface { DexContent(previewDetailData, f, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun DexNarrowLargeText() = PreviewDex(false, DexFilters())
@Preview(showBackground = true, widthDp = 360) @Composable private fun DexCompact() = PreviewDex(false, DexFilters(ownedOnly = true))
@Preview(showBackground = true, widthDp = 411) @Composable private fun DexPokemonLight() = PreviewDex(false, DexFilters())
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DexMovesDark() = PreviewDex(true, DexFilters(tab = DexTab.MOVES, moveTypes = setOf("Ground")))
@Preview(showBackground = true) @Composable private fun DexAbilitiesLight() = PreviewDex(false, DexFilters(tab = DexTab.ABILITIES))
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DexItemsDark() = PreviewDex(true, DexFilters(tab = DexTab.ITEMS, query = "zzz"))
@Preview(showBackground = true) @Composable private fun MoveSheetLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MoveSheet(previewDetailData.movesById.getValue("earthquake"), legalLearners(previewDetailData, "earthquake"), onOpen = {}) }
}
