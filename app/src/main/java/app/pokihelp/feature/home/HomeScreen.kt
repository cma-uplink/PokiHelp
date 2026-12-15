package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.designsystem.components.PixelSearchBar

import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.layout.imePadding
import app.pokihelp.ui.sharedPokemon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.removeToken
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.feature.dex.RecentSearches
import app.pokihelp.feature.dex.SearchFilterChips
import app.pokihelp.feature.dex.rememberRecentSearches
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.Spacing
import androidx.compose.foundation.layout.PaddingValues
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiNavAccents
import app.pokihelp.core.designsystem.PokiToolAccents
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.Flow
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.ui.Routes

/** Collects the view model; [searchRequests] emits when the top-bar search icon is tapped. */
@Composable
fun HomeScreen(
    data: GameData,
    searchRequests: Flow<Unit>,
    onOpenRegulation: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenPokemon: (String) -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenTeams: () -> Unit,
    onOpenCalc: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenTypeChart: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDexSearch: (String) -> Unit = {},
    onOpenPro: (() -> Unit)? = null,    // the Pro tools hub; null hides its tile
    onOpenDrills: (() -> Unit)? = null, // pro drills; null hides the quiz card's button
    onOpenRoute: (String) -> Unit = {}, // search results: tools, teams' tools, ability, item and move pages
) {
    val container = LocalAppContainer.current
    val vm: HomeViewModel = viewModel(
        key = "home-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    data, container.updates, container.teams.teams,
                    container.preferences.recentSpecies, container.preferences.favoriteSpecies, container.preferences.lastCalc,
                    container.preferences.format,
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val recents = rememberRecentSearches()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchRequests) {
        searchRequests.collect {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    HomeContent(
        state, vm::onQuery, vm::onQuizAnswer, vm::onUpdate, vm::onConfirmInstall, vm::onDismissUpdate,
        onOpenRegulation, onMessage, focus, modifier,
        onOpenPokemon = onOpenPokemon, onOpenTeam = onOpenTeam, onOpenTeams = onOpenTeams,
        onOpenCalc = onOpenCalc, onOpenSpeed = onOpenSpeed, onOpenTypeChart = onOpenTypeChart,
        recentSearches = recents.list, onSearchUsed = recents.add, onClearRecentSearches = recents.clear, onOpenDexSearch = onOpenDexSearch,
        onOpenPro = onOpenPro, onOpenDrills = onOpenDrills, onOpenRoute = onOpenRoute,
    )
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onQuery: (String) -> Unit,
    onQuizAnswer: (Double) -> Unit,
    onUpdate: () -> Unit,
    onConfirmInstall: () -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenRegulation: () -> Unit,
    onMessage: (String) -> Unit,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
    onOpenPokemon: (String) -> Unit = {},
    onOpenTeam: (String) -> Unit = {},
    onOpenTeams: () -> Unit = {},
    onOpenCalc: () -> Unit = {},
    onOpenSpeed: () -> Unit = {},
    onOpenTypeChart: () -> Unit = {},
    recentSearches: List<String> = emptyList(),
    onSearchUsed: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onOpenDexSearch: (String) -> Unit = {},
    onOpenPro: (() -> Unit)? = null,
    onOpenDrills: (() -> Unit)? = null,
    onOpenRoute: (String) -> Unit = {},
) {
    val pad = screenPadding()
    val foundTools = state.foundTools
    val foundTeams = state.foundTeams
    var focused by remember { mutableStateOf(false) }
    if (state.loading) {
        Column(modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SkeletonBlock(Modifier.fillMaxWidth().height(56.dp), PixelShapes.c4)
            SkeletonBlock(Modifier.fillMaxWidth().height(96.dp))
            SkeletonBlock(Modifier.fillMaxWidth().height(240.dp))
        }
        return
    }
    val searching = state.query.isNotBlank()
    val h = Modifier.padding(horizontal = pad)
    Column(modifier.fillMaxSize().imePadding()) {
        Box(h.padding(top = Spacing.xs, bottom = Spacing.sm)) { SearchBar(state.query, onQuery, focus, { onSearchUsed(state.query) }, { focused = it }) }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            if (state.update.shownRelease() != null) item { UpdateCard(state.update, onUpdate, onConfirmInstall, onDismissUpdate, h) }
            if (focused && state.query.isEmpty()) item { RecentSearches(recentSearches, onQuery, onClearRecentSearches, h) }
            if (searching) {
                val r = state.results
                if (r != null && r.filters.isNotEmpty()) item { SearchFilterChips(r.filters, { onQuery(removeToken(state.query, it)) }, h) }
                if (r != null && r.isEmpty && foundTools.isEmpty() && foundTeams.isEmpty()) item {
                    EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h)
                } else {
                    val used: (() -> Unit) -> Unit = { go -> onSearchUsed(state.query); go() }
                    // Tools and teams first: short lists, and a name typed in full is usually the place to go.
                    if (foundTools.isNotEmpty()) item {
                        SectionCard("Tools · ${foundTools.size}", h) {
                            foundTools.forEach { t ->
                                ResultRow({ used { onOpenRoute(t.route) } }) {
                                    VoxelIcon(t.icon, null)
                                    NamedDesc(t.name, t.line, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (foundTeams.isNotEmpty()) item {
                        SectionCard("Teams · ${foundTeams.size}", h) {
                            foundTeams.forEach { t ->
                                ResultRow({ used { onOpenTeam(t.id) } }) {
                                    VoxelIcon(VoxelIcons.teams, null)
                                    Text(breakAfterHyphen(t.name), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                    if (r != null) searchGroups(
                        r, h, { id -> used { onOpenPokemon(id) } },
                        onOpenDex = { used { onOpenDexSearch(state.query) } },
                    ) { route -> used { onOpenRoute(route) } }
                }
                return@LazyColumn
            }
            item { RegulationStrip(state.regulation, state.rules, onOpenRegulation, h) }
            item { ContinueCalcCard(state.lastCalc, onOpenCalc, h) }
            item {
                QuickTools(
                    listOfNotNull(
                        QuickTool("Calc", "Damage calc", VoxelIcons.calc, PokiNavAccents.calc, onOpenCalc, isTab = true),
                        QuickTool("Tiers", "Stat tiers", VoxelIcons.tiers, PokiToolAccents.tiers, onOpenSpeed),
                        QuickTool("Teams", "Team builder", VoxelIcons.teams, PokiNavAccents.teams, onOpenTeams, isTab = true),
                        onOpenPro?.let { QuickTool("Pro", "Pro tools", VoxelIcons.calc, PokiNavAccents.meta, it) },
                        QuickTool("Types", "Type chart", VoxelIcons.types, PokiToolAccents.types, onOpenTypeChart),
                    ),
                    h,
                )
            }
            item {
                Column(SectionTop) {
                    // With no team yet the empty state has its own button.
                    val hasTeams = (state.teams as? HomeTeams.Loaded)?.teams?.isNotEmpty() == true
                    SectionHeader(
                        "My teams", h, icon = VoxelIcons.teams,
                        trailing = if (hasTeams) ({ PixelButton("New", onOpenTeams, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = "New team") }) else null,
                    )
                    TeamsRow(state.teams, onOpenTeam, onOpenTeams, pad)
                }
            }
            item {
                Column(SectionTop) {
                    SectionHeader("Recent and favourites", h, icon = VoxelIcons.dex)
                    PokemonShelf(state.recent, state.favorites, onOpenPokemon, pad)
                }
            }
            state.quiz?.let { q ->
                item {
                    Column(SectionTop.then(h)) {
                        SectionHeader("Daily quiz", icon = VoxelIcons.types)
                        QuizCard(q, state.quizAnswer, onQuizAnswer, onDrills = onOpenDrills)
                    }
                }
            }
        }
    }
}

/** Tops the list's block gap up to the section gap. */
private val SectionTop = Modifier.padding(top = Rhythm.section - Rhythm.block)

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
    r: SearchResults, h: Modifier, onOpenPokemon: (String) -> Unit, onOpenDex: () -> Unit, onOpen: (String) -> Unit,
) {
    if (r.species.isNotEmpty()) item {
        SectionCard(speciesCountLabel(r), h) {
            r.species.forEach { s ->
                ResultRow({ onOpenPokemon(s.id) }) {
                    SpriteDisc(s.spriteId, s.types.first(), 40.dp, Modifier.sharedPokemon("sprite-${s.id}"), contentDescription = null)
                    // J6: upcoming forms carry the mark items and abilities use ("Not in Champions yet").
                    Column(Modifier.weight(1f).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(breakAfterHyphen(s.name), Modifier.sharedPokemon("name-${s.id}", text = true).realName(s.name), style = MaterialTheme.typography.bodyLarge)
                        TypeChipFlow { s.types.forEach { TypeChip(it, size = ChipSize.Sm, symbol = isRoomyWindow()) } }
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
                            TypeChip(m.type, size = ChipSize.Sm, symbol = isRoomyWindow())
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
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// Previews use hand-made values; nothing here ships in a production path.
private fun sp(id: String, name: String, vararg types: String) = Species(
    id = id, num = 0, name = name, types = types.toList(), baseStats = Stats(0, 0, 0, 0, 0, 0),
    abilities = Abilities("none"), baseSpecies = id, status = "legal", learnset = emptyList(), spriteId = id,
)

private val previewSpecies = listOf(
    sp("rillaboom", "Rillaboom", "Grass"), sp("sneasler", "Sneasler", "Fighting", "Poison"), sp("heatran", "Heatran", "Fire", "Steel"),
    sp("garchomp", "Garchomp", "Dragon", "Ground"), sp("incineroar", "Incineroar", "Fire", "Dark"),
    sp("pelipper", "Pelipper", "Water", "Flying"), sp("greninja", "Greninja", "Water", "Dark"),
).associateBy { it.id }

private fun previewState(answer: Double? = null, update: UpdateState = UpdateState.Idle, lastCalc: LastCalcSummary? = null) = HomeUiState(
    loading = false, regulation = "Reg M-D",
    quiz = QuizQuestion(
        "Water", previewSpecies.getValue("garchomp"), 2.0, listOf(0.0, 0.25, 0.5, 1.0, 2.0, 4.0),
        "Water is 2× against Ground, and 1× against Dragon, so 2× total.",
    ),
    quizAnswer = answer,
    update = update,
    recent = previewSpecies.values.take(4), favorites = listOf(previewSpecies.getValue("incineroar")),
    lastCalc = lastCalc?.let { HomeLastCalc.Some(it) } ?: HomeLastCalc.None,
)

private val previewRelease = AppRelease("0.2.0", 200, "Home screen, in-app updates and many fixes.\nSecond line.\nThird line.\nFourth line.", "", 0, null)

@Composable
private fun PreviewHome(dark: Boolean, state: HomeUiState) = PokiHelpTheme(darkTheme = dark) {
    Surface { HomeContent(state, {}, {}, {}, {}, {}, {}, {}, remember { FocusRequester() }) }
}

@Preview(showBackground = true, heightDp = 1500) @Composable private fun HomeLight() =
    PreviewHome(false, previewState(update = UpdateState.Available(previewRelease)))
@Preview(showBackground = true, heightDp = 1500, backgroundColor = 0xFF1B1B1F) @Composable private fun HomeDark() =
    PreviewHome(true, previewState(
        answer = 4.0, update = UpdateState.AwaitingConfirmation(previewRelease),
        lastCalc = LastCalcSummary(previewSpecies.getValue("garchomp"), "Earthquake", previewSpecies.getValue("incineroar"), "46.5–55.4%", "7.8% 2HKO", VerdictKind.CHANCE),
    ))
@Preview(showBackground = true, heightDp = 1500, widthDp = 411) @Composable private fun HomeRegular() = PreviewHome(false, previewState())
@Preview(showBackground = true, heightDp = 1500, widthDp = 360) @Composable private fun HomeCompact() = PreviewHome(false, previewState())
@Preview(showBackground = true, heightDp = 1500, widthDp = 320, fontScale = 1.3f) @Composable private fun HomeNarrowLargeText() =
    PreviewHome(false, previewState())
