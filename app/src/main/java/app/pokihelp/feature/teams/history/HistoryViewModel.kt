package app.pokihelp.feature.teams.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.HistoryState
import app.pokihelp.core.data.NameResult
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.HISTORY_NAMED_MAX
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.diffReasons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The team as the editor has it: an unsaved copy first, then the stored one; null when deleted. */
fun currentTeam(teamId: String, s: TeamsState, pending: Map<String, Team>): Team? = s.teams.firstOrNull { it.id == teamId }?.let { pending[teamId] ?: it }

/** [versions] newest first; [changes] by version id against the version before it (empty for the oldest). */
data class HistoryUi(
    val current: Team?,
    val teamsError: Boolean,
    val versions: List<TeamVersion>,
    val changes: Map<String, List<String>>,
    val historyError: Boolean,
)

fun buildHistoryUi(data: GameData, teamId: String, s: TeamsState, pending: Map<String, Team>, h: HistoryState): HistoryUi {
    val changes = h.versions.mapIndexed { i, v -> v.id to (h.versions.getOrNull(i - 1)?.let { summaryLines(diffTeams(it.team, v.team, data)) } ?: emptyList()) }.toMap()
    return HistoryUi(currentTeam(teamId, s, pending), s.error, h.versions.asReversed(), changes, h.error)
}

class HistoryViewModel(
    data: GameData,
    teamId: String,
    teams: Flow<TeamsState>,
    pending: Flow<Map<String, Team>>,
    private val history: TeamHistoryStore,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    private val apply: (Team) -> Unit, // TeamEditBus.apply: saved, and applied by an open editor
) : ViewModel() {
    val state: StateFlow<HistoryUi?> = combine(teams, pending, history.versions(teamId)) { s, p, h -> buildHistoryUi(data, teamId, s, p, h) }
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** [timeLabel] is the version's time, for the message. */
    fun restore(version: TeamVersion, timeLabel: String) {
        viewModelScope.launch {
            val now = state.value?.current ?: return@launch
            if (version.team.copy(id = now.id, folder = now.folder) == now) return@launch _messages.send("This version is the same as the team now.")
            // Both steps or neither: the history must not say "restored" for a team that was left as it was.
            val restored = withContext(NonCancellable) { history.restore(now, version)?.also(apply) }
            if (restored == null) _messages.send("Couldn't restore: the history couldn't be saved. Your team was not changed.")
            else _messages.send("Restored the version from $timeLabel.")
        }
    }

    fun rename(teamId: String, version: TeamVersion, label: String) {
        viewModelScope.launch {
            when (history.rename(teamId, version.id, label)) {
                NameResult.FULL -> _messages.send("$HISTORY_NAMED_MAX versions already have a name. Remove a name first.")
                NameResult.FAILED -> _messages.send("Couldn't save the name. Try again.")
                NameResult.SAVED -> {}
            }
        }
    }
}

sealed interface DiffUi {
    data object TeamMissing : DiffUi
    data object TeamsUnreadable : DiffUi
    data object VersionMissing : DiffUi
    /** [toAt] null means "Now". */
    data class Ready(val fromAt: Long, val toAt: Long?, val a: Team, val b: Team, val diff: TeamDiff) : DiffUi
}

data class ScoreChange(val before: TeamScore, val after: TeamScore, val reasons: List<Reason>)

/** [a] and [b] are version ids; [b] may be "now". */
fun buildDiffUi(data: GameData, teamId: String, a: String, b: String, s: TeamsState, pending: Map<String, Team>, h: HistoryState): DiffUi {
    val now = currentTeam(teamId, s, pending) ?: return if (s.error) DiffUi.TeamsUnreadable else DiffUi.TeamMissing
    val from = h.versions.firstOrNull { it.id == a } ?: return DiffUi.VersionMissing
    val to = if (b == "now") null else h.versions.firstOrNull { it.id == b } ?: return DiffUi.VersionMissing
    val bt = to?.team ?: now
    return DiffUi.Ready(from.at, to?.at, from.team, bt, diffTeams(from.team, bt, data))
}

@OptIn(ExperimentalCoroutinesApi::class)
class TeamDiffViewModel(
    data: GameData, teamId: String, a: String, b: String,
    teams: Flow<TeamsState>, pending: Flow<Map<String, Team>>, history: TeamHistoryStore, brains: Flow<TeamBrain>,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    val state: StateFlow<DiffUi?> = combine(teams, pending, history.versions(teamId)) { s, p, h -> buildDiffUi(data, teamId, a, b, s, p, h) }
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Score 61 → 68" and why; null until computed, and stays null when the brain fails (the diff still shows). */
    val score: StateFlow<ScoreChange?> = combine(state, brains) { s, brain -> (s as? DiffUi.Ready)?.let { Triple(it.a.slots, it.b.slots, brain) } }
        .distinctUntilChanged()
        .mapLatest { t ->
            t?.let { (x, y, brain) ->
                withContext(work) {
                    val before = brain.score(x)
                    ensureActive()
                    val after = brain.score(y)
                    ScoreChange(before, after, diffReasons(before, after))
                }
            }
        }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
