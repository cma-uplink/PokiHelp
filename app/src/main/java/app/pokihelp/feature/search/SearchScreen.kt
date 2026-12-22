package app.pokihelp.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.removeToken
import app.pokihelp.core.domain.search
import app.pokihelp.feature.dex.RecentSearches
import app.pokihelp.feature.dex.SearchFilterChips
import app.pokihelp.feature.dex.SearchTipChips
import app.pokihelp.feature.dex.MoveSheet
import app.pokihelp.feature.dex.legalLearners
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.rememberRecentSearches
import app.pokihelp.feature.home.RecentPokemon
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import app.pokihelp.ui.sharedPokemon
import kotlinx.coroutines.flow.map

/** A move row asks for the move's route; the page answers with the Dex's move sheet instead (Q60), so back stays in search. */
private val MOVE_ROUTE = Routes.move("")

/** The search page: its own header (back and field), then recent things or the results. [onOpen] takes a route, a tab's included. */
@Composable
fun SearchScreen(data: GameData, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: SearchViewModel = viewModel(
        key = "search-${data.dataVersion}",
        factory = viewModelFactory {
            initializer { SearchViewModel(data, SearchSources(container.teams.teams, container.teamSaver.pending, container.preferences.recentSpecies)) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val recents = rememberRecentSearches()
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Once per visit: coming back from a result keeps the keyboard down.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    var moveId by rememberSaveable { mutableStateOf<String?>(null) }
    SearchContent(
        data, state, vm::onQuery, { r -> if (r.startsWith(MOVE_ROUTE)) moveId = r.removePrefix(MOVE_ROUTE) else onOpen(r) }, onOpenDexSearch, onBack, modifier,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, owned = owned, focus = focus,
    )
    moveId?.let { id ->
        data.movesById[id]?.let { m ->
            PixelBottomSheet({ moveId = null }) { MoveSheet(m, legalLearners(data, m.id), onOpen = { pid -> moveId = null; onOpen(Routes.pokemon(pid)) }) }
        }
    }
}

@Composable
internal fun SearchContent(
    data: GameData, state: SearchUiState, onQuery: (String) -> Unit, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit, onBack: () -> Unit,
    modifier: Modifier = Modifier, recentSearches: List<String> = emptyList(), onSearchUsed: (String) -> Unit = {}, onClearRecentSearches: () -> Unit = {},
    owned: Set<String> = emptySet(), focus: FocusRequester = remember { FocusRequester() },
) {
    val pad = screenPadding()
    val h = Modifier.padding(horizontal = pad)
    Column(modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PixelIconButton(PixelIcons.back, "Back", onBack, boxed = false)
            SearchField(state.query, onQuery, focus, { onSearchUsed(state.query) }, Modifier.weight(1f))
        }
        LazyColumn(
            Modifier.weight(1f), state = rememberLazyListState(), contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.query.isBlank()) {
                item(key = "recent-pokemon") { RecentPokemon(state.recent, { onOpen(Routes.pokemon(it)) }, pad) }
                if (recentSearches.isNotEmpty()) item(key = "recent-searches") { RecentSearches(recentSearches, onQuery, onClearRecentSearches, h, showHint = false) }
                item(key = "tips") {
                    Column(h, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text("Try", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
                        SearchTipChips(onPick = onQuery)
                    }
                }
            } else results(state, data, h, onQuery, onOpen, onOpenDexSearch, onSearchUsed, owned)
        }
    }
}

/** The field, with the longest hint that fits one line (never ellipsized or clipped), plain "Search" as the floor. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, focus: FocusRequester, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.pokiType.bodyLarge
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Chrome around the placeholder: leading icon, its gap, both paddings, and room for the clear button (kept generous).
        val availablePx = with(density) { (maxWidth - 88.dp).roundToPx() }
        val hint = remember(availablePx, style, density, measurer) {
            SEARCH_HINTS.firstOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= availablePx } ?: SEARCH_HINTS.last()
        }
        PixelSearchBar(query, onQuery, hint, onSearch = onSearch, focusRequester = focus, onClear = { onQuery("") })
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.results(
    state: SearchUiState, data: GameData, h: Modifier, onQuery: (String) -> Unit, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit,
    onSearchUsed: (String) -> Unit, owned: Set<String>,
) {
    val tools = state.foundTools
    val teams = state.foundTeams
    val r = state.results
    if (r != null && r.filters.isNotEmpty()) item(key = "filters") { SearchFilterChips(r.filters, { onQuery(removeToken(state.query, it)) }, h) }
    if (r != null && r.isEmpty && tools.isEmpty() && teams.isEmpty()) {
        item(key = "none") { EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h) }
        return
    }
    // Opening any result first remembers the search.
    val used: (String) -> Unit = { route -> onSearchUsed(state.query); onOpen(route) }
    if (tools.isNotEmpty()) item(key = "tools") {
        Group("Tools", tools.size.toString(), h) {
            tools.forEachIndexed { i, t ->
                if (i > 0) PixelDivider()
                LinkRow(t.name, t.line, { used(t.route) }, leading = { AppIcon(t.icon, null, size = AppIconSize.header) })
            }
        }
    }
    if (teams.isNotEmpty()) item(key = "teams") {
        Group("Teams", teams.size.toString(), h) {
            teams.forEachIndexed { i, t ->
                if (i > 0) PixelDivider()
                LinkRow(breakAfterHyphen(t.name), null, { used(Routes.team(t.id)) }, leading = { AppIcon(IconMeaning.Teams, null, size = AppIconSize.header) })
            }
        }
    }
    if (r == null) return
    if (r.species.isNotEmpty()) item(key = "species") {
        Group("Pokémon", speciesCountText(r), h) {
            r.species.forEachIndexed { i, s ->
                if (i > 0) PixelDivider()
                PokemonListRow(
                    s.num, displayName(s), s.types, s.spriteId, trailingValue = s.baseStats.total.toString(), trailingLabel = "BST",
                    onClick = { used(Routes.pokemon(s.id)) }, spriteModifier = Modifier.sharedPokemon("sprite-${s.id}"),
                    owned = ownedKey(s) in owned, note = if (s.isUpcoming) ({ NotInChampionsNote() }) else null,
                )
            }
            // A filtered search lists every match in the Dex, with its sort and type chips.
            if (r.filters.any { it !is QueryFilter.Unknown }) {
                PixelDivider()
                LinkRow("Open in Dex", null, { onSearchUsed(state.query); onOpenDexSearch(state.query) }, leading = { AppIcon(IconMeaning.Dex, null, size = AppIconSize.header) })
            }
        }
    }
    if (r.moves.isNotEmpty()) item(key = "moves") {
        Group("Moves", r.moves.size.toString(), h) {
            r.moves.forEachIndexed { i, m ->
                if (i > 0) PixelDivider()
                SearchMoveRow(m, { used(Routes.move(m.id)) })
            }
        }
    }
    if (r.abilities.isNotEmpty()) item(key = "abilities") {
        // An ability typed in full also offers its Pokémon, listed with the filter chip and "Open in Dex".
        val shortcut = remember(r, state.query, data) { abilityShortcut(state.query, r.abilities, data) }
        Group("Abilities", r.abilities.size.toString(), h) {
            r.abilities.forEachIndexed { i, a ->
                if (i > 0) PixelDivider()
                LinkRow(a.name, a.desc, { used(Routes.ability(a.id)) })
            }
            shortcut?.let { (a, n) ->
                PixelDivider()
                LinkRow("Pokémon with ${a.name} · $n", null, { onQuery(abilityQuery(a)) })
            }
        }
    }
    if (r.items.isNotEmpty()) item(key = "items") {
        Group("Items", r.items.size.toString(), h) {
            r.items.forEachIndexed { i, x ->
                if (i > 0) PixelDivider()
                LinkRow(x.name, x.desc, { used(Routes.item(x.id)) })
            }
        }
    }
}

@Composable
private fun Group(label: String, count: String, modifier: Modifier, rows: @Composable () -> Unit) =
    Column(modifier) { SearchGroupHeader(label, count); rows() }

// Previews use the Dex's small hand-made data; nothing here ships in a production path.
@Composable
private fun PreviewSearch(query: String, dark: Boolean = false, narrow: Boolean = false, empty: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    val data = previewDetailData
    val state = if (empty) SearchUiState(recent = data.species.take(4))
    else SearchUiState(query, search(query, data), matchTools(query, searchTools()))
    androidx.compose.runtime.CompositionLocalProvider(LocalNarrowWindow provides narrow) {
        Surface { SearchContent(data, state, {}, {}, {}, {}, recentSearches = if (empty) listOf("garchomp", "type:fire speed>100") else emptyList()) }
    }
}

@Preview(showBackground = true, heightDp = 900, widthDp = 411) @Composable private fun Search411() = PreviewSearch("char")
@Preview(showBackground = true, heightDp = 900, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun Search411Dark() = PreviewSearch("char", dark = true)
@Preview(showBackground = true, heightDp = 900, widthDp = 360) @Composable private fun Search360() = PreviewSearch("char")
@Preview(showBackground = true, heightDp = 900, widthDp = 320, fontScale = 1.3f) @Composable private fun Search320() = PreviewSearch("char", narrow = true)
@Preview(showBackground = true, heightDp = 700, widthDp = 411) @Composable private fun SearchEmpty() = PreviewSearch("", empty = true)
@Preview(showBackground = true, heightDp = 700, widthDp = 411) @Composable private fun SearchBy() = PreviewSearch("by")
@Preview(showBackground = true, heightDp = 700, widthDp = 411) @Composable private fun SearchAbility() = PreviewSearch("intimidate")
@Preview(showBackground = true, heightDp = 700, widthDp = 411) @Composable private fun SearchFilter() = PreviewSearch("type:fire")
