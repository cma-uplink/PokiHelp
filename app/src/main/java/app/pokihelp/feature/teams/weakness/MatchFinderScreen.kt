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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.toggleType
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val MatchFinderHelp = HelpTopic(
    "Counters by type",
    listOf(
        "Fill in the sentence: what the Pokémon should do, and up to four types. A Pokémon must match every type you pick.",
        "Owned first puts the Pokémon on your teams and in My Pokémon at the top. Count abilities also counts Levitate and the like.",
        "Each row says why, with its place in the usage. Tap one to open it; hold it to add it to a team.",
        "For who beats one Pokémon, use One Pokémon at the top.",
    ),
    "Show Pokémon that are immune to Ground: Flying types, plus Rotom-Wash with Levitate.",
)

/** The finder's choices; they survive process death. */
@Serializable
data class FinderChoice(val mode: FinderMode, val selected: List<String>, val abilities: Boolean = true, val ownedFirst: Boolean = true)

/** [problems]: the team's weak types, only when opened for a team. */
data class FinderUi(val choice: FinderChoice, val problems: List<String>, val rows: List<FinderRow>)

/**
 * Starting choice from the route. From a team, the open type (sent first) is the only pre-selected one: resisting all of a
 * team's weak types at once rarely fits anyone, and the button that opens this promises the open type.
 */
fun initialChoice(types: List<String>, mode: String?, teamId: String?): FinderChoice =
    FinderChoice(FinderMode.parse(mode), knownTypes(types).take(if (teamId != null) 1 else FINDER_MAX_TYPES))

@OptIn(ExperimentalCoroutinesApi::class)
class MatchFinderViewModel(
    private var data: GameData, owned: Flow<Set<String>>, types: List<String>, mode: String?, teamId: String?,
    /** Each species' place in the usage at hand. */
    ranks: Flow<Map<String, Int>> = flowOf(emptyMap()),
    private val saved: SavedStateHandle = SavedStateHandle(),
    /** The game data in use: with newer ones the choices stay and the list is worked out again. */
    games: Flow<GameData> = emptyFlow(),
    /** Where the heavy work runs; tests pass an inline dispatcher. */
    private val work: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val problems = if (teamId != null) knownTypes(types) else emptyList()
    private val choice = MutableStateFlow(
        saved.get<String>(FINDER_KEY)?.let { runCatching { Json.decodeFromString<FinderChoice>(it) }.getOrNull() }?.let { it.copy(selected = knownTypes(it.selected)) } ?: initialChoice(types, mode, teamId),
    )
    private val newest = MutableStateFlow(data)

    init {
        viewModelScope.launch { choice.collect { saved[FINDER_KEY] = Json.encodeToString(it) } }
        viewModelScope.launch {
            games.collect { d ->
                if (d === data) return@collect
                data = d
                newest.value = d
            }
        }
    }

    val state: StateFlow<FinderUi?> = combine(choice, newest, owned, ranks) { c, d, o, r ->
        suspend { FinderUi(c, problems, findByMatchup(d, Rosters.of(d).calc, c.selected, c.mode, c.abilities, o, c.ownedFirst, r)) }
    }
        .mapLatest { build -> withContext(work) { build() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onMode(m: FinderMode) = choice.update { it.copy(mode = m) }
    fun onOwnedFirst(on: Boolean) = choice.update { it.copy(ownedFirst = on) }
    fun onAbilities(on: Boolean) = choice.update { it.copy(abilities = on) }
    /** Selected types stay in the 18-type order, so the sentence and reasons read the same way every time. */
    fun onTypes(types: Set<String>) = choice.update { it.copy(selected = ALL_TYPES.filter { t -> t in types }) }
    fun onToggle(type: String) = choice.update { c -> c.copy(selected = ALL_TYPES.filter { it in toggleType(c.selected.toSet(), type, FINDER_MAX_TYPES) }) }
}

private const val FINDER_KEY = "finder-choice"

/** The Counters page's "By type" side, route MATCH_FINDER (types, mode, team). */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun MatchFinderScreen(data: GameData, types: List<String>, mode: String?, teamId: String?, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: MatchFinderViewModel = viewModel(
        key = "matchfinder-${types.joinToString(",")}-$mode-$teamId",
        factory = viewModelFactory {
            initializer {
                // Not keyed by the data version: every flow reads the newest game data.
                val games = container.repository.data.filterNotNull()
                val doubles = container.preferences.format.map { it == BattleFormat.DOUBLES }
                val owned = combine(container.collection.state.map { it.ids }, container.teams.teams, games) { mine, t, g -> ownedIds(teamMemberKeys(g, t.teams), mine) }
                val ranks = doubles.flatMapLatest { container.meta.shownUsage(it) }.map { u -> u.format?.pokemon.orEmpty().associate { it.id to it.rank } }
                    .distinctUntilChanged().flowOn(Dispatchers.Default)
                MatchFinderViewModel(data, owned, types, mode, teamId, ranks, createSavedStateHandle(), games)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    state?.let { s ->
        MatchFinderContent(s, FinderActions(vm::onMode, vm::onTypes, vm::onToggle, vm::onOwnedFirst, vm::onAbilities), onOpenPokemon)
    } ?: SkeletonPage(Modifier.padding(horizontal = screenPadding(), vertical = Rhythm.block), rows = 4)
}

/** What the page can ask for. */
internal class FinderActions(
    val mode: (FinderMode) -> Unit, val types: (Set<String>) -> Unit, val toggle: (String) -> Unit, val ownedFirst: (Boolean) -> Unit, val abilities: (Boolean) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchFinderContent(s: FinderUi, actions: FinderActions, onOpen: (String) -> Unit) {
    val c = s.choice
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var modes by rememberSaveable { mutableStateOf(false) }
    var typePicker by rememberSaveable { mutableStateOf(false) }
    HelpInTopBar(MatchFinderHelp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg)) {
        item(key = "ask") {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("Show Pokémon that", style = t.cardTitle)
                    Blank(c.mode.phrase, "Show Pokémon that: ${c.mode.phrase}. Change") { modes = true }
                    Blank(typesPhrase(c.selected), (if (c.selected.size > 1) "All of: " else "Types: ") + "${typesPhrase(c.selected)}. Change") { typePicker = true }
                }
                if (s.problems.isNotEmpty()) LabelGroup(s.problems) {
                    CompactFilterRow(
                        "Your team is weak to",
                        s.problems.map { p -> FilterOption(p, p in c.selected, { actions.toggle(p) }, spoken = "Team weak to $p") }, single = false,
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
            if (c.selected.isEmpty()) EmptyState(BittoPose.Thinking, "Nothing picked yet", "Pick a type above.")
            else EmptyState(BittoPose.NoResults, "No Pokémon match", "Try fewer types")
        }
        items(s.rows, key = { it.species.id }) { r -> FinderResultRow(r, finderWhy(r, c.mode), s.rows.last() !== r) { onOpen(r.species.id) } }
    }

    if (modes) PickerDialog("Show Pokémon that", { modes = false }) {
        ChoiceLines(FinderMode.entries.map { it.phrase }, c.mode.ordinal) { actions.mode(FinderMode.entries[it]); modes = false }
    }
    if (typePicker) TypePickerSheet(c.selected.toSet(), FINDER_MAX_TYPES) { actions.types(it); typePicker = false }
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
                contentDescription = listOfNotNull(name, r.species.types.joinToString(" and "), finderReason(r), if (r.owned) "owned" else "not owned", r.rank?.let { "rank $it" }).joinToString(", ")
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
