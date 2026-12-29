package app.pokihelp.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.OwnedBadge
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.removeToken
import app.pokihelp.core.domain.search
import app.pokihelp.feature.dex.SearchFilterChips
import app.pokihelp.feature.dex.MoveSheet
import app.pokihelp.feature.dex.legalLearners
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.rememberRecentSearches
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import app.pokihelp.ui.sharedPokemon
import kotlinx.coroutines.flow.flatMapLatest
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
            initializer { SearchViewModel(data, SearchSources(container.teams.teams, container.teamSaver.pending,  container.preferences.recentSpecies,
                    container.preferences.format.flatMapLatest { container.meta.shownUsage(it == BattleFormat.DOUBLES) }.map { it.format }, container.brainHub.brains(data),
                )) }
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
            PixelBottomSheet({ moveId = null }) { MoveSheet(m, legalLearners(data, m.id), onOpen = { pid -> moveId = null; recents.add(state.query); onOpen(Routes.pokemon(pid)) }) }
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
    val focusManager = LocalFocusManager.current
    // A search picked from the list: its results, with the keyboard out of the way.
    val pick: (String) -> Unit = { q -> focusManager.clearFocus(); onQuery(q) }
    // The group whose "Show all" is open, for these words only.
    var all by rememberSaveable(state.query) { mutableStateOf<String?>(null) }
    BackHandler(all != null) { all = null }
    // Both go over the whole game data: once per result, not at every redraw.
    val shortcut = remember(state.query, state.results, data) { state.results?.let { abilityShortcut(state.query, it.abilities, data) } }
    val stones = remember(data) { megaTypesByItem(data.species) }
    Column(modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = pad - 12.dp, end = pad), verticalAlignment = Alignment.CenterVertically) {
            PixelIconButton(PixelIcons.back, "Back", { if (all != null) all = null else onBack() }, boxed = false)
            PixelSearchBar(state.query, onQuery, SEARCH_HINT_ALL, Modifier.weight(1f), onSearch = { onSearchUsed(state.query) }, focusRequester = focus, onClear = { onQuery("") })
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (state.query.isBlank()) start(state, recentSearches, h, pad, pick, onClearRecentSearches, onOpen)
            else results(state, h, shortcut, stones, all, { all = it }, pick, onQuery, onOpen, onOpenDexSearch, onSearchUsed, owned)
        }
    }
}

/** Before anything is typed: the last searches, two examples with filters, and the Pokémon opened last. */
private fun LazyListScope.start(state: SearchUiState, recentSearches: List<String>, h: Modifier, pad: Dp, pick: (String) -> Unit, onClear: () -> Unit, onOpen: (String) -> Unit) {
    item(key = "top") { Spacer(Modifier.height(8.dp)) }
    val recent = recentSearches.take(SEARCH_ROWS)
    if (recent.isNotEmpty()) item(key = "recent-searches") {
        SectionLabel("Recent searches", h) { TextLink("Clear", onClear, spoken = "Clear recent searches") }
        recent.forEachIndexed { i, q ->
            if (i > 0) PixelDivider(h)
            SearchLine(q, { pick(q) }, h, "Search again for $q") { PixelGlyph(Glyphs.clock, 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    item(key = "try") {
        SectionLabel("Try", h.padding(top = if (recent.isEmpty()) 0.dp else 24.dp))
        SEARCH_EXAMPLES.forEachIndexed { i, q ->
            if (i > 0) PixelDivider(h)
            SearchLine(q, { pick(q) }, h, "Search for $q") { PixelGlyph(Glyphs.search, 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (state.recent.isNotEmpty()) item(key = "recent-pokemon") { Box(Modifier.padding(top = 24.dp)) { RecentPokemon(state.recent, { onOpen(Routes.pokemon(it)) }, pad) } }
}

private fun LazyListScope.results(
    state: SearchUiState, h: Modifier, shortcut: Pair<Ability, Int>?, stones: Map<String, List<String>>, all: String?, onAll: (String?) -> Unit, pick: (String) -> Unit, onQuery: (String) -> Unit, onOpen: (String) -> Unit,
    onOpenDexSearch: (String) -> Unit, onSearchUsed: (String) -> Unit, owned: Set<String>,
) {
    val tools = state.foundTools
    val teams = state.foundTeams
    val r = state.results
    if (r != null && r.filters.isNotEmpty() && all == null) item(key = "filters") { SearchFilterChips(r.filters, { onQuery(removeToken(state.query, it)) }, h.padding(top = 8.dp, bottom = 8.dp)) }
    if (r != null && r.isEmpty && tools.isEmpty() && teams.isEmpty()) {
        item(key = "none") { EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h) }
        return
    }
    item(key = "top") { Spacer(Modifier.height(8.dp)) }
    // Opening any result first remembers the search.
    val used: (String) -> Unit = { route -> onSearchUsed(state.query); onOpen(route) }
    var first = true
    /** One group: its name, "Show all" when there are more than [SEARCH_ROWS], its rows with dividers, then [more]. */
    fun <T> group(name: String, found: List<T>, id: (T) -> String, showAll: () -> Unit = { onAll(name) }, more: (@Composable () -> Unit)? = null, row: @Composable (T) -> Unit) {
        if (found.isEmpty() || (all != null && all != name)) return
        val open = all == name
        val gap = if (first) 0.dp else 16.dp
        first = false
        item(key = name) {
            SectionLabel(name, h.padding(top = gap)) {
                if (open) TextLink("Show less", { onAll(null) }, spoken = "Show fewer $name")
                else if (found.size > SEARCH_ROWS) TextLink("Show all", showAll, spoken = "Show all ${found.size} $name")
            }
        }
        itemsIndexed(if (open) found else found.take(SEARCH_ROWS), key = { _, x -> "$name-${id(x)}" }) { i, x ->
            Column(h) { if (i > 0) PixelDivider(); row(x) }
        }
        if (more != null) item(key = "$name-more") { Column(h) { PixelDivider(); more() } }
    }
    group("Tools", tools, { it.route }) { t -> SearchLine(t.name, { used(t.route) }, spoken = "${t.name}. ${t.line}") { AppIcon(t.icon, null, size = AppIconSize.section) } }
    group("Teams", teams, { it.team.id }) { t ->
        val grade = state.grades[t.team.id]
        ResultRow(
            t.team.name, t.has?.let { "Has $it" }, { used(Routes.team(t.team.id)) }, teamSpoken(t, grade), height = 56.dp,
            leading = { if (grade == null) { if (t.team.id in state.ungraded) Spacer(Modifier.size(40.dp)) else SkeletonBlock(Modifier.size(40.dp)) } else GradeTile(grade.square, grade.tone, GradeSize.Small) },
            end = { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
    }
    if (r == null) return
    val filtered = r.filters.any { it !is QueryFilter.Unknown }
    val inDex = { onSearchUsed(state.query); onOpenDexSearch(state.query) }
    group(
        "Pokémon", r.species, { it.id }, showAll = inDex, // the Dex lists every match, with its own order and filters
        more = if (filtered && r.species.size <= SEARCH_ROWS) ({ SearchLine("Open in Dex", inDex) { AppIcon(IconMeaning.Dex, null, size = AppIconSize.section) } }) else null,
    ) { s ->
        val rank = state.ranks[s.id]
        val mine = ownedKey(s) in owned
        ResultRow(
            displayName(s), if (s.isUpcoming) "Not in Champions yet" else null, { used(Routes.pokemon(s.id)) }, speciesSpoken(s, rank, mine),
            Modifier.peekOnRow(s.spriteId), height = 56.dp,
            leading = {
                Box {
                    SpriteSlot(s.spriteId, s.types.first(), Dense.listSprite, Modifier.sharedPokemon("sprite-${s.id}"), contentDescription = null)
                    if (mine) OwnedBadge(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
                }
            },
            afterTitle = { s.types.forEach { TypeIcon(it) } },
            end = if (rank == null) null else ({ Text("#$rank", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false) }),
        )
    }
    group("Moves", r.moves, { it.id }) { m -> SearchMoveRow(m, { used(Routes.move(m.id)) }) }
    // An ability typed in full also offers its Pokémon, listed with the filter chip.
    group("Abilities", r.abilities, { it.id }, more = shortcut?.let { (a, n) -> { SearchLine("Pokémon with ${a.name} · $n", { pick(abilityQuery(a)) }) { AppIcon(IconMeaning.Dex, null, size = AppIconSize.section) } } }) { a ->
        ResultRow(a.name, a.desc, { used(Routes.ability(a.id)) }, textSpoken(a.name, a.desc))
    }
    group("Items", r.items, { it.id }) { x -> ResultRow(x.name, x.desc, { used(Routes.item(x.id)) }, textSpoken(x.name, x.desc), leading = { ItemTile(x.id, stones[x.id], size = 32.dp) }) }
}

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
