package app.pokihelp.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.homeCue
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.removeToken
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.RecentSearches
import app.pokihelp.feature.dex.SearchFilterChips
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.rememberRecentSearches
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.feature.search.abilityQuery
import app.pokihelp.feature.search.abilityShortcut
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.tracker.TrackerStore
import app.pokihelp.feature.tracker.trackerDataStore
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import app.pokihelp.ui.sharedPokemon
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import app.pokihelp.core.designsystem.AppIconSize

/** Collects the view model; [searchRequests] emits when the top-bar search icon is tapped. [onOpen] takes a route, a tab's included. */
@Composable
fun HomeScreen(
    data: GameData, searchRequests: Flow<Unit>, snackbar: SnackbarHostState, onOpen: (String) -> Unit, onOpenDexSearch: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val vm: HomeViewModel = viewModel(
        key = "home-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    data, container.updates,
                    HomeSources(
                        container.teams.teams, container.teamSaver.pending, container.teamHistory.editedAt, container.preferences.recentSpecies,
                        container.preferences.lastCalc, TrackerStore(appContext.trackerDataStore).session, container.preferences.format,
                        container.brainHub.brains(data), { doubles -> container.meta.threatIds(doubles, data, container.samples) },
                        container.meta.usage, container.meta.tournaments, container.matches.state, container.seasons.state, container.teams::update,
                        shown = container.meta::shownUsage,
                        // Sets a threat surface already cached only: Home never asks for them at app start.
                        liveThreats = { doubles -> container.meta.cachedLiveThreats(doubles, data) },
                        liveMovers = container.meta::liveMovers,
                    ),
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val page by vm.page.collectAsStateWithLifecycle()
    val writing by vm.writing.collectAsStateWithLifecycle()
    val recents = rememberRecentSearches()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(vm) { vm.onResume(); onPauseOrDispose { } }
    val mascot = rememberHomeMascot()
    LaunchedEffect(searchRequests) {
        searchRequests.collect {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showSnackbar(m.text, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let { onOpen(Routes.team(it)) }
        }
    }
    HomeContent(
        data, state, page, focus, vm::onQuery, onOpen, modifier,
        writing = writing, onDismissUpdate = vm::onDismissUpdate,
        onNewTeam = { vm.onNewTeam { onOpen(Routes.team(it)) } },
        // The app-wide preview for a shared team takes it from here.
        onPaste = {
            scope.launch {
                val text = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(appContext)?.toString()
                if (text.isNullOrBlank()) snackbar.showSnackbar("Copy a Showdown team first, then tap Paste") else container.incoming.value = text
            }
        },
        onCopy = vm::onCopy,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, onOpenDexSearch = onOpenDexSearch,
        mascot = mascot,
        onMascotShown = { if (homeGreetedBy(it, spotShown = true)) homeGreeted = true },
    )
}

/**
 * Home's mascot: new meta data since the last visit, else a greeting by the hour once per app start, else Idle. Idle until the
 * usage file's stamp is read, so it doesn't greet and then switch to the surprise; and as a spot's first cue never speaks, that
 * Idle opening is what lets the greeting speak.
 */
@Composable
private fun rememberHomeMascot(): MascotCue {
    val container = LocalAppContainer.current
    val prefs = container.preferences
    val greeted = remember { homeGreeted } // read once per visit: rotating or coming back doesn't greet again
    val hour = remember { LocalTime.now().hour }
    var newData by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        combine(container.meta.usageStamp, container.meta.loaded) { stamp, loaded -> stamp to loaded }.distinctUntilChanged()
            .collect { (stamp, loaded) ->
                val seen = prefs.lastSeenMetaStamp.first()
                val fresh = homeNewData(loaded, stamp, seen) ?: return@collect
                newData = newData == true || fresh
                // Seen now, so the surprise plays once; a first launch stores its baseline.
                if (stamp != null && stamp != seen) prefs.setLastSeenMetaStamp(stamp)
            }
    }
    return newData?.let { homeCue(hour, it, greeted) } ?: MascotCue(BittoPose.Idle, null)
}

@Composable
fun HomeContent(
    data: GameData, state: HomeUiState, page: HomePage?, focus: FocusRequester, onQuery: (String) -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier,
    writing: Boolean = false,
    onDismissUpdate: () -> Unit = {},
    onNewTeam: () -> Unit = {}, onPaste: () -> Unit = {}, onCopy: (Tournament, TourTeam) -> Unit = { _, _ -> },
    recentSearches: List<String> = emptyList(), onSearchUsed: (String) -> Unit = {}, onClearRecentSearches: () -> Unit = {}, onOpenDexSearch: (String) -> Unit = {},
    mascot: MascotCue? = null, // the header's mascot; null leaves it out (previews)
    onMascotShown: (MascotCue) -> Unit = {}, // each cue the spot really showed
) {
    val pad = screenPadding()
    val h = Modifier.padding(horizontal = pad)
    var focused by remember { mutableStateOf(false) }
    val mascotState = rememberMascotState(MascotScreen.HOME)
    val focusManager = LocalFocusManager.current
    // Open from the first tap until it is closed: the rest of Home is hidden meanwhile.
    val searching = focused || state.query.isNotBlank()
    val close = { onQuery(""); focusManager.clearFocus() }
    BackHandler(searching) { close() }
    Column(modifier.fillMaxSize().imePadding()) {
        val header = h.padding(top = Spacing.xs, bottom = Spacing.sm)
        val bar: @Composable RowScope.() -> Unit = {
            if (searching) PixelIconButton(PixelIcons.back, "Close search", close)
            Box(Modifier.weight(1f)) { SearchBar(state.query, onQuery, focus, { onSearchUsed(state.query) }, { focused = it }) }
        }
        // The mascot keeps its place while searching, so closing the search never replays its reaction.
        if (mascot == null) Row(header, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), content = bar)
        else MascotRow(mascot, mascotState, header, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), onSpotShown = onMascotShown, content = bar)
        LazyColumn(
            Modifier.weight(1f), state = key(searching) { rememberLazyListState() }, contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            if (searching) search(state, data, h, pad, onQuery, onOpen, recentSearches, onSearchUsed, onClearRecentSearches, onOpenDexSearch)
            else {
                if (state.update.shownRelease() != null) item(key = "update") { UpdateCard(state.update, onDismissUpdate, h) }
                if (page == null) item(key = "loading") { SkeletonBlock(h.fillMaxWidth().height(264.dp)) } else home(page, data, h, pad, onOpen, writing, onNewTeam, onPaste, onCopy)
            }
        }
    }
}

/** Home itself, top to bottom: your team, pick up, tools, meta now, my season. */
private fun LazyListScope.home(
    page: HomePage, data: GameData, h: Modifier, pad: Dp, onOpen: (String) -> Unit, writing: Boolean,
    onNewTeam: () -> Unit, onPaste: () -> Unit, onCopy: (Tournament, TourTeam) -> Unit,
) {
    item(key = "team") {
        when (val t = page.teams) {
            HomeTeams.Error -> EmptyState(BittoPose.Error, "Couldn't load teams", "Your saved teams are kept. Open Teams or restart ${AppIdentity.APP_NAME} to try again.", h)
            is HomeTeams.Loaded ->
                if (t.teams.isEmpty()) FirstTeamCard(onNewTeam, onPaste, { onOpen(Routes.BEST_SIX) }, enabled = !writing, modifier = h)
                else TeamPager(t.teams, page.glances, onOpen, pad)
        }
    }
    page.pickUp?.let { item(key = "pickup") { PickUpRow(it, onOpen, h) } }
    item(key = "tools") { HomeTools(onOpen, h) }
    page.meta?.let { m ->
        item(key = "meta") {
            Column(h) {
                LinkHeader("Meta now", IconMeaning.Meta, "Open Meta", { onOpen(Routes.META) })
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // A mover's page opens on its Usage tab, as from the Meta tab. The ladder's source is its own; with no rows the
                    // source is the tournament's, named under the winner, so it is not drawn twice.
                    if (m.rows.isNotEmpty()) {
                        LadderCard(m, { id -> DetailTabRequest.request(id, DetailTab.USAGE); onOpen(Routes.pokemon(id)) })
                        SourceLine(m.label, m.source, m.sourceUrl)
                    }
                    m.winner?.let { (t, team) ->
                        WinnerCard(t, team, data, writing, { onOpen(Routes.tournament(it)) }, onCopy)
                        m.winnerSource?.let { SourceLine(m.winnerLabel, it, m.winnerUrl) }
                    }
                }
            }
        }
    }
    page.season?.let { s ->
        item(key = "season") {
            Column(h) {
                LinkHeader("My season", IconMeaning.Seasons, "Open Season goals", { onOpen(Routes.SEASONS) })
                SeasonCard(s, { onOpen(Routes.SEASONS) })
            }
        }
    }
}

/** The open search: recent searches and Pokémon until something is typed, then the results. */
private fun LazyListScope.search(
    state: HomeUiState, data: GameData, h: Modifier, pad: Dp, onQuery: (String) -> Unit, onOpen: (String) -> Unit,
    recentSearches: List<String>, onSearchUsed: (String) -> Unit, onClearRecentSearches: () -> Unit, onOpenDexSearch: (String) -> Unit,
) {
    val foundTools = state.foundTools
    val foundTeams = state.foundTeams
    if (state.query.isBlank()) {
        item { RecentSearches(recentSearches, onQuery, onClearRecentSearches, h) }
        item { RecentPokemon(state.recent, { onOpen(Routes.pokemon(it)) }, pad) }
        return
    }
    val r = state.results
    if (r != null && r.filters.isNotEmpty()) item { SearchFilterChips(r.filters, { onQuery(removeToken(state.query, it)) }, h) }
    if (r != null && r.isEmpty && foundTools.isEmpty() && foundTeams.isEmpty()) {
        item { EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h) }
        return
    }
    val used: (() -> Unit) -> Unit = { go -> onSearchUsed(state.query); go() }
    // Tools and teams first: short lists, and a name typed in full is usually the place to go.
    if (foundTools.isNotEmpty()) item {
        SectionCard("Tools · ${foundTools.size}", h) {
            foundTools.forEach { t ->
                ResultRow({ used { onOpen(t.route) } }) {
                    AppIcon(t.icon, null, size = AppIconSize.menu)
                    NamedDesc(t.name, t.line, Modifier.weight(1f))
                }
            }
        }
    }
    if (foundTeams.isNotEmpty()) item {
        SectionCard("Teams · ${foundTeams.size}", h) {
            foundTeams.forEach { t ->
                ResultRow({ used { onOpen(Routes.team(t.id)) } }) {
                    AppIcon(IconMeaning.Teams, null, size = AppIconSize.menu)
                    Text(breakAfterHyphen(t.name), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    if (r != null) searchGroups(
        r, h, { id -> used { onOpen(Routes.pokemon(id)) } },
        onOpenDex = { used { onOpenDexSearch(state.query) } },
        query = state.query, data = data, onQuery = onQuery,
    ) { route -> used { onOpen(route) } }
}

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, focus: FocusRequester, onSearch: () -> Unit, onFocusChange: (Boolean) -> Unit) {
    // Never ellipsize or clip: measure the hints up front and use the longest that fits one line, "Search" as the floor.
    val hints = listOf("Search Pokémon, moves, abilities, items", "Search Pokémon, moves, items", "Search")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.bodyLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    // Field chrome around the placeholder: leading icon, its padding and the end padding (kept generous).
    val availablePx = with(density) { (maxWidth - 88.dp).roundToPx() }
    val hint = remember(availablePx, style, density, measurer) {
        hints.firstOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= availablePx } ?: hints.last()
    }
    // Same 48dp pixel field as the Dex search.
    PixelSearchBar(query, onQuery, hint, onSearch = onSearch, focusRequester = focus, onClear = { onQuery("") }, onFocusChange = onFocusChange)
    }
}

/** "Pokémon · 20 of 64" when the group was cut to its limit. */
internal fun speciesCountLabel(r: SearchResults): String =
    "Pokémon · " + if (r.speciesTotal > r.species.size) "${r.species.size} of ${r.speciesTotal}" else "${r.species.size}"

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.searchGroups(
    r: SearchResults, h: Modifier, onOpenPokemon: (String) -> Unit, onOpenDex: () -> Unit,
    query: String, data: GameData, onQuery: (String) -> Unit, onOpen: (String) -> Unit,
) {
    if (r.species.isNotEmpty()) item {
        SectionCard(speciesCountLabel(r), h) {
            r.species.forEach { s ->
                ResultRow({ onOpenPokemon(s.id) }) {
                    SpriteDisc(s.spriteId, s.types.first(), Sprites.row, Modifier.sharedPokemon("sprite-${s.id}"), contentDescription = null)
                    // J6: upcoming forms carry the mark items and abilities use ("Not in Champions yet").
                    Column(Modifier.weight(1f).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // The name the rest of the app shows ("Mega Charizard X"), not the data's "Charizard-Mega-X".
                        val name = displayName(s)
                        Text(breakAfterHyphen(name), Modifier.sharedPokemon("name-${s.id}", text = true).realName(name), style = MaterialTheme.typography.bodyLarge)
                        TypeChipFlow { s.types.forEach { TypeChip(it, size = ChipSize.Full, symbol = isRoomyWindow()) } }
                        if (s.isUpcoming) NotInChampionsNote()
                    }
                }
            }
            // A filtered search lists every match in the Dex, with its sort and type chips.
            if (r.filters.any { it !is QueryFilter.Unknown }) ResultRow(onOpenDex) {
                PixelIcon(PixelIcons.chevronRight, null)
                Text("Open in Dex", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    if (r.moves.isNotEmpty()) item {
        SectionCard("Moves · ${r.moves.size}", h) {
            r.moves.forEach { m ->
                ResultRow({ onOpen(Routes.move(m.id)) }) {
                    Column(Modifier.weight(1f).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(m.name, style = MaterialTheme.typography.bodyLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            TypeChip(m.type, size = ChipSize.Full, symbol = isRoomyWindow())
                            Text(m.category, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (r.abilities.isNotEmpty()) item {
        SectionCard("Abilities · ${r.abilities.size}", h) {
            r.abilities.forEach { a -> NamedDescRow(a.name, a.desc) { onOpen(Routes.ability(a.id)) } }
            // An ability typed in full also offers its Pokémon, listed here with the filter chip and "Open in Dex".
            remember(r, query, data) { abilityShortcut(query, r.abilities, data) }?.let { (a, n) ->
                ResultRow({ onQuery(abilityQuery(a)) }) {
                    PixelIcon(PixelIcons.chevronRight, null)
                    Text("Pokémon with ${a.name} · $n", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    if (r.items.isNotEmpty()) item {
        SectionCard("Items · ${r.items.size}", h) {
            r.items.forEach { i -> NamedDescRow(i.name, i.desc) { onOpen(Routes.item(i.id)) } }
        }
    }
}

@Composable
private fun ResultRow(onTap: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onTap),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md), content = content,
    )
}

@Composable
private fun NamedDescRow(name: String, desc: String, onTap: () -> Unit) =
    NamedDesc(name, desc, Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onTap))

@Composable
private fun NamedDesc(name: String, desc: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// Previews use hand-made values; nothing here ships in a production path.
private fun previewTeam(id: String, name: String) = HomeTeam(
    TeamListItem(id, name, listOf("garchomp" to "Dragon", "incineroar" to "Fire", "rillaboom" to "Grass", "sneasler" to "Fighting", "pelipper" to "Water").map { (s, t) -> TeamMember(s, t, s) } + TeamMember(null, "normal", "Empty slot")),
    emptyList(),
)

private val previewTeams = listOf(previewTeam("a", "Rain Balance"), previewTeam("b", "A team with a rather long name"))
private val previewPage = HomePage(
    HomeTeams.Loaded(previewTeams), PickUp(PickUpKind.CALC, listOf("Garchomp, Earthquake vs Incineroar", "Garchomp vs Incineroar"), Routes.CALC),
    previewTeams.associateWith { TeamGlance(GradeView("B", "Grade B · 68 of 100", "Grade B, 68 of 100", StatusTone.WARN), listOf(Attention("Weak to Rock: 3 of 6", ""), Attention("No answer to Garchomp", "")), source = "Updated 20 Dec 2026", top = 6, liveDate = "20 Dec 2026") },
    season = SeasonNow("Season Dec 2026", WinLoss(12, 8), GoalProgress("Wins 12 of 30", 0.4f, false, "18 wins to go")),
)
private val previewRelease = AppRelease("0.2.0", 200, "Home screen and many fixes.\nSecond line.\nThird line.\nFourth line.", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.2.0")

@Composable
private fun PreviewHome(dark: Boolean, page: HomePage?, narrow: Boolean = false, update: UpdateState = UpdateState.Idle) = PokiHelpTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalNarrowWindow provides narrow) { Surface { HomeContent(previewDetailData, HomeUiState(update = update), page, remember { FocusRequester() }, {}, {}) } }
}

@Preview(showBackground = true, heightDp = 1100, widthDp = 411) @Composable private fun Home411() = PreviewHome(false, previewPage)
@Preview(showBackground = true, heightDp = 1100, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun Home411Dark() =
    PreviewHome(true, previewPage, update = UpdateState.Available(previewRelease))
@Preview(showBackground = true, heightDp = 1100, widthDp = 360) @Composable private fun Home360() = PreviewHome(false, previewPage)
@Preview(showBackground = true, heightDp = 1100, widthDp = 320, fontScale = 1.3f) @Composable private fun Home320() = PreviewHome(false, previewPage, narrow = true)
@Preview(showBackground = true, heightDp = 700, widthDp = 320, fontScale = 1.3f) @Composable private fun HomeNoTeam320() =
    PreviewHome(false, HomePage(HomeTeams.Loaded(emptyList())), narrow = true)
