package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.speed.speedVerdict
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

const val THREAT_NOTE = "The threat is built to hit hard: a nature and 32 SP for its better attacking stat, 32 Speed SP, 2 HP SP, no item, " +
    "and the strongest move it learns against each member. Abilities other than Intimidate are not modelled."

const val SPEED_NOTE = "Speed counts a Choice Scarf; priority moves, Trick Room and Tailwind are not counted."

data class CounterUiState(val threat: Species?, val teams: List<Team>, val team: Team?, val rows: List<CounterRow>, val roster: List<Species>)

/** The chosen team (or the first), the threat if the data has it, and the counter rows. */
fun buildCounterState(data: GameData, threatId: String?, teams: List<Team>, teamId: String?, doubles: Boolean, roster: List<Species>): CounterUiState {
    val threat = threatId?.let(data.speciesById::get)
    val team = teams.firstOrNull { it.id == teamId } ?: teams.firstOrNull()
    val rows = if (threat != null && team != null) findCounters(data, team.slots, threat, doubles) else emptyList()
    return CounterUiState(threat, teams, team, rows, roster)
}

/**
 * "OHKO", or "7.8% 2HKO · likely KO in 3 uses": [ko] is the first use with any KO chance, [uses] the first with at least 50%
 * (what the verdict counts), so the second part shows only when they differ.
 */
fun koWords(ko: KoResult?, uses: Int?): String {
    if (ko == null) return "No KO in $MAX_HITS uses"
    val likely = when (uses) {
        ko.hits -> null
        null -> "no likely KO in $MAX_HITS uses"
        else -> "likely KO in $uses uses" // uses > ko.hits ≥ 1 here, so always plural
    }
    return listOfNotNull(badgeText(ko), likely).joinToString(" · ")
}

/** "Triple Axel: 270.3–318.4% · OHKO". */
fun dealtLine(h: Hit?): String =
    if (h == null) "No damaging move it can use" else "${h.move.name}: ${formatRange(h.damage.minPercent, h.damage.maxPercent)} · ${koWords(h.ko, h.uses)}"

/** "Takes 60.1–71.2% from Dragon Claw · 2HKO". */
fun takenLine(h: Hit?): String =
    if (h == null) "Takes no damage" else "Takes ${formatRange(h.damage.minPercent, h.damage.maxPercent)} from ${h.move.name} · ${koWords(h.ko, h.uses)}"

interface CounterActions {
    fun onThreat(id: String) {}
    fun onTeam(id: String) {}
}

/** Many damage calcs per change, so the state is built on a background thread; a newer choice replaces an older result. */
@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModel(
    private val data: GameData, teams: Flow<TeamsState>, format: Flow<BattleFormat>, threat: String?, team: String?,
) : ViewModel(), CounterActions {
    private val roster by lazy { attackerRoster(data, calcRoster(data)) } // first read inside the Default block below, off the main thread
    private val choice = MutableStateFlow(threat to team)
    val state: StateFlow<CounterUiState?> = combine(choice, teams, format.catch { emit(BattleFormat.DOUBLES) }) { c, t, f -> Triple(c, t.teams, f) }
        .mapLatest { (c, t, f) -> withContext(Dispatchers.Default) { buildCounterState(data, c.first, t, c.second, f == BattleFormat.DOUBLES, roster) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun onThreat(id: String) { choice.value = id to choice.value.second }
    override fun onTeam(id: String) { choice.value = choice.value.first to id }
}

@Composable
fun CounterScreen(data: GameData, threat: String?, team: String?, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val vm: CounterViewModel = viewModel(
        key = "counters-$threat-$team-${data.dataVersion}",
        factory = viewModelFactory { initializer { CounterViewModel(data, container.teams.teams, container.preferences.format, threat, team) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonBlock(modifier.fillMaxWidth().padding(screenPadding()).height(240.dp)) else CounterContent(s, vm, modifier, onOpenTeams = onOpenTeams)
}

@Composable
fun CounterContent(state: CounterUiState, actions: CounterActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false, onOpenTeams: () -> Unit = {}) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    val t = state.threat
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SectionCard("Threat", icon = VoxelIcons.shield) {
            if (t == null) PixelButton("Pick a threat", { picker = true }, Modifier.fillMaxWidth())
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SpriteSlot(t.spriteId, t.types.first(), 48.dp, contentDescription = null)
                Text(breakAfterHyphen(t.name), Modifier.weight(1f).realName(t.name), style = MaterialTheme.typography.titleMedium)
                PixelButton("Change", { picker = true }, style = PixelButtonStyle.Secondary)
            }
            Text(THREAT_NOTE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.") {
                PixelButton("Create a team", onOpenTeams, icon = PixelIcons.plus)
            }
        } else {
            TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
            if (t != null && state.rows.isEmpty()) Text("This team has no Pokémon yet.", style = MaterialTheme.typography.bodyMedium)
            state.rows.forEach { CounterRowCard(it) }
            if (state.rows.isNotEmpty()) Text(SPEED_NOTE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (picker) SpeciesPickerSheet(state.roster, { actions.onThreat(it); picker = false }, { picker = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterRowCard(r: CounterRow) {
    val (icon, tone) = when (r.matchup) {
        Matchup.WINS -> PixelIcons.check to StatusTone.GOOD
        Matchup.SPEED_TIE -> PixelIcons.compare to StatusTone.WARN
        Matchup.LOSES -> PixelIcons.cross to StatusTone.BAD
    }
    PixelCard(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), 48.dp, contentDescription = null)
            FlowRow(
                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(breakAfterHyphen(r.species.name), Modifier.realName(r.species.name), style = MaterialTheme.typography.titleMedium)
                StatusTag(r.matchup.label, icon, tone)
            }
        }
        Text(dealtLine(r.dealt), style = MaterialTheme.typography.bodyMedium)
        Text(takenLine(r.taken), style = MaterialTheme.typography.bodyMedium)
        Text("${speedVerdict(r.order)}: ${r.speed} vs ${r.threatSpeed} Speed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
