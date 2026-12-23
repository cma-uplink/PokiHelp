package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.feature.teams.slotUsageOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.toggleType
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.typechart.MultiplierBadge
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** How long a pick waits for its live moves before settling on its types. */
const val MOVES_TIMEOUT_MS = 6_000L

val MatchFinderHelp = HelpTopic(
    "Matchup finder",
    listOf(
        "Pick the Pokémon that gives you trouble, or tap one of today's top threats. The finder fills in the types it hits with, and lists Pokémon that resist them.",
        "To choose types yourself, tap Pick types instead, then fill in the sentence: the first blank is resist, immune or weak, and the second is the types.",
        "A Pokémon must match every type you pick.",
        "Results are grouped by how well they match, best first. Each row says why, such as its typing or an ability.",
    ),
    "Show Pokémon that are immune to Ground: Flying types, plus Rotom-Wash with Levitate.",
)

/** The finder's choices. */
data class FinderChoice(
    val mode: FinderMode, val selected: List<String>, val abilities: Boolean = true, val ownedFirst: Boolean = true,
    val pick: FinderPick? = null, val advanced: Boolean = false,
)

/**
 * [problems]: the team's weak types, only when opened for a team. [owned] is the "From your teams" section (empty unless owned
 * first is on and some match is owned); [groups] hold the other rows.
 */
data class FinderUi(
    val choice: FinderChoice, val problems: List<String>, val owned: List<FinderRow>, val groups: List<FinderGroup>,
    val suggestions: FinderSuggestions = FinderSuggestions(emptyList(), "", false),
) {
    val count: Int get() = owned.size + groups.sumOf { it.rows.size }
}

/**
 * Starting choice from the route. From a team, the open type (sent first) is the only pre-selected one: resisting all of a
 * team's weak types at once rarely fits anyone, and the button that opens this promises the open type.
 */
fun initialChoice(types: List<String>, mode: String?, teamId: String?, advancedArg: String? = null): FinderChoice {
    val known = knownTypes(types)
    return FinderChoice(FinderMode.parse(mode), known.take(if (teamId != null) 1 else FINDER_MAX_TYPES), advanced = initialAdvanced(types, advancedArg))
}

@OptIn(ExperimentalCoroutinesApi::class)
class MatchFinderViewModel(
    private val data: GameData, owned: Flow<Set<String>>, types: List<String>, mode: String?, teamId: String?, advancedArg: String? = null,
    suggestions: Flow<FinderSuggestions> = flowOf(FinderSuggestions(emptyList(), "", false)),
    /** The Pokémon's usage from the live ladder (asking for its sets first), else Smogon; null with none. */
    private val usageOf: suspend (String) -> SlotUsage? = { null },
) : ViewModel() {
    private val roster by lazy { calcRoster(data) } // first read on Default below
    private val problems = if (teamId != null) knownTypes(types) else emptyList()
    private val choice = MutableStateFlow(initialChoice(types, mode, teamId, advancedArg))
    private var pickJob: Job? = null

    val state: StateFlow<FinderUi?> = combine(choice, owned, suggestions) { c, o, s -> Triple(c, o, s) }
        .mapLatest { (c, o, s) ->
            withContext(Dispatchers.Default) {
                val (mine, rest) = splitOwned(findByMatchup(data, roster, c.selected, c.mode, c.abilities, o, c.ownedFirst), c.ownedFirst)
                FinderUi(c, problems, mine, groupFinderRows(rest, c.mode), s)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The player's Pokémon: mode Resists, types filled from its own types at once, then its most-used moves' types once the
     * live sets arrive (Smogon moves are never mixed in: with no live data the types stay its own, and the line says so).
     */
    fun onPick(id: String) {
        val species = data.speciesById[id] ?: return
        pickJob?.cancel()
        choice.update { it.copy(mode = FinderMode.RESIST, selected = attackTypesFor(species, emptyList()), pick = FinderPick(id, PickBasis.LOADING)) }
        pickJob = viewModelScope.launch {
            val usage = runCatching { withTimeoutOrNull(MOVES_TIMEOUT_MS) { usageOf(id) } }.getOrNull()?.takeIf { it.live && it.moves.isNotEmpty() }
            choice.update { c ->
                if (c.pick?.speciesId != id) c
                else if (usage == null) c.copy(pick = FinderPick(id, PickBasis.TYPES_ONLY))
                else c.copy(selected = attackTypesFor(species, usage.moves.map { it.first }), pick = FinderPick(id, PickBasis.WITH_MOVES, usage.source))
            }
        }
    }

    fun onAdvanced(on: Boolean) = choice.update { it.copy(advanced = on) }

    /** Any edit by the player ends the move load, so late moves never overwrite their choice; a still-loading pick settles on its types. */
    private fun edit(change: (FinderChoice) -> FinderChoice) {
        pickJob?.cancel()
        choice.update { c -> change(c).let { n -> if (n.pick?.basis == PickBasis.LOADING) n.copy(pick = n.pick.copy(basis = PickBasis.TYPES_ONLY)) else n } }
    }

    fun onMode(m: FinderMode) = edit { it.copy(mode = m) }
    fun onOwnedFirst(on: Boolean) = choice.update { it.copy(ownedFirst = on) }
    fun onAbilities(on: Boolean) = choice.update { it.copy(abilities = on) }
    /** Selected types stay in the 18-type order, so the sentence and reasons read the same way every time. */
    fun onTypes(types: Set<String>) = edit { it.copy(selected = ALL_TYPES.filter { t -> t in types }, pick = null) }
    fun onToggle(type: String) = edit { c -> c.copy(selected = ALL_TYPES.filter { it in toggleType(c.selected.toSet(), type, FINDER_MAX_TYPES) }) }
}

/** H12, route MATCH_FINDER (types, mode, team); also the Dex "By matchup" chip. */
@Composable
fun MatchFinderScreen(data: GameData, types: List<String>, mode: String?, teamId: String?, advanced: String?, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: MatchFinderViewModel = viewModel(
        key = "matchfinder-${types.joinToString(",")}-$mode-$teamId-$advanced-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val doubles = container.preferences.format.map { it == BattleFormat.DOUBLES }
                val owned = combine(container.collection.state.map { it.ids }, container.teams.teams) { mine, t -> ownedIds(teamMemberKeys(data, t.teams), mine) }
                val suggestions = combine(doubles, container.meta.usage, container.meta.liveChanges) { d, _, _ -> d }
                    .map { d -> finderSuggestions(container.meta.topThreats(d, data, container.samples)) }
                    .distinctUntilChanged().flowOn(Dispatchers.Default)
                MatchFinderViewModel(data, owned, types, mode, teamId, advanced, suggestions) { id ->
                    val d = doubles.first()
                    container.meta.loadLiveSetsOf(d, listOf(id))
                    slotUsageOf(id, container.meta.liveNow(d), container.meta.usage.value, d, data)
                }
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    state?.let { MatchFinderContent(it, vm, data, onOpenPokemon) } ?: Column(
        Modifier.fillMaxSize().padding(horizontal = screenPadding(), vertical = Rhythm.block), verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(120.dp))
        repeat(4) { SkeletonBlock(Modifier.fillMaxWidth().height(Dense.spriteRowMin)) }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun MatchFinderContent(s: FinderUi, vm: MatchFinderViewModel, data: GameData, onOpenPokemon: (String) -> Unit) {
    val c = s.choice
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var modeSheet by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var speciesSheet by rememberSaveable { mutableStateOf(false) }

    HelpInTopBar(MatchFinderHelp)
    LazyColumn(
        Modifier.fillMaxSize(),
        // No top padding: sticky group headers pin at the very top, so no strip of rows shows above them.
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
    ) {
        item(key = "start") {
            val picked = c.pick?.let { data.speciesById[it.speciesId] }
            PixelCard(Modifier.padding(top = Rhythm.block, bottom = Rhythm.block)) {
                Text("Which Pokémon gives you trouble?", Modifier.semantics { heading() }, style = t.cardTitle)
                PickerField("Pokémon", picked?.let { displayName(it) } ?: "Choose a Pokémon", onClick = { speciesSheet = true })
                if (s.suggestions.ids.isNotEmpty()) {
                    Text("Today's top threats", style = t.label.forLabel("Today's top threats"), color = muted)
                    val names = s.suggestions.ids.mapNotNull { data.speciesById[it] }
                    // One row that scrolls sideways, so a big font never wraps a name mid-word; one face for all six.
                    LabelGroup(names.map { displayName(it) }) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            names.forEach { sp ->
                                PixelFilterChip(displayName(sp), c.pick?.speciesId == sp.id, { vm.onPick(sp.id) }, role = Role.RadioButton)
                            }
                        }
                    }
                }
                val pick = c.pick?.takeIf { picked != null }
                if (pick != null && picked != null) Text(pickLine(displayName(picked), pick.basis), style = t.body, color = muted)
                finderCreditLine(pick, s.suggestions)?.let { DataSourceLine(it, null, null) }
                if (c.selected.isNotEmpty() && !c.advanced) {
                    Text("Hits with", style = t.label.forLabel("Hits with"), color = muted)
                    LabelGroup(c.selected) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            c.selected.forEach { ty ->
                                PixelFilterChip(ty, true, { vm.onToggle(ty) }, Modifier.semantics { contentDescription = "$ty. Remove" }, leading = { PixelIcon(PixelIcons.cross, null) })
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = if (c.advanced) "Hide the type sentence" else "Pick types yourself") { vm.onAdvanced(!c.advanced) },
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (c.advanced) "Hide type picker" else "Pick types instead", style = t.body, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
                    PixelIcon(if (c.advanced) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
                }
            }
        }
        item(key = "ask") {
            PixelCard(Modifier.padding(bottom = Rhythm.block)) {
                if (c.advanced) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        // One word per item, so the sentence wraps like text around the two blanks.
                        FlowRow(
                            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf("Show", "Pokémon", "that").forEachIndexed { i, w ->
                                Text(
                                    w, if (i == 0) Modifier.semantics { contentDescription = "Show Pokémon that" } else Modifier.clearAndSetSemantics {},
                                    style = t.bodyLarge,
                                )
                            }
                            Blank(c.mode.phrase, "Show Pokémon that: ${c.mode.phrase}. Change") { modeSheet = true }
                            // "all of:" says a Pokémon must match every picked type.
                            if (c.selected.size > 1) listOf("all", "of:").forEach { w -> Text(w, Modifier.clearAndSetSemantics {}, style = t.bodyLarge) }
                            Blank(typesPhrase(c.selected), (if (c.selected.size > 1) "All of: " else "Types: ") + "${typesPhrase(c.selected)}. Change") { picker = true }
                        }
                    }
                }
                if (s.problems.isNotEmpty()) {
                    Text("Your team is weak to", Modifier.semantics { heading() }, style = t.label.forLabel("Your team is weak to"), color = muted)
                    LabelGroup(s.problems) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            s.problems.forEach { p -> PixelFilterChip(p, p in c.selected, { vm.onToggle(p) }, Modifier.semantics { contentDescription = "Team weak to $p" }) }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    LabelGroup(listOf("Owned first", "Count abilities")) {
                        PixelFilterChip("Owned first", c.ownedFirst, { vm.onOwnedFirst(!c.ownedFirst) }, leading = if (c.ownedFirst) ({ PixelIcon(PixelIcons.check, null) }) else null)
                        PixelFilterChip("Count abilities", c.abilities, { vm.onAbilities(!c.abilities) }, leading = if (c.abilities) ({ PixelIcon(PixelIcons.check, null) }) else null)
                    }
                }
            }
        }
        item(key = "summary") {
            when {
                c.selected.isEmpty() -> EmptyState(BittoPose.Thinking, "Nothing picked yet", "Pick a Pokémon above, or tap one of today's top threats.")
                s.count == 0 -> EmptyState(BittoPose.NoResults, "No matches", "No Pokémon fits all of these. Remove a type or try another word.")
                else -> Text("${s.count} Pokémon, best matches first", style = t.body, color = muted)
            }
        }
        if (s.owned.isNotEmpty()) {
            stickyHeader(key = "owned") {
                Text(
                    "From your teams", Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = Spacing.sm).semantics { heading() },
                    style = MaterialTheme.pokiType.cardTitle,
                )
            }
            items(s.owned, key = { "owned-${it.species.id}" }) { r -> FinderResultRow(r, c.mode, onOpenPokemon) }
        }
        s.groups.forEach { g ->
            stickyHeader(key = "group-${g.multiplier}") { GroupHeader(g) }
            items(g.rows, key = { it.species.id }) { r -> FinderResultRow(r, c.mode, onOpenPokemon) }
        }
    }

    if (modeSheet) ActionSheet(
        "Show Pokémon that…",
        FinderMode.entries.map { m ->
            val icon = when (m) { FinderMode.RESIST -> PixelIcons.shield; FinderMode.IMMUNE -> PixelIcons.immune; FinderMode.WEAK -> PixelIcons.warn }
            SheetAction(m.phrase.replaceFirstChar { it.uppercase() } + if (m == c.mode) " (now)" else "", icon, m.detail) { vm.onMode(m) }
        },
        onDismiss = { modeSheet = false },
    )
    if (picker) TypePickerSheet(c.selected.toSet(), FINDER_MAX_TYPES) { vm.onTypes(it); picker = false }
    if (speciesSheet) SpeciesPickerSheet(remember(data) { calcRoster(data) }, { vm.onPick(it); speciesSheet = false }, { speciesSheet = false })
}

/** One match: the Pokémon row, then the badge and why it matches. */
@Composable
private fun FinderResultRow(r: FinderRow, mode: FinderMode, onOpenPokemon: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    Column {
        PokemonListRow(r.species.num, displayName(r.species), r.species.types, r.species.spriteId, onClick = { onOpenPokemon(r.species.id) }, owned = r.owned)
        // Under the text column (the row's 32dp sprite + its 10dp gap), so it reads as part of the row.
        Row(
            Modifier.padding(start = Sprites.inline + 10.dp, bottom = Spacing.sm).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            MultiplierBadge(matchStrength(r, mode), small = true)
            Text(finderReason(r), Modifier.weight(1f), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelDivider()
    }
}

/** The line naming what the filled types came from; the source (when moves were used) sits under it. */
fun pickLine(name: String, basis: PickBasis): String = when (basis) {
    PickBasis.LOADING -> "Loading moves…"
    PickBasis.TYPES_ONLY -> "From $name's types (no move data yet)"
    PickBasis.WITH_MOVES -> "From $name's types and most-used moves"
}

/** A blank in the sentence: the current choice with a chevron; opens a sheet. Long choices wrap at spaces. */
@Composable
private fun Blank(text: String, spoken: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // A white dropdown (frame 121): raised fill, not the gold of a selection.
    PixelSurface(
        Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = spoken }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.raisedFill, contentColor = cs.onSurface, shadow = 2.dp, onClick = onClick, tileHeight = 48.dp,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** Sticky group heading: the badge, the word and how many. */
@Composable
private fun GroupHeader(g: FinderGroup) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = Spacing.sm).semantics(mergeDescendants = true) { heading() },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    MultiplierBadge(g.multiplier)
    Text(groupTitle(g.multiplier), style = MaterialTheme.pokiType.cardTitle)
    Text("${g.rows.size}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
