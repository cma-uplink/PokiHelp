package app.pokihelp.feature.home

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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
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
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.Spacing
import androidx.compose.foundation.layout.PaddingValues
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiNavAccents
import app.pokihelp.core.designsystem.PokiToolAccents
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.Flow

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
) {
    val pad = screenPadding()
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
        Box(h.padding(top = Spacing.xs, bottom = Spacing.sm)) { SearchBar(state.query, onQuery, focus) }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (state.update.shownRelease() != null) item { UpdateCard(state.update, onUpdate, onConfirmInstall, onDismissUpdate, h) }
            if (searching) {
                val r = state.results
                if (r != null && r.isEmpty) item {
                    EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h)
                } else if (r != null) searchGroups(r, h, onOpenPokemon) { onMessage("Details arrive with the Dex") }
                return@LazyColumn
            }
            item { RegulationStrip(state.regulation, state.rules, onOpenRegulation, h) }
            item { ContinueCalcCard(state.lastCalc, onOpenCalc, h) }
            item {
                QuickTools(
                    listOf(
                        QuickTool("Calc", "Damage calc", VoxelIcons.calc, PokiNavAccents.calc, onOpenCalc),
                        QuickTool("Tiers", "Stat tiers", VoxelIcons.tiers, PokiToolAccents.tiers, onOpenSpeed),
                        QuickTool("Teams", "Team builder", VoxelIcons.teams, PokiNavAccents.teams, onOpenTeams),
                        QuickTool("Types", "Type chart", VoxelIcons.types, PokiToolAccents.types, onOpenTypeChart),
                    ),
                    h,
                )
            }
            item {
                Column {
                    SectionHeader("My teams", h, icon = VoxelIcons.teams)
                    TeamsRow(state.teams, onOpenTeam, onOpenTeams, pad)
                }
            }
            item {
                Column {
                    SectionHeader("Recent & favourites", h, icon = VoxelIcons.dex)
                    PokemonShelf(state.recent, state.favorites, onOpenPokemon, pad)
                }
            }
            state.quiz?.let { q ->
                item {
                    Column(h) {
                        SectionHeader("Daily quiz", icon = VoxelIcons.types)
                        QuizCard(q, state.quizAnswer, onQuizAnswer)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, focus: FocusRequester) {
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
    TextField(
        value = query, onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).focusRequester(focus),
        placeholder = {
            Text(
                hint, maxLines = 1, softWrap = false,
            )
        },
        leadingIcon = { PixelIcon(PixelIcons.search, null, size = Dense.glyphButton) },
        trailingIcon = if (query.isNotEmpty()) ({
            IconButton({ onQuery("") }, shape = PixelShapes.c4) { PixelIcon(PixelIcons.cross, "Clear search", size = Dense.glyphButton) }
        }) else null,
        singleLine = true, shape = PixelShapes.c4,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
    )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchGroups(r: SearchResults, h: Modifier, onOpenPokemon: (String) -> Unit, onTap: () -> Unit) {
    if (r.species.isNotEmpty()) item {
        SectionCard("Pokémon · ${r.species.size}", h) {
            r.species.forEach { s ->
                ResultRow({ onOpenPokemon(s.id) }) {
                    SpriteDisc(s.spriteId, s.types.first(), 40.dp, Modifier.sharedPokemon("sprite-${s.id}"), contentDescription = null)
                    Text(breakAfterHyphen(s.name), Modifier.weight(1f).sharedPokemon("name-${s.id}", text = true).realName(s.name), style = MaterialTheme.typography.bodyLarge)
                    s.types.forEach { TypeChip(it, size = ChipSize.Sm) }
                }
            }
        }
    }
    if (r.moves.isNotEmpty()) item {
        SectionCard("Moves · ${r.moves.size}", h) {
            r.moves.forEach { m ->
                ResultRow(onTap) {
                    TypeChip(m.type, size = ChipSize.Sm)
                    Text(m.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(m.category, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (r.abilities.isNotEmpty()) item {
        SectionCard("Abilities · ${r.abilities.size}", h) {
            r.abilities.forEach { a -> NamedDescRow(a.name, a.desc, onTap) }
        }
    }
    if (r.items.isNotEmpty()) item {
        SectionCard("Items · ${r.items.size}", h) {
            r.items.forEach { i -> NamedDescRow(i.name, i.desc, onTap) }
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
private fun NamedDescRow(name: String, desc: String, onTap: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onTap), verticalArrangement = Arrangement.Center) {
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
@Preview(showBackground = true, heightDp = 1500, widthDp = 320, fontScale = 1.3f) @Composable private fun HomeNarrowLargeText() =
    PreviewHome(false, previewState())
