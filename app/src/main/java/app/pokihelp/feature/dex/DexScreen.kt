package app.pokihelp.feature.dex

import app.pokihelp.ui.openBesideMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.SmallFilterChip
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import androidx.compose.foundation.layout.RowScope
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning


import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.LocalDenseTokens
import androidx.compose.ui.layout.layout
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.ParsedQuery
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import app.pokihelp.core.data.ownedKey
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.domain.removeToken
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.rememberUpdatedState
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.megaTypesByItem


@Composable
fun DexScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
    searchRequests: Flow<String> = emptyFlow(), focusRequests: Flow<Unit> = emptyFlow(),
    // Team brain hooks for SP1 (spec 6.3): the empty Owned list's "Open My Pokémon" and the "By matchup" chip.
    onOpenCollection: () -> Unit = {}, onOpenMatchFinder: () -> Unit = {},
    onOpenAbility: (String) -> Unit = {}, onOpenItem: (String) -> Unit = {},
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Dex tab tapped again
) {
    // Item 34: the search, filters and tab come back after Android ends the app in the background.
    val vm: DexViewModel = viewModel(factory = viewModelFactory { initializer { DexViewModel(createSavedStateHandle()) } })
    val f by vm.filters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    // Home's "Open in Dex" hands its query over here.
    LaunchedEffect(searchRequests) { searchRequests.collect(vm::openSearch) }
    val recents = rememberRecentSearches()
    val container = LocalAppContainer.current
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val favourites by container.preferences.favoriteSpecies.collectAsStateWithLifecycle(emptySet())
    val shinySpecies by container.preferences.shinySpecies.collectAsStateWithLifecycle(emptySet())
    val doubles by remember(container) { container.preferences.format.map { it == BattleFormat.DOUBLES }.distinctUntilChanged() }.collectAsStateWithLifecycle(true)
    // B6: the usage the app shows for this format (live ranks first, then Smogon), for the Usage order and column.
    val shown by remember(container, doubles) { container.meta.shownUsage(doubles) }.collectAsStateWithLifecycle(null)
    val usageFile by container.meta.usage.collectAsStateWithLifecycle()
    val rankSource = remember(shown, usageFile) { dexRankSource(shown, usageFile) }
    val ranks = rankSource?.ranks.orEmpty()
    LaunchedEffect(vm, data, owned, favourites, ranks) { vm.setSources(data, owned, favourites, ranks) }
    DexContent(
        data, f, vm::onTab, vm::onQuery, vm::onSort, vm::onTypes, vm::onCategory, vm::clearFilters, onOpenPokemon, modifier,
        onKind = vm::onKind, doubles = doubles,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, focusRequests = focusRequests,
        owned = owned, onOwnedOnly = vm::onOwnedOnly, onOpenCollection = onOpenCollection, onOpenMatchFinder = onOpenMatchFinder,
        onOpenAbility = onOpenAbility, onOpenItem = onOpenItem, favourites = favourites, onFavouritesOnly = vm::onFavouritesOnly,
        shinySpecies = shinySpecies, results = results, scrollToTop = scrollToTop,
        onColumn = vm::onColumn, onShowForms = vm::onShowForms, rankSource = rankSource,
    )
}

@Composable
fun DexContent(
    data: GameData,
    f: DexFilters,
    onTab: (DexTab) -> Unit,
    onQuery: (String) -> Unit,
    onSort: (DexOrder) -> Unit,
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
    onKind: (MoveKind) -> Unit = {},
    doubles: Boolean = true, // the Kind sheet lists the spread kinds only in Doubles
    results: DexResults? = null, // DexViewModel's list, worked out off the main thread; null (previews, the first frame) works it out here
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: back to the top, or into the search box when already there
    onColumn: (DexColumn) -> Unit = {}, // B6: what the right column shows
    onShowForms: () -> Unit = {}, // B5: the "Show forms" chip
    rankSource: DexRankSource? = null, // B6: usage ranks and where they come from
) {
    var moveId by rememberSaveable { mutableStateOf<String?>(null) }
    val pokemonTab = f.tab == DexTab.POKEMON
    if (pokemonTab) HelpInTopBar(DEX_HELP)
    // Parsed once per keystroke; only the Pokémon tab understands filters. Item 9: DexViewModel does it off the main thread, after
    // a short pause while typing; until its first answer (or without one) it is worked out here. A list for another tab is not
    // shown: for the frame or two until the new tab's list lands, the list is blank rather than the old tab's rows.
    val ranks = rankSource?.ranks.orEmpty()
    val local = if (results == null) remember(data, f, owned, favourites, ranks) { dexResults(data, f, owned, favourites, ranks) } else null
    val shown = results ?: local!!
    val pending = shown.filters.tab != f.tab
    val parsed = if (pending) ParsedQuery(f.query, emptyList()) else shown.parsed
    val rows = if (pending) DexRows() else shown.rows
    val filters = parsed.filters
    var focused by remember { mutableStateOf(false) }
    // Item 28: each tab keeps its own place. For the frame or two a new tab's list is pending, a spare state shows the blank
    // list, so the tab's saved place isn't clamped to the empty grid and lost.
    val grids = DexTab.entries.map { rememberLazyGridState() }
    val spare = remember { LazyGridState() }
    val grid = if (pending) spare else grids[f.tab.ordinal]
    val shownGrid by rememberUpdatedState(grid)
    // Derived, so a scroll recomposes only when the heads flip, not on every pixel.
    val headsPinned by remember(grid) { derivedStateOf { dexHeadsPinned(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, headsIndex = 1) } }
    // The Search app shortcut focuses the box and raises the keyboard. The box may sit in the list's lazy header, which is
    // composed a frame or more later (or scrolled away on a warm start), so go to the top and retry until it takes focus.
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    suspend fun focusSearch() {
        val g = shownGrid
        // Only a laid-out grid: scrolling one that isn't shown (empty state on tablets) would wait, then grab focus much later.
        if (g.layoutInfo.totalItemsCount > 0) runCatching { g.scrollToItem(0) }
        for (frame in 0 until 10) {
            if (focused) break
            runCatching { focus.requestFocus() }
            withFrameNanos {}
        }
        if (focused) keyboard?.show()
    }
    LaunchedEffect(focusRequests) { focusRequests.collect { focusSearch() } }
    // Item 24: the Dex tab tapped again goes back to the top; tapped at the top, it opens the search box.
    ScrollToTopOn(scrollToTop, grid, onAtTop = { focusSearch() })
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

    val columns = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    val showHeads = !rows.isEmpty && (pokemonTab || f.tab == DexTab.MOVES)
    val headsKind = if (pokemonTab) DexHead.POKEMON else DexHead.MOVES
    val valueHead = dexValueHead(f.column)
    val showsRanks = pokemonTab && (f.column == DexColumn.RANK || f.sort == DexOrder.RANK)
    val filterCount = if (pokemonTab) dexFilterCount(filters, f) else f.moveTypes.size + f.categories.size + f.kinds.size
    // One head per grid column, each over its own column (the grid's gap is 16 dp).
    val heads: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            repeat(columns) { DexColumnHeads(headsKind, valueHead, Modifier.weight(1f)) }
        }
    }

    Column(modifier.fillMaxSize().imePadding()) {
        // A new tab starts unfocused: a field still focused from the last tab would raise the keyboard by itself.
        PixelTabRow(DexTab.entries.map { it.label }, f.tab.ordinal, { focusManager.clearFocus(); onTab(DexTab.entries[it]) }, scrollable = false)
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
        val tabMotion = rememberTabMotion(f.tab.ordinal)
        Box(Modifier.fillMaxWidth().weight(1f).swipeTabs(DexTab.entries.size, f.tab.ordinal, { focusManager.clearFocus(); onTab(DexTab.entries[it]) }, motion = tabMotion).tabContent(tabMotion)) {
            LazyVerticalGrid(
                GridCells.Fixed(columns), Modifier.fillMaxSize().hideKeyboardOnDrag(), state = grid,
                contentPadding = PaddingValues(horizontal = pad, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                // The controls scroll away with the list on every window size.
                item(key = "controls", span = { GridItemSpan(maxLineSpan) }, contentType = "controls") {
                    Column {
                        DexControlRow(
                            f, filterCount, onQuery, onSearchUsed, focus, { focused = it },
                            onSort = { sheet = FilterKind.SORT }, onFilters = { sheet = if (pokemonTab) FilterKind.ALL else FilterKind.MOVE_FILTERS },
                            onShowForms = onShowForms, // B5 joins the one control row (wave 3 item 13); B6's column is in the Sort sheet
                        )
                        // Only while typing: a field left focused after the keyboard closed must not keep pushing the list down.
                        if (pokemonTab && focused && imeOpen && f.query.isEmpty()) {
                            RecentSearches(recentSearches.take(4), onQuery, onClearRecentSearches, Modifier.padding(bottom = Spacing.sm), showHint = false)
                        }
                        DexActiveChips(
                            filters, { onQuery(removeToken(f.query, it)) },
                            activeChips(f, filters, onTypes, onOwnedOnly, onFavouritesOnly, onCategory, onKind),
                        )
                        emptyStatRange(filters)?.let { stat ->
                            Row(Modifier.padding(bottom = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                StatusMark(StatusTone.WARN) // wave 3 item 7
                                Text("No Pokémon fits both ${stat.label} filters. Remove one.", style = MaterialTheme.pokiType.body)
                            }
                        }
                        if (f.tab == DexTab.POKEMON && f.pokemonTypes.size == MAX_POKEMON_TYPES) Row(
                            Modifier.padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                        ) { StatusMark(StatusTone.GOOD); Text("Has all selected types", style = MaterialTheme.pokiType.body) }
                    }
                }
                if (showHeads) item(key = "heads", span = { GridItemSpan(maxLineSpan) }, contentType = "heads") { heads() }
                if (rows.isEmpty && !pending) item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") { empty() }
                items(species, key = { it.id }, contentType = { "pokemon" }) { s ->
                    val value = dexColumnValue(s, f.column, ranks)
                    DexPokemonRow(
                        s, value, dexColumnSpoken(f.column, value),
                        owned = ownedKey(s) in owned, onClick = { openFromList(s.id) }, shiny = s.id in shinySpecies,
                        forms = rows.hiddenForms[s.id]?.let(::formsTag), modifier = Modifier.openBesideMark(s.id), // wave 3 item 3
                    )
                }
                // A4/B6: where the ranks come from, once, as a quiet footer under the list.
                if (showsRanks && species.isNotEmpty()) item(key = "rankSource", span = { GridItemSpan(maxLineSpan) }, contentType = "source") {
                    RankFooter(rankSource)
                }
                items(moves, key = { it.id }, contentType = { "move" }) { m ->
                    Column {
                        MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { moveId = m.id })
                        PixelDivider()
                    }
                }
                items(abilities, key = { it.id }, contentType = { "ability" }) { a -> TextRow(a.name, shortDesc(a.desc), { onOpenAbility(a.id) }, minHeight = 48.dp, notInChampions = !a.champions) }
                items(items, key = { it.id }, contentType = { "item" }) { i ->
                    TextRow(i.name, shortDesc(i.desc), { onOpenItem(i.id) }, minHeight = 72.dp, notInChampions = i.id in data.notInChampionsItems) {
                        ItemTile(i.id, megaTypes[i.id], size = LocalDenseTokens.current.chipTile)
                    }
                }
            }
            // The heads pin once their own row has left the top.
            if (showHeads && headsPinned) {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = pad)) { heads() }
            }
        }
    }

    val onAddFilter: (String) -> Unit = { token -> onQuery(addFilter(f.query, token, data)); sheet = null }
    val onRemoveFilter: (QueryFilter) -> Unit = { onQuery(removeToken(f.query, it)) }
    fun clearGroup(g: FilterGroup): () -> Unit = { onQuery(clearFilterGroup(f.query, g, data)) }
    when (sheet) {
        FilterKind.SORT -> if (pokemonTab) PickSheet(
            listOf(
                PickGroup(SORT_ORDER_LABEL, DexOrder.entries.map { it to it.spoken }, { it == f.sort }) { onSort(it); sheet = null },
                PickGroup(COLUMN_SHEET_TITLE, DexColumn.entries.map { it to it.spoken }, { it == f.column }) { onColumn(it); sheet = null },
            ),
            { sheet = null }, title = "Sort",
        ) else PickSheet("Sort by", DexOrder.entries.map { it to it.spoken }, { it == f.sort }, { sheet = null }, single = true) { onSort(it); sheet = null }
        FilterKind.CATEGORY -> PickSheet("Move category", CATEGORIES.map { it to it }, { it in f.categories }, { sheet = null }, onPick = onCategory)
        FilterKind.KIND -> {
            val chips = remember(data, f.moveTypes, f.categories, f.kinds, doubles) { kindChips(filterMoves(data.moves, DexFilters(moveTypes = f.moveTypes, categories = f.categories)), f.kinds, doubles) }
            PickSheet("Move kind", chips.map { (k, n) -> k to "${k.label} $n" }, { it in f.kinds }, { sheet = null }, onPick = onKind)
        }
        FilterKind.ALL -> ActionSheet("Filter Pokémon", listOfNotNull(
            SheetAction("Type", PixelIcons.plus, f.pokemonTypes.joinToString().ifEmpty { null }) { sheet = FilterKind.TYPE },
            SheetAction("Stat", PixelIcons.plus, "Speed at least 100") { sheet = FilterKind.STAT },
            SheetAction("Move", PixelIcons.plus, "Pokémon that can learn it") { sheet = FilterKind.MOVE },
            SheetAction("Ability", PixelIcons.plus, "Pokémon that can have it") { sheet = FilterKind.ABILITY },
            if (COLLECTION_READY) SheetAction(if (f.ownedOnly) "Show all Pokémon" else "Owned only", if (f.ownedOnly) PixelIcons.close else PixelIcons.check, "The ones you marked in My Pokémon") { onOwnedOnly() } else null,
            SheetAction(if (f.favouritesOnly) "Show all, not only favourites" else "Favourites only", if (f.favouritesOnly) PixelIcons.close else PixelIcons.star, "The ones you starred") { onFavouritesOnly() },
            if (WEAKNESS_READY) SheetAction("By matchup", IconMeaning.Matchup, "Pokémon that answer types you pick") { onOpenMatchFinder() } else null,
        )) { if (sheet == FilterKind.ALL) sheet = null }
        FilterKind.MOVE_FILTERS -> {
            val cats = CATEGORIES.filter { it in f.categories }
            ActionSheet("Filter moves", listOf(
                SheetAction("Type", PixelIcons.plus, f.moveTypes.joinToString().ifEmpty { null }) { sheet = FilterKind.TYPE },
                SheetAction("Category", PixelIcons.plus, categoryLabel(cats).takeIf { cats.isNotEmpty() }) { sheet = FilterKind.CATEGORY },
                SheetAction("Kind", PixelIcons.plus, kindLabel(f.kinds)) { sheet = FilterKind.KIND },
            )) { if (sheet == FilterKind.MOVE_FILTERS) sheet = null }
        }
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

/** Which chip-bar picker is open. */
private enum class FilterKind { TYPE, STAT, MOVE, ABILITY, SORT, CATEGORY, KIND, ALL, MOVE_FILTERS }

/** Wave 3 follow-up: the Pokémon list's Sort sheet also picks what the right column shows (it was its own button): its row's label. */
internal const val COLUMN_SHEET_TITLE = "Column"

/** The Sort sheet's order row's label. */
internal const val SORT_ORDER_LABEL = "Order"


/** The usage ranks' source under the list, or a plain note when the format has no usage list yet. */
@Composable
private fun RankFooter(source: DexRankSource?) = Column(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.sm)) {
    if (source == null) Text("No usage ranks for this format yet.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else app.pokihelp.feature.pro.SourceLine(source.label, source.source, source.url)
}

/** Filters on the Pokémon list: the query's, the picked types, Owned and Favourites. */
internal fun dexFilterCount(filters: List<QueryFilter>, f: DexFilters): Int = filters.size + f.pokemonTypes.size + listOf(f.ownedOnly, f.favouritesOnly).count { it }

/** "Category", the one picked, or how many. */
internal fun categoryLabel(picked: List<String>): String = when (picked.size) { 0 -> "Category"; 1 -> picked[0]; else -> "Category: ${picked.size}" }

/** Two equal buttons across the row. */
@Composable
internal fun ButtonPair(modifier: Modifier, buttons: @Composable RowScope.(Modifier) -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) { buttons(Modifier.weight(1f)) }

/**
 * A short list of choices as one line of small chips under the sheet's title (owner rule, no wasted space: it was a full-width chip
 * per choice), the chosen ones in the selection ink. The caller decides when it closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> PickSheet(title: String, options: List<Pair<T, String>>, on: (T) -> Boolean, onDismiss: () -> Unit, single: Boolean = false, onPick: (T) -> Unit) =
    PickSheet(listOf(PickGroup(title, options, on, single, onPick)), onDismiss)

/** One titled set of choices in a [PickSheet]: [single] ones are radio buttons, else checkboxes. */
internal class PickGroup<T>(val title: String, val options: List<Pair<T, String>>, val on: (T) -> Boolean, val single: Boolean = true, val onPick: (T) -> Unit)

/**
 * A sheet of one or more [PickGroup]s. One group: its title is the sheet's and its chips one line. Several (the Pokémon list's Sort
 * sheet: the order and the column) under [title]: one labelled line each, the group's title the label.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickSheet(groups: List<PickGroup<*>>, onDismiss: () -> Unit, title: String? = null) =
    PixelBottomSheet(onDismiss, title = title ?: groups.singleOrNull()?.title) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            val labelled = groups.size > 1
            val w = if (labelled) filterLabelWidth(groups.map { it.title }) else null
            groups.forEach { g -> PickGroupRow(g, if (labelled) g.title else null, w) }
        }
    }

@Composable
private fun <T> PickGroupRow(g: PickGroup<T>, label: String?, labelWidth: Dp?) = LabelGroup(g.options.map { it.second }) {
    CompactFilterRow(label, labelWidth = labelWidth, single = g.single) {
        g.options.forEach { (value, text) ->
            SmallFilterChip(text, g.on(value), { g.onPick(value) }, role = if (g.single) Role.RadioButton else Role.Checkbox)
        }
    }
}

/** An Abilities or Items row: the name, the description in full, and for items the 40 dp tile. [minHeight] is a minimum, never fixed. */
@Composable
private fun TextRow(
    name: String, desc: String, onClick: (() -> Unit)?, minHeight: Dp, notInChampions: Boolean = false, leading: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = minHeight)
            .then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold), color = if (notInChampions) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
            if (notInChampions) NotInChampionsTag()
            Text(desc, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    PixelDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DexSheet(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    PixelBottomSheet(onDismiss, content = content)

@Composable
internal fun MoveSheet(m: Move, learners: List<Species>, onOpen: (String) -> Unit, shiny: Set<String> = emptySet()) =
    MoveSheetContent(m, learners, onOpen, notes = listOfNotNull(spreadNote(m.target)), shinyIds = shiny)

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
@Preview(showBackground = true, widthDp = 411) @Composable private fun DexTwoFilters() = PreviewDex(false, DexFilters(pokemonTypes = listOf("Fire", "Water"), ownedOnly = true, query = "spe>100"))
@Preview(showBackground = true) @Composable private fun DexAbilitiesLight() = PreviewDex(false, DexFilters(tab = DexTab.ABILITIES))
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DexItemsDark() = PreviewDex(true, DexFilters(tab = DexTab.ITEMS, query = "zzz"))
@Preview(showBackground = true) @Composable private fun MoveSheetLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MoveSheet(previewDetailData.movesById.getValue("earthquake"), legalLearners(previewDetailData, "earthquake"), onOpen = {}) }
}
