package app.pokihelp.feature.teams.weakness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ChoiceLines
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpritePick
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.SpriteStrip
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.toggleType
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.teams.slotUsageOf
import app.pokihelp.ui.LocalAppContainer
import java.util.Collections
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How long a pick waits for its live moves before settling on its types. */
const val MOVES_TIMEOUT_MS = 6_000L

val MatchFinderHelp = HelpTopic(
    "Matchup finder",
    listOf(
        "Pick the Pokémon that gives you trouble, or tap one of today's top threats. The list has who resists what it hits with, who hits it for ×4, and who OHKOs it with its most used set before it falls itself.",
        "Or fill in the sentence: what the Pokémon should do, and up to four types. A Pokémon must match every type you pick.",
        "Owned first puts the Pokémon on your teams and in My Pokémon at the top. Count abilities also counts Levitate and the like.",
        "Each row says why, with its place in the usage. Tap one to compare the pair; hold it to add it to a team.",
    ),
    "Show Pokémon that are immune to Ground: Flying types, plus Rotom-Wash with Levitate.",
)

/** The finder's choices; they survive process death. */
@Serializable
data class FinderChoice(
    val mode: FinderMode, val selected: List<String>, val abilities: Boolean = true, val ownedFirst: Boolean = true,
    val pick: FinderPick? = null, val advanced: Boolean = false,
)

/** [problems]: the team's weak types, only when opened for a team. */
data class FinderUi(
    val choice: FinderChoice, val problems: List<String>, val rows: List<FinderRow>,
    val suggestions: FinderSuggestions = FinderSuggestions(emptyList(), "", false),
) {
    /** The sentence is in use, so the Pokémon and today's threats step back. */
    val byTypes: Boolean get() = choice.pick == null && (choice.selected.isNotEmpty() || choice.advanced)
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
    private var data: GameData, owned: Flow<Set<String>>, types: List<String>, mode: String?, teamId: String?, advancedArg: String? = null,
    suggestions: Flow<FinderSuggestions> = flowOf(FinderSuggestions(emptyList(), "", false)),
    /** The Pokémon's usage from the live ladder (asking for its sets first), else Smogon; null with none. */
    private val usageOf: suspend (String) -> SlotUsage? = { null },
    /** Each species' place in the usage at hand. */
    ranks: Flow<Map<String, Int>> = flowOf(emptyMap()),
    /** The sets the knock-outs are worked out with, and whether it is Doubles. */
    sets: Flow<Pair<BestUsage, Boolean>?> = flowOf(null),
    private val saved: SavedStateHandle = SavedStateHandle(),
    /** The game data in use: with newer ones the choices stay and the list is worked out again. */
    games: Flow<GameData> = emptyFlow(),
    /** Where the heavy work runs; tests pass an inline dispatcher. */
    private val work: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val problems = if (teamId != null) knownTypes(types) else emptyList()
    private val choice = MutableStateFlow(
        saved.get<String>(FINDER_KEY)?.let { runCatching { Json.decodeFromString<FinderChoice>(it) }.getOrNull() }?.let { known(it, data) } ?: initialChoice(types, mode, teamId, advancedArg),
    )
    private val newest = MutableStateFlow(data)
    private var pickJob: Job? = null

    init {
        choice.value.pick?.takeIf { it.basis == PickBasis.LOADING }?.let { onPick(it.speciesId) }
        viewModelScope.launch { choice.collect { saved[FINDER_KEY] = Json.encodeToString(it) } }
        viewModelScope.launch {
            games.collect { d ->
                if (d === data) return@collect
                data = d
                choice.update { known(it, d) }
                newest.value = d
            }
        }
    }

    /** The knock-outs of the last few Pokémon asked about, so going back to one is at once. */
    private val seen: MutableMap<List<Any>, FoeFacts> = Collections.synchronizedMap(object : LinkedHashMap<List<Any>, FoeFacts>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any>, FoeFacts>?) = size > 8
    })

    /** What the calc adds for the picked Pokémon: the list shows at once without it, and another pick stops a run. */
    private val facts: Flow<Pair<String?, FoeFacts>> = combine(choice.map { it.pick?.speciesId }.distinctUntilChanged(), newest, sets) { id, d, s -> Triple(id, d, s) }
        .transformLatest { (id, d, s) ->
            val foe = id?.let(d.speciesById::get)
            emit(id to FoeFacts())
            if (foe == null || s == null) return@transformLatest
            val (best, doubles) = s
            val main = mainAttackType(d, foe, best)
            val set = foeSet(d, foe, best)
            val key = listOf(set, doubles, best, System.identityHashCode(d))
            val job = currentCoroutineContext()
            seen[key]?.let { emit(id to it); return@transformLatest }
            emit(id to FoeFacts(main))
            emit(id to FoeFacts(main, knockOuts(d, set, best, doubles) { job.ensureActive() }).also { seen[key] = it })
        }
        .catch { emit(null to FoeFacts()) } // the calc never breaks the list
        .flowOn(work)

    val state: StateFlow<FinderUi?> = combine(combine(choice, newest, facts, ::Triple), owned, suggestions, ranks) { (c, d, f), o, s, r ->
        suspend { finderUi(d, Rosters.of(d).calc, c, problems, o, s, r, if (f.first == c.pick?.speciesId) f.second else FoeFacts()) }
    }
        .mapLatest { build -> withContext(work) { build() } }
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

    /** Any edit by the player ends the move load, so late moves never overwrite their choice; a still-loading pick settles on its types. */
    private fun edit(change: (FinderChoice) -> FinderChoice) {
        pickJob?.cancel()
        choice.update { c -> change(c).let { n -> if (n.pick?.basis == PickBasis.LOADING) n.copy(pick = n.pick.copy(basis = PickBasis.TYPES_ONLY)) else n } }
    }

    /** The sentence and the Pokémon are two ways to ask: using one empties the other. */
    fun onMode(m: FinderMode) = edit { if (it.pick == null) it.copy(mode = m) else it.copy(mode = m, selected = emptyList(), pick = null, advanced = true) }
    fun onOwnedFirst(on: Boolean) = choice.update { it.copy(ownedFirst = on) }
    fun onAbilities(on: Boolean) = choice.update { it.copy(abilities = on) }
    /**
     * The type picker's answer. Selected types stay in the 18-type order, so the sentence and reasons read the same way every time.
     * Closing it, or Done with what was there, changes nothing: beside a picked Pokémon the blank is empty, so an empty answer keeps the pick.
     */
    fun onTypes(types: Set<String>) {
        if (types == choice.value.sentenceTypes.toSet()) return
        edit { it.copy(selected = ALL_TYPES.filter { t -> t in types }, pick = null) }
    }
    fun onToggle(type: String) = edit { c -> c.copy(selected = ALL_TYPES.filter { it in toggleType(c.selected.toSet(), type, FINDER_MAX_TYPES) }) }
}

private const val FINDER_KEY = "finder-choice"

/** [c] without a picked Pokémon or types [data] does not have. */
private fun known(c: FinderChoice, data: GameData): FinderChoice =
    if (c.pick != null && c.pick.speciesId !in data.speciesById) c.copy(pick = null, selected = emptyList()) else c.copy(selected = knownTypes(c.selected))

/** The types in the sentence's blank: none while a Pokémon is picked. */
internal val FinderChoice.sentenceTypes: List<String> get() = if (pick == null) selected else emptyList()

/** What the finder shows for [c]: answers to the picked Pokémon ([facts]: what the calc knows about it), or who fits the sentence. */
internal fun finderUi(
    data: GameData, roster: List<Species>, c: FinderChoice, problems: List<String>, owned: Set<String>, suggestions: FinderSuggestions, ranks: Map<String, Int>,
    facts: FoeFacts = FoeFacts(),
): FinderUi {
    val foe = c.pick?.let { data.speciesById[it.speciesId] }
    val rows = if (foe != null) answersTo(data, roster, foe, c.selected, c.abilities, owned, c.ownedFirst, ranks, facts)
    else findByMatchup(data, roster, c.selected, c.mode, c.abilities, owned, c.ownedFirst, ranks)
    return FinderUi(c, problems, rows, suggestions)
}

/** H12, route MATCH_FINDER (types, mode, team); also the Dex "By matchup" chip. [onCompare]: the row and the picked Pokémon side by side. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun MatchFinderScreen(
    data: GameData, types: List<String>, mode: String?, teamId: String?, advanced: String?, onOpenPokemon: (String) -> Unit, onCompare: (String, String) -> Unit = { a, _ -> onOpenPokemon(a) },
) {
    val container = LocalAppContainer.current
    val vm: MatchFinderViewModel = viewModel(
        key = "matchfinder-${types.joinToString(",")}-$mode-$teamId-$advanced",
        factory = viewModelFactory {
            initializer {
                // Not keyed by the data version: every flow reads the newest game data.
                val games = container.repository.data.filterNotNull()
                val doubles = container.preferences.format.map { it == BattleFormat.DOUBLES }
                val owned = combine(container.collection.state.map { it.ids }, container.teams.teams, games) { mine, t, g -> ownedIds(teamMemberKeys(g, t.teams), mine) }
                val suggestions = combine(doubles, games, container.meta.usage, container.meta.liveChanges) { d, g, _, _ -> d to g }
                    .map { (d, g) -> finderSuggestions(container.meta.topThreats(d, g, container.samples)) }
                    .distinctUntilChanged().flowOn(Dispatchers.Default)
                val ranks = doubles.flatMapLatest { container.meta.shownUsage(it) }.map { u -> u.format?.pokemon.orEmpty().associate { it.id to it.rank } }
                    .distinctUntilChanged().flowOn(Dispatchers.Default)
                MatchFinderViewModel(data, owned, types, mode, teamId, advanced, suggestions, { id ->
                    val d = doubles.first()
                    container.meta.loadLiveSetsOf(d, listOf(id))
                    slotUsageOf(id, container.meta.liveNow(d), container.meta.usage.value, d, container.repository.data.value ?: data)
                }, ranks, combine(games.flatMapLatest { container.meta.bestUsageFlow(it) }, doubles) { b, d -> b.of(d) to d }, createSavedStateHandle(), games)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    state?.let { s ->
        MatchFinderContent(s, data, FinderActions(vm::onPick, vm::onMode, vm::onTypes, vm::onToggle, vm::onOwnedFirst, vm::onAbilities)) { id ->
            s.choice.pick?.let { onCompare(id, it.speciesId) } ?: onOpenPokemon(id)
        }
    } ?: SkeletonPage(Modifier.padding(horizontal = screenPadding(), vertical = Rhythm.block), rows = 4)
}

/** What the page can ask for. */
internal class FinderActions(
    val pick: (String) -> Unit, val mode: (FinderMode) -> Unit, val types: (Set<String>) -> Unit, val toggle: (String) -> Unit, val ownedFirst: (Boolean) -> Unit, val abilities: (Boolean) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchFinderContent(s: FinderUi, data: GameData, actions: FinderActions, onOpen: (String) -> Unit) {
    val c = s.choice
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var modes by rememberSaveable { mutableStateOf(false) }
    var typePicker by rememberSaveable { mutableStateOf(false) }
    var speciesSheet by rememberSaveable { mutableStateOf(false) }
    val picked = c.pick?.let { data.speciesById[it.speciesId] }

    HelpInTopBar(MatchFinderHelp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg)) {
        item(key = "ask") {
            Column {
                Text("Which Pokémon gives you trouble?", Modifier.padding(vertical = Spacing.sm).semantics { heading() }, style = t.title)
                SelectRow(
                    "Pokémon", picked?.let { displayName(it) } ?: "Choose a Pokémon", { speciesSheet = true }, labelShown = false, empty = picked == null, leadingWidth = 32.dp,
                    leading = picked?.let { p -> { SpriteSlot(p.spriteId, p.types.first(), 32.dp, contentDescription = null) } },
                )
                val threats = s.suggestions.ids.mapNotNull { data.speciesById[it] }
                if (!s.byTypes && threats.isNotEmpty()) {
                    SectionLabel("Today’s top threats", Modifier.padding(top = Spacing.sm))
                    SpriteStrip(threats.map { SpritePick(it.spriteId, it.types.first(), displayName(it), it.id == picked?.id) }, Modifier.padding(bottom = Spacing.xs)) { actions.pick(threats[it].id) }
                }
                // The blanks under it are 40 high in 48dp targets, so 4 of the space around them is theirs.
                Row(Modifier.fillMaxWidth().padding(top = Spacing.xs).heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    PixelDivider(Modifier.weight(1f))
                    Text("or by type", style = t.caption, color = soft)
                    PixelDivider(Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("Show Pokémon that", style = t.cardTitle)
                    val mode = if (picked == null) c.mode else FinderMode.RESIST
                    val shown = c.sentenceTypes
                    Blank(mode.phrase, "Show Pokémon that: ${mode.phrase}. Change") { modes = true }
                    Blank(typesPhrase(shown), (if (shown.size > 1) "All of: " else "Types: ") + "${typesPhrase(shown)}. Change") { typePicker = true }
                }
                if (s.problems.isNotEmpty()) LabelGroup(s.problems) {
                    CompactFilterRow(
                        "Your team is weak to",
                        s.problems.map { p -> FilterOption(p, picked == null && p in c.selected, { actions.toggle(p) }, spoken = "Team weak to $p") }, single = false,
                    )
                }
                PixelDivider(Modifier.padding(top = Spacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    SmallSwitch("Owned first", c.ownedFirst, actions.ownedFirst, Modifier.weight(1f))
                    SmallSwitch("Count abilities", c.abilities, actions.abilities, Modifier.weight(1f))
                }
                PixelDivider()
            }
        }
        if (s.rows.isEmpty()) item(key = "none") {
            if (c.selected.isEmpty()) EmptyState(BittoPose.Thinking, "Nothing picked yet", "Pick a Pokémon above, or tap one of today's top threats.")
            else EmptyState(BittoPose.NoResults, "No Pokémon match", if (picked == null) "Try fewer types" else "Take away one of the types it hits with")
        }
        items(s.rows, key = { it.species.id }) { r -> FinderResultRow(r, if (picked != null) answerWhy(r, picked.types) else finderWhy(r, c.mode), s.rows.last() !== r) { onOpen(r.species.id) } }
        if (picked != null && c.selected.isNotEmpty()) item(key = "hits") {
            Column(Modifier.padding(top = Spacing.md)) {
                // The types the list was made from: each can be taken away.
                LabelGroup(c.selected) {
                    CompactFilterRow("Hits with", c.selected.map { ty -> FilterOption(ty, true, { actions.toggle(ty) }, spoken = "$ty. Remove") }, single = false)
                }
                Text(pickLine(displayName(picked), c.pick.basis), style = t.body, color = soft)
            }
        }
        finderCreditLine(c.pick?.takeIf { picked != null }, s.suggestions)?.let { item(key = "source") { DataSourceLine(it, null, null, modifier = Modifier.padding(top = Spacing.sm)) } }
    }

    if (modes) PickerDialog("Show Pokémon that", { modes = false }) {
        ChoiceLines(FinderMode.entries.map { it.phrase }, (if (picked == null) c.mode else FinderMode.RESIST).ordinal) { actions.mode(FinderMode.entries[it]); modes = false }
    }
    if (typePicker) TypePickerSheet(c.sentenceTypes.toSet(), FINDER_MAX_TYPES) { actions.types(it); typePicker = false }
    if (speciesSheet) SpeciesPickerSheet(remember(data) { calcRoster(data) }, { actions.pick(it); speciesSheet = false }, { speciesSheet = false })
}

/** One match: sprite, name and types, why in one line, its place in the usage. */
@Composable
private fun FinderResultRow(r: FinderRow, why: String, divider: Boolean, onOpen: () -> Unit) = Column {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = displayName(r.species)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 51.dp).pixelClickable(role = Role.Button, onClick = onOpen).peekOnRow(r.species.spriteId)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(name, r.species.types.joinToString(" and "), if (r.hitsBack != null || r.knocksOut != null) why else finderReason(r), if (r.owned) "owned" else "not owned", r.rank?.let { "rank $it" }).joinToString(", ")
            }.padding(top = 5.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                r.species.types.forEach { TypeIcon(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(why, Modifier.weight(1f, fill = false), style = t.caption, color = soft, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
                if (!r.owned) MiniTag("Not owned", dense = true)
            }
        }
        r.rank?.let { Text("#$it", style = t.caption, color = soft, maxLines = 1, softWrap = false) }
        PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
    if (divider) PixelDivider()
}

/** The line naming what the filled types came from. */
fun pickLine(name: String, basis: PickBasis): String = when (basis) {
    PickBasis.LOADING -> "Loading moves…"
    PickBasis.TYPES_ONLY -> "From $name's types (no move data yet)"
    PickBasis.WITH_MOVES -> "From $name's types and most-used moves"
}

/** A blank in the sentence: the current choice with an arrow, 40dp in a 48dp target. */
@Composable
private fun Blank(text: String, spoken: String, onClick: () -> Unit) = PixelSurface(
    Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
    contentColor = MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised, onClick = onClick, role = Role.Button, tileHeight = 40.dp,
) {
    Row(Modifier.align(Alignment.Center).padding(horizontal = 10.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelText(text, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.label)
        PixelGlyph(Glyphs.chevronDown)
    }
}

/** A switch in half a line. */
@Composable
private fun SmallSwitch(label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) = Row(
    modifier.heightIn(min = 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    PixelSwitch(on, null)
}
