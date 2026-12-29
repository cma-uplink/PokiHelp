package app.pokihelp.feature.teams.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.HISTORY_NAMED_MAX
import app.pokihelp.core.data.HistoryState
import app.pokihelp.core.data.NameResult
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.diffReasons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The team as the editor has it: an unsaved copy first, then the stored one; null when deleted. */
fun currentTeam(teamId: String, s: TeamsState, pending: Map<String, Team>): Team? = s.teams.firstOrNull { it.id == teamId }?.let { pending[teamId] ?: it }

/** [versions] newest first; [changes] by version id against the version before it (empty for the oldest), and [lines] the same in one line ([versionText]). */
data class HistoryUi(
    val current: Team?,
    val teamsError: Boolean,
    val versions: List<TeamVersion>,
    val changes: Map<String, List<String>>,
    val historyError: Boolean,
    val lines: Map<String, String> = emptyMap(),
) {
    /** The newest version, while it is the team as it stands now: its row says "Now" and has nothing to compare or restore. */
    val nowId: String? get() = versions.firstOrNull()?.takeIf { v -> current != null && sameTeam(v.team, current) }?.id
}

/** The same content, whatever the id and the folder: a restore keeps the team's own. */
internal fun sameTeam(a: Team, b: Team): Boolean = a.copy(id = b.id, folder = b.folder) == b

/** What the History says after an action; with [undo] it offers to put that team back over [restored]. */
data class HistoryMessage(val text: String, val undo: Team? = null, val restored: Team? = null)

fun buildHistoryUi(data: GameData, teamId: String, s: TeamsState, pending: Map<String, Team>, h: HistoryState): HistoryUi {
    val diffs = h.versions.mapIndexed { i, v -> v to h.versions.getOrNull(i - 1)?.let { diffTeams(it.team, v.team, data) } }
    return HistoryUi(
        currentTeam(teamId, s, pending), s.error, h.versions.asReversed(), diffs.associate { (v, d) -> v.id to d?.let(::summaryLines).orEmpty() }, h.error,
        diffs.associate { (v, d) -> v.id to versionText(d, v.kind) },
    )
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

    private val _messages = Channel<HistoryMessage>(Channel.BUFFERED)
    val messages: Flow<HistoryMessage> = _messages.receiveAsFlow()

    /** [timeLabel] is the version's time, for the message. */
    fun restore(version: TeamVersion, timeLabel: String) {
        viewModelScope.launch {
            val now = state.value?.current ?: return@launch
            if (sameTeam(version.team, now)) return@launch say("This version is the same as the team now.")
            // Both steps or neither: the history must not say "restored" for a team that was left as it was.
            val restored = withContext(NonCancellable) { history.restore(now, version)?.also(apply) }
            if (restored == null) say("Couldn't restore: the history couldn't be saved. Your team was not changed.")
            else _messages.send(HistoryMessage("Restored the version from $timeLabel.", undo = now, restored = restored))
        }
    }

    private suspend fun say(text: String) = _messages.send(HistoryMessage(text))

    /** Undo of a restore: puts the team before it back, only while the team is still the [HistoryMessage.restored] one, so a newer edit is never lost. */
    fun undoRestore(m: HistoryMessage) {
        val before = m.undo ?: return
        viewModelScope.launch {
            val now = state.value?.current ?: return@launch
            if (m.restored == null || !sameTeam(m.restored, now)) return@launch say("Your team changed since, so nothing was undone. The version before is in History.")
            val back = withContext(NonCancellable) { history.restore(now, TeamVersion("undo", 0, before))?.also(apply) }
            if (back == null) say("Couldn't undo: the history couldn't be saved. Your team was not changed.")
        }
    }

    fun rename(teamId: String, version: TeamVersion, label: String) {
        viewModelScope.launch {
            when (history.rename(teamId, version.id, label)) {
                NameResult.FULL -> say("$HISTORY_NAMED_MAX versions already have a name. Remove a name first.")
                NameResult.FAILED -> say("Couldn't save the name. Try again.")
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

    private val scored: StateFlow<Result<ScoreChange>?> = combine(state, brains) { s, brain -> (s as? DiffUi.Ready)?.let { Triple(it.a.slots, it.b.slots, brain) } }
        .distinctUntilChanged()
        .mapLatest { t ->
            t?.let { (x, y, brain) ->
                withContext(work) {
                    try {
                        val before = brain.score(x)
                        ensureActive()
                        val after = brain.score(y)
                        Result.success(ScoreChange(before, after, diffReasons(before, after)))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
            }
        }
        .catch { emit(Result.failure(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Score 61 → 68" and why; null until computed, and stays null when the brain fails (the diff still shows). */
    val score: StateFlow<ScoreChange?> = scored.map { it?.getOrNull() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The brain failed, so there is no [score] to wait for. */
    val scoreFailed: StateFlow<Boolean> = scored.map { it?.isFailure == true }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}
