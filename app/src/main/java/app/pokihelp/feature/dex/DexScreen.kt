package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.components.PixelIconButton
import androidx.compose.foundation.layout.heightIn
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PageTabs
import app.pokihelp.core.designsystem.components.SavedDataLine
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.feature.teams.page.itemFilterChips
import app.pokihelp.feature.teams.page.ItemCategory
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.core.domain.inDex
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.Rules
import android.os.Build
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.ranked.rememberToday
import app.pokihelp.feature.teams.copyText
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch


@Composable
fun DexScreen(
    data: GameData?, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
    searchRequests: Flow<String> = emptyFlow(), focusRequests: Flow<Unit> = emptyFlow(),
    // Team brain hooks for SP1 (spec 6.3): the empty Owned list's "Open My Pokémon" and the "By matchup" chip.
    onOpenCollection: () -> Unit = {}, onOpenMatchFinder: () -> Unit = {},
    onOpenAbility: (String) -> Unit = {}, onOpenItem: (String) -> Unit = {}, onOpenMove: (String) -> Unit = {},
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Dex tab tapped again
    codesRequests: Flow<Unit> = emptyFlow(), // the new-code alert opens the Codes tab
    onMessage: (String) -> Unit = {},
) {
    // Item 34: the search, filters and tab come back after Android ends the app in the background.
    val vm: DexViewModel = viewModel(factory = viewModelFactory { initializer { DexViewModel(createSavedStateHandle()) } })
    val f by vm.filters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    // Home's "Open in Dex" hands its query over here.
    LaunchedEffect(searchRequests) { searchRequests.collect(vm::openSearch) }
    LaunchedEffect(codesRequests) { codesRequests.collect { vm.onTab(DexTab.CODES) } }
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
    val shownData = data ?: NO_DATA // while the game data loads, the tabs, the search and the controls work already
    val best = rememberBestUsage(shownData, doubles, fetch = false)
    val hinted by container.preferences.holdHintDone.collectAsStateWithLifecycle(true)
    val hintScope = rememberCoroutineScope()
    LaunchedEffect(vm, data, owned, favourites, ranks, best) { if (data != null) vm.setSources(data, owned, favourites, ranks, realUsage(best)) }
    DexContent(
        shownData, f, vm::onTab, vm::onQuery, vm::onSort, vm::onTypes, vm::onCategory, vm::clearFilters, onOpenPokemon, modifier,
        onKind = vm::onKind, doubles = doubles,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, focusRequests = focusRequests,
        owned = owned, onOwnedOnly = vm::onOwnedOnly, onOpenCollection = onOpenCollection, onOpenMatchFinder = onOpenMatchFinder,
        onOpenAbility = onOpenAbility, onOpenItem = onOpenItem, favourites = favourites, onFavouritesOnly = vm::onFavouritesOnly,
        shinySpecies = shinySpecies, results = results, scrollToTop = scrollToTop,
        onCloseHoldHint = if (hinted || TourSpots.showing) null else ({ hintScope.launch { container.preferences.setHoldHintDone() } }),
        onHighFirst = vm::onHighFirst, onShowForms = vm::onShowForms, rankSource = rankSource,
        onOpenMove = onOpenMove, onItemCategory = vm::onItemCategory, best = best, loading = data == null, onPicked = vm::onPicked, onColumn = vm::onColumn,
        codes = { pad, columns, grid ->
            val file by container.meta.codes.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val clipboard = LocalClipboard.current
            LifecycleResumeEffect(container) { val asked = scope.launch { container.meta.refreshCodes() }; onPauseOrDispose { asked.cancel() } }
            CodesTab(file, rememberToday(), { c ->
                scope.launch {
                    val copied = runCatching { copyText(clipboard, "Gift code", c.code) }.isSuccess
                    // Android 13 and newer shows what was copied itself, over the place of our message.
                    if (!copied) onMessage("Couldn't copy the code") else if (Build.VERSION.SDK_INT < 33) onMessage("${c.code} copied")
                }
            }, pad, columns, grid)
        },
    )
}

/** The empty game data the Dex draws its controls over until the real one is read. */
internal val NO_DATA = GameData(0, 0, "", "", "", Rules(50, 32, 66), emptyList(), emptyList(), emptyList(), emptyList(), emptyMap())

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
    onHighFirst: (Boolean) -> Unit = {}, // the Sort pop-up's "Low to high" and "High to low"
    onShowForms: () -> Unit = {}, // B5: the "Show forms" chip
    rankSource: DexRankSource? = null, // B6: usage ranks and where they come from
    onOpenMove: (String) -> Unit = {},
    onItemCategory: (ItemCategory?) -> Unit = {},
    best: BestUsage? = null, // the shown usage: how much each item, move and ability is used
    onPicked: (String) -> Unit = {}, // the filters set in the pop-ups ([DexFilters.picked])
    onColumn: (DexColumn) -> Unit = {}, // the Sort pop-up's "Shown value"
    loading: Boolean = false, // no game data yet: the controls work, skeleton rows stand in for the list
    onCloseHoldHint: (() -> Unit)? = null, // set while the hint that a Pokémon can be held is still to be shown
    codes: @Composable (pad: Dp, columns: Int, grid: LazyGridState) -> Unit = { _, _, _ -> }, // the Codes tab's page
) {
    val pokemonTab = f.tab == DexTab.POKEMON
    HelpInTopBar(dexHelp(f.tab))
    // Parsed once per keystroke; only the Pokémon tab understands filters. Item 9: DexViewModel does it off the main thread, after
    // a short pause while typing; until its first answer (or without one) it is worked out here. A list for another tab is not
    // shown: for the frame or two until the new tab's list lands, the list is blank rather than the old tab's rows.
    val ranks = rankSource?.ranks.orEmpty()
    val usage = remember(best) { realUsage(best) }
    val local = if (results == null || loading) {
        val counted = remember(usage, loading) { if (loading) DexUsage() else dexUsageOf(usage) }
        remember(data, f, owned, favourites, ranks, counted) { dexResults(data, f, owned, favourites, ranks, counted) }
    } else null
    val shown = local ?: results!!
    val itemUsage = shown.usage.items
    val pending = shown.filters.tab != f.tab
    // The one place that writes a changed set of typed and picked filters back.
    val change: (DexFilters) -> Unit = { if (it.query != f.query) onQuery(it.query); if (it.picked != f.picked) onPicked(it.picked) }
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
    var movePart by rememberSaveable { mutableStateOf<MovePart?>(null) } // which part of the move filter sheet opens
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
    val listed = remember(data) { data.species.count { it.inDex } }
    val itemNow = itemCategoryNow(f, itemUsage)
    val itemOptions = remember(data, itemUsage) { dexItemChips(itemFilterChips(data.items, megaTypes.keys, itemUsage.order.take(POPULAR_ITEMS).toHashSet())) }
        
        // A typed name looks through every item, so "Popular" is off then.
        .map { FilterOption(it.label, it == itemNow, { onItemCategory(it) }, enabled = it != ItemCategory.POPULAR || f.query.isBlank()) }
    // The filters typed in the search go too; a name typed there stays.
    val clearAll = { if (pokemonTab) change(f.withoutFilters(data)); onClear() }
    val pro = LocalProMode.current
    val column = dexShownColumn(f.column, pro)
    val codesTab = f.tab == DexTab.CODES
    val showHeads = !codesTab && (!rows.isEmpty || loading)
    val headsKind = when (f.tab) { DexTab.POKEMON -> DexHead.POKEMON; DexTab.MOVES -> DexHead.MOVES; DexTab.ABILITIES -> DexHead.ABILITIES; DexTab.ITEMS, DexTab.CODES -> DexHead.ITEMS }
    val valueHead = if (f.tab == DexTab.ITEMS) (if (itemUsage.order.isEmpty()) "" else if (itemUsage.share.isEmpty()) "Rank" else "Usage") else dexValueHead(column)
    val showsRanks = pokemonTab && (f.column == DexColumn.RANK || f.sort == DexOrder.RANK)
    val filterCount = tabFilterCount(filters, f)
    // One head per grid column, each over its own column (the grid's gap is 16 dp).
    val heads: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            repeat(columns) { DexColumnHeads(headsKind, valueHead, Modifier.weight(1f), stats = pro) }
        }
    }

    Column(modifier.fillMaxSize().imePadding()) {
        // A new tab starts unfocused: a field still focused from the last tab would raise the keyboard by itself.
        Box(Modifier.tourSpot(TourSpot.DexTabs)) { PageTabs(remember { DexTab.entries.map { it.label } }, f.tab.ordinal, { focusManager.clearFocus(); onTab(DexTab.entries[it]) }) }
        SavedDataLine(rowPad)
        val empty: @Composable () -> Unit = { Box(Modifier.padding(vertical = Spacing.sm)) {
            // Spec 6.3: the Owned filter with nothing marked points at My Pokémon instead of "Nothing found".
            if (pokemonTab && f.ownedOnly && owned.isEmpty()) EmptyState(
                BittoPose.Searching, "No Pokémon marked", "You haven't marked any Pokémon yet.",
                action = { PixelButton("My Pokémon", onOpenCollection, icon = appIconVector(IconMeaning.Collection), spokenText = "Open My Pokémon") },
            ) else if (pokemonTab && f.favouritesOnly && favourites.isEmpty()) EmptyState(
                BittoPose.Idle, null, "Tap the star on a Pokémon’s page to keep it here.",
                action = { PixelButton("Show all", onFavouritesOnly, style = PixelButtonStyle.Secondary, spokenText = "Show all Pokémon") },
            ) else if (f.tab == DexTab.ITEMS && itemNow != null) EmptyState(
                BittoPose.NoResults, "No items found", itemCategoryOnText(itemNow),
                action = { PixelButton("Clear filter", { onItemCategory(null) }, style = PixelButtonStyle.Secondary) },
            ) else EmptyState(
                BittoPose.NoResults, "No ${if (pokemonTab) f.tab.label else f.tab.label.lowercase()} found", filtersOnText(filterCount) ?: "Check the spelling or try a shorter name.",
                action = if (filterCount > 0) ({ PixelButton("Clear filters", clearAll, style = PixelButtonStyle.Secondary) }) else null,
            )
        } }
        val tabMotion = rememberTabMotion(f.tab.ordinal)
        Box(Modifier.fillMaxWidth().weight(1f).swipeTabs(DexTab.entries.size, f.tab.ordinal, { focusManager.clearFocus(); onTab(DexTab.entries[it]) }, motion = tabMotion).tabContent(tabMotion)) {
            if (codesTab) codes(pad, columns, grids[f.tab.ordinal])
            else LazyVerticalGrid(
                GridCells.Fixed(columns), Modifier.fillMaxSize().hideKeyboardOnDrag(), state = grid,
                contentPadding = PaddingValues(horizontal = pad, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                // The controls scroll away with the list on every window size.
                item(key = "controls", span = { GridItemSpan(maxLineSpan) }, contentType = "controls") {
                    Column {
                        DexControlRow(
                            f, filterCount, onQuery, onSearchUsed, focus, { focused = it },
                            onSort = { sheet = FilterKind.SORT }, onFilters = { sheet = FilterKind.ALL }, onShowForms = onShowForms,
                            onMovePart = { movePart = it; sheet = FilterKind.MOVE_FILTERS }, itemChips = itemOptions, onItemChips = { sheet = FilterKind.ITEMS }, count = listed,
                        )
                        // Only while typing: a field left focused after the keyboard closed must not keep pushing the list down.
                        if (pokemonTab && focused && imeOpen && f.query.isEmpty()) {
                            RecentSearches(recentSearches.take(4), onQuery, onClearRecentSearches, Modifier.padding(bottom = Spacing.sm), showHint = false)
                        }
                        DexActiveChips(activeChips(f, if (loading) filters.filter { it !is QueryFilter.Unknown } else filters, onTypes, onOwnedOnly, onFavouritesOnly, { change(f.removeFilter(it, data)) }), { sheet = FilterKind.ALL })
                        if (onCloseHoldHint != null && pokemonTab && !loading && species.isNotEmpty()) HoldHint(onCloseHoldHint)
                        if (f.tab == DexTab.ABILITIES) Spacer(Modifier.height(Spacing.sm)) // no control row between the search and the heads
                        emptyStatRange(filters)?.let { stat ->
                            Row(Modifier.padding(bottom = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                StatusMark(StatusTone.WARN) // wave 3 item 7
                                Text("No Pokémon fits both ${stat.label} filters. Remove one.", style = MaterialTheme.pokiType.body)
                            }
                        }
                    }
                }
                if (showHeads) item(key = "heads", span = { GridItemSpan(maxLineSpan) }, contentType = "heads") { heads() }
                if (loading) item(key = "loading", span = { GridItemSpan(maxLineSpan) }, contentType = "loading") { SkeletonRows(count = 9, sprite = f.tab != DexTab.ABILITIES) }
                else if (rows.isEmpty && !pending) item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") { empty() }
                items(species, key = { it.id }, contentType = { "pokemon" }) { s ->
                    Box(if (s === species.first()) Modifier.tourSpot(TourSpot.DexRow) else Modifier) {
                        DexPokemonRow(s, column, ranks, ownedKey(s) in owned, { openFromList(s.id) }, shiny = s.id in shinySpecies, hidden = rows.hiddenForms[s.id] ?: 0, pro = pro, last = s === species.last())
                    }
                }
                // A4/B6: where the ranks come from, once, as a quiet footer under the list.
                if (showsRanks && species.isNotEmpty()) item(key = "rankSource", span = { GridItemSpan(maxLineSpan) }, contentType = "source") {
                    RankFooter(rankSource)
                }
                items(moves, key = { it.id }, contentType = { "move" }) { m ->
                    Column {
                        MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onOpenMove(m.id) }, typeSize = DEX_TYPE_ICON)
                        if (m !== moves.last()) PixelDivider()
                    }
                }
                items(abilities, key = { it.id }, contentType = { "ability" }) { a ->
                    NameCaptionRow(a.name, championsCaption(shortDesc(a.desc), a.champions), { onOpenAbility(a.id) }, quiet = !a.champions, arrow = true, divider = a !== abilities.last()) {
                        val n = rows.holders[a.id] ?: 0
                        Text("$n", Modifier.semantics { contentDescription = "$n holders" }, style = MaterialTheme.pokiType.numberDense)
                    }
                }
                items(items, key = { it.id }, contentType = { "item" }) { i ->
                    val legal = i.id !in data.notInChampionsItems
                    NameCaptionRow(
                        i.name, championsCaption(shortDesc(i.desc), legal), { onOpenItem(i.id) }, quiet = !legal, divider = i !== items.last(), leading = { ItemTile(i.id, megaTypes[i.id]) },
                        trailing = if (itemUsage.order.isEmpty()) null else ({ ShareText(itemUsageText(i.id, itemUsage)) }),
                    )
                }
                if (f.tab == DexTab.ITEMS && items.isNotEmpty() && best != null && usage != null) item(key = "itemSource", span = { GridItemSpan(maxLineSpan) }, contentType = "source") {
                    BestSourceLine(best, Modifier.padding(top = Spacing.md), selectedRegulation = data.regulation)
                }
            }
            // The heads pin once their own row has left the top.
            if (showHeads && headsPinned) {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = pad)) { heads() }
            }
        }
    }

    // A picker opened from the filter sheet goes back to it.
    val back = { sheet = FilterKind.ALL }
    val onAddFilter: (String) -> Unit = { token -> change(f.addFilter(token, data)); back() }
    val onRemoveFilter: (QueryFilter) -> Unit = { change(f.removeFilter(it, data)) }
    when (sheet) {
        FilterKind.SORT -> DexSortDialog(f, onSort, onHighFirst, { sheet = null }, onColumn)
        FilterKind.ALL -> DexFilterSheet(
            f, filters, species.size.takeUnless { loading }, { sheet = FilterKind.TYPE }, { sheet = when (it) { FilterGroup.STAT -> FilterKind.STAT; FilterGroup.MOVE -> FilterKind.MOVE; FilterGroup.ABILITY -> FilterKind.ABILITY } },
            { sheet = null; onOpenMatchFinder() }, onOwnedOnly, onFavouritesOnly, clearAll,
        ) { if (sheet == FilterKind.ALL) sheet = null }
        FilterKind.MOVE_FILTERS -> MoveFilterSheet(
            f, movePart, remember(data, f.moveTypes, f.categories, f.kinds, doubles) {
                kindOptions(filterMoves(data.moves, DexFilters(moveTypes = f.moveTypes, categories = f.categories)), f.kinds, doubles)
            }, moves.size.takeUnless { loading }, onTypes, onCategory, onKind, clearAll,
        ) { sheet = null }
        FilterKind.TYPE -> TypePickerSheet(f.pokemonTypes.toSet(), MAX_POKEMON_TYPES) { onTypes(it); back() }
        FilterKind.STAT -> StatFilterSheet(onAddFilter, back, filters.filter(FilterGroup.STAT::has), onRemoveFilter)
        FilterKind.MOVE -> NameFilterSheet(FilterGroup.MOVE, data, usage, onAddFilter, back, filters.filter(FilterGroup.MOVE::has), onRemoveFilter, shown.usage.moves)
        FilterKind.ABILITY -> NameFilterSheet(FilterGroup.ABILITY, data, usage, onAddFilter, back, filters.filter(FilterGroup.ABILITY::has), onRemoveFilter, shown.usage.abilities)
        FilterKind.ITEMS -> OptionsDialog("Items", itemOptions, single = true, onDismiss = { sheet = null }, onClear = { onItemCategory(null) })
        null -> Unit
    }
}

/** Shown once over the list: what holding a Pokémon does. It goes for good once closed, or once one was held. */
@Composable
internal fun HoldHint(onClose: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(HOLD_HINT, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    PixelIconButton(Glyphs.clear.icon, "Close the hint", onClose, boxed = false)
}

internal const val HOLD_HINT = "Hold any Pokémon for a quick look"

/** Which pop-up is open. */
private enum class FilterKind { TYPE, STAT, MOVE, ABILITY, SORT, ALL, MOVE_FILTERS, ITEMS }

/** An ability's or item's caption; one that Champions does not have yet says so first. */
internal fun championsCaption(desc: String, champions: Boolean): String = if (champions) desc else "Not in Champions yet. $desc".trim()

/** The usage ranks' source under the list, or a plain note when the format has no usage list yet. */
@Composable
private fun RankFooter(source: DexRankSource?) = Column(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.sm)) {
    if (source == null) Text("No usage ranks for this format yet.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else app.pokihelp.feature.pro.SourceLine(source.label, source.source, source.url)
}

/** Filters on the Pokémon list: the query's, the picked types, Owned and Favourites. */
internal fun dexFilterCount(filters: List<QueryFilter>, f: DexFilters): Int = filters.size + f.pokemonTypes.size + listOf(f.ownedOnly, f.favouritesOnly).count { it }

/** The filters the [f]'s tab counts and "Clear filters" takes off; Abilities and Items have none. */
internal fun tabFilterCount(filters: List<QueryFilter>, f: DexFilters): Int = when (f.tab) {
    DexTab.POKEMON -> dexFilterCount(filters, f)
    DexTab.MOVES -> f.moveTypes.size + f.categories.size + f.kinds.size
    DexTab.ABILITIES, DexTab.ITEMS, DexTab.CODES -> 0
}

/** Two equal buttons across the row. */
@Composable
internal fun ButtonPair(modifier: Modifier, buttons: @Composable RowScope.(Modifier) -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) { buttons(Modifier.weight(1f)) }

/** Route MOVE: what a move does and who learns it. A learner opens on its Moves tab. */
@Composable
fun MovePage(data: GameData, moveId: String, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val shiny by container.preferences.shinySpecies.collectAsStateWithLifecycle(emptySet())
    MoveContent(data, moveId, rememberPageUsage(data), { DetailTabRequest.request(it, DetailTab.MOVES); onOpenPokemon(it) }, shiny)
}

@Composable
fun MoveContent(data: GameData, moveId: String, best: BestUsage?, onOpenPokemon: (String) -> Unit, shiny: Set<String> = emptySet()) {
    val m = data.movesById[moveId] ?: return NotFoundPage()
    TitleInTopBar(m.name)
    val learners = remember(data, moveId, best) { byShare(legalLearners(data, moveId), moveId, realUsage(best)) { it.moves } }
    MoveSheetContent(m, learners, onOpenPokemon, Modifier.fillMaxSize(), notes = listOfNotNull(spreadNote(m)), shinyIds = shiny, best = best)
}

/** The usage a move's, ability's or item's page shows for the player's format: live sets once the top is held, else the Smogon file; opening the page asks for them. Null until read and without real usage. */
@Composable
internal fun rememberPageUsage(data: GameData): BestUsage? {
    // Null until read: a Singles player must never see a frame of Doubles numbers.
    val format by LocalAppContainer.current.preferences.format.collectAsStateWithLifecycle(null)
    return rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, fetch = true)?.takeIf { realUsage(it) != null }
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
