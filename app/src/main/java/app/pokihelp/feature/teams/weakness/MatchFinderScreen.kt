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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** The finder's choices. */
data class FinderChoice(val mode: FinderMode, val selected: List<String>, val abilities: Boolean = true, val sort: FinderSort = FinderSort.OWNED)

/** [problems]: the team's weak types, only when opened for a team. */
data class FinderUi(val choice: FinderChoice, val problems: List<String>, val rows: List<FinderRow>)

/**
 * Starting choice from the route. From a team, the open type (sent first) is the only pre-selected one: resisting all of a
 * team's weak types at once rarely fits anyone, and the button that opens this promises the open type.
 */
fun initialChoice(types: List<String>, mode: String?, teamId: String?): FinderChoice {
    val known = knownTypes(types)
    return FinderChoice(FinderMode.parse(mode), if (teamId != null) known.take(1) else known)
}

@OptIn(ExperimentalCoroutinesApi::class)
class MatchFinderViewModel(private val data: GameData, owned: Flow<Set<String>>, types: List<String>, mode: String?, teamId: String?) : ViewModel() {
    private val roster by lazy { calcRoster(data) } // first read on Default below
    private val problems = if (teamId != null) knownTypes(types) else emptyList()
    private val choice = MutableStateFlow(initialChoice(types, mode, teamId))

    val state: StateFlow<FinderUi?> = combine(choice, owned) { c, o -> c to o }
        .mapLatest { (c, o) -> withContext(Dispatchers.Default) { FinderUi(c, problems, findByMatchup(data, roster, c.selected, c.mode, c.abilities, o, c.sort)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onMode(m: FinderMode) = choice.update { it.copy(mode = m) }
    fun onSort(s: FinderSort) = choice.update { it.copy(sort = s) }
    fun onAbilities(on: Boolean) = choice.update { it.copy(abilities = on) }
    /** Selected types stay in the 18-type order, so the multiplier line reads the same way every time. */
    fun onToggle(type: String) = choice.update { c ->
        val next = if (type in c.selected) c.selected - type else c.selected + type
        c.copy(selected = ALL_TYPES.filter { it in next })
    }
}

/** H12, route MATCH_FINDER; also the Dex "By matchup" chip. */
@Composable
fun MatchFinderScreen(data: GameData, types: List<String>, mode: String?, teamId: String?, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: MatchFinderViewModel = viewModel(
        key = "matchfinder-${types.joinToString(",")}-$mode-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                MatchFinderViewModel(data, container.collection.state.map { it.ids }, types, mode, teamId)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    state?.let { MatchFinderContent(it, vm, onOpenPokemon) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchFinderContent(s: FinderUi, vm: MatchFinderViewModel, onOpenPokemon: (String) -> Unit) {
    val c = s.choice
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable
    fun Chips(types: List<String>, what: String) = FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) { types.forEach { t -> PixelFilterChip(t, t in c.selected, { vm.onToggle(t) }, Modifier.semantics { contentDescription = "$what $t" }) } }
    @Composable
    fun Label(text: String) = PixelText(text, Modifier.semantics { heading() }, color = muted, maxLines = Int.MAX_VALUE)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        item(key = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(FinderMode.entries.map { it.label }, c.mode.ordinal, { vm.onMode(FinderMode.entries[it]) }, Modifier.fillMaxWidth())
                if (s.problems.isNotEmpty()) { Label("Your team's problems"); Chips(s.problems, "Team problem") }
                Label("All types")
                Chips(ALL_TYPES, "Type")
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).toggleable(c.abilities, role = Role.Switch, onValueChange = vm::onAbilities),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Count abilities", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                    PixelSwitch(c.abilities, null)
                }
                Label("Sort")
                SegmentedControl(FinderSort.entries.map { it.label }, c.sort.ordinal, { vm.onSort(FinderSort.entries[it]) }, Modifier.fillMaxWidth(),
                    contentDescriptions = listOf("Owned first", "By number", "By base stat total"))
                when {
                    c.selected.isEmpty() -> Text("Pick one or more types.", style = MaterialTheme.pokiType.body, color = muted)
                    s.rows.isEmpty() -> EmptyState(BittoPose.NoResults, "No matches", "No Pokémon fits all of these. Remove a type.")
                    else -> Text("${s.rows.size} Pokémon", style = MaterialTheme.pokiType.body, color = muted)
                }
            }
        }
        items(s.rows, key = { it.species.id }) { r ->
            Column {
                PokemonListRow(r.species.num, r.species.name, r.species.types, r.species.spriteId, onClick = { onOpenPokemon(r.species.id) }, owned = r.owned)
                // Under the text column (40dp sprite + 10dp gap), so it reads as part of the row.
                Text(finderLine(r, c.mode), Modifier.padding(start = 50.dp, bottom = Spacing.xs), style = MaterialTheme.pokiType.body, color = muted)
                DashedDivider()
            }
        }
    }
}
