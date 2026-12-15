package app.pokihelp.feature.meta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.SAVE_FAILED_MESSAGE
import app.pokihelp.feature.teams.newTeamName
import app.pokihelp.feature.teams.weakness.applyFix
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Usage, Movers and Teams tabs. [format] is null when the file has no numbers for the app's format. */
data class MetaState(
    val doubles: Boolean, val file: UsageFile?, val format: UsageFormat?, val rows: List<UsageRow>, val movers: MoverSections,
    val tournaments: TournamentFile?, val regulationNote: String?,
)

/** The Watchlist tab. */
sealed interface WatchUi {
    data object Loading : WatchUi
    data object NoTeams : WatchUi
    data object NoUsage : WatchUi
    data class Problem(val title: String, val body: String) : WatchUi
    /** [newIds]: rows that arrived with a newer usage file since this team's list was last shown. */
    data class Ready(val team: Team, val rows: List<WatchRow>, val newIds: Set<String>) : WatchUi
}

/** The open Fixes sheet: [groups] null while the brain works. */
data class FixesUi(val row: WatchRow, val teamId: String, val groups: List<FixGroup>?)

/** A snackbar line; [openTeamId] adds an "Open" action. */
data class MetaMessage(val text: String, val openTeamId: String? = null)

const val COPIED = "Copied to My teams"

/** Spec 8.2 snackbar words for Check now. */
fun checkMessage(r: UpdateResult): String = when (r) {
    UpdateResult.UPDATED -> "Updated meta data"
    UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT -> "Meta data is up to date"
    UpdateResult.FAILED -> "Couldn't check. Try again later."
}

fun buildMetaState(data: GameData, usage: UsageFile?, tournaments: TournamentFile?, doubles: Boolean): MetaState {
    val format = if (doubles) usage?.doubles else usage?.singles
    val rows = format?.let { usageRows(it, data) }.orEmpty()
    return MetaState(doubles, usage, format, rows, moverSections(rows), tournaments, format?.let { regulationNote(it, data.regulation) })
}

/** Adds a copy of a tournament team at the top of My teams; false when nothing was saved. */
suspend fun copyTournamentTeam(save: suspend ((List<Team>) -> List<Team>) -> Boolean, data: GameData, t: Tournament, team: TourTeam, id: String): Boolean =
    try { save { listOf(copiedTeam(t, team, data, id)) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }

/** The Meta tab. Everything heavy (rows, duels, the brain) runs on Dispatchers.Default; a newer input cancels an older run. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaViewModel(
    private val data: GameData,
    usage: Flow<UsageFile?>,
    tournaments: Flow<TournamentFile?>,
    format: Flow<BattleFormat>,
    teams: Flow<TeamsState>,
    pending: Flow<Map<String, Team>>,
    private val brains: Flow<TeamBrain>,
    private val check: suspend (force: Boolean) -> UpdateResult,
    private val save: suspend ((List<Team>) -> List<Team>) -> Boolean,
    private val applyEdit: (Team) -> Unit,
    private val seen: suspend (String) -> WatchSeen?,
    private val markSeen: suspend (String, WatchSeen) -> Unit,
    private val newId: () -> String,
) : ViewModel() {
    private val doubles = format.catch { emit(BattleFormat.DOUBLES) }.map { it == BattleFormat.DOUBLES }.distinctUntilChanged()

    val state: StateFlow<MetaState?> = combine(usage, tournaments, doubles) { u, t, d -> Triple(u, t, d) }
        .mapLatest { (u, t, d) -> withContext(Dispatchers.Default) { buildMetaState(data, u, t, d) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The newest copy of every team: the saver's unsaved copy when there is one (as the editor loads it). */
    private val allTeams: Flow<TeamsState> = combine(teams, pending) { s, p -> s.copy(teams = s.teams.map { p[it.id] ?: it }) }

    private val _teamId = MutableStateFlow<String?>(null)
    val teamList: StateFlow<List<Team>> = allTeams.map { it.teams }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val teamId: StateFlow<String?> = _teamId.asStateFlow()

    // New marks are worked out once per team and usage version, then kept while the screen lives (the store then says "seen").
    private val newMarks = HashMap<String, Set<String>>()

    /** Only collected by the Watchlist tab, so the duels run (and the list counts as seen) only when it is shown. */
    val watch: StateFlow<WatchUi> = combine(allTeams, _teamId, usage, doubles) { t, id, u, d -> WatchInput(t, id, u, d) }
        .mapLatest { input -> watchOf(input) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WatchUi.Loading)

    private data class WatchInput(val teams: TeamsState, val teamId: String?, val usage: UsageFile?, val doubles: Boolean)

    private suspend fun watchOf(i: WatchInput): WatchUi {
        if (i.teams.error) return WatchUi.Problem("Couldn't read your teams", "Try again in a moment.")
        val team = i.teams.teams.firstOrNull { it.id == i.teamId } ?: i.teams.teams.firstOrNull() ?: return WatchUi.NoTeams
        val format = (if (i.doubles) i.usage?.doubles else i.usage?.singles) ?: return WatchUi.NoUsage
        if (team.slots.none { it.speciesId != null }) return WatchUi.Ready(team, emptyList(), emptySet())
        val rows = try {
            withContext(Dispatchers.Default) { watchlistFor(format, data, team.slots, i.doubles) { ensureActive() } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return WatchUi.Problem("Watchlist unavailable", "Something in the data couldn't be worked out. Try another team.")
        }
        val version = i.usage!!.version
        val key = "${team.id}@$version@${i.doubles}"
        val marks = newMarks.getOrPut(key) {
            val before = seen(team.id)
            newRowIds(rows, version, before?.version, before?.ids.orEmpty()).also { markSeen(team.id, WatchSeen(version, rows.mapTo(HashSet()) { it.candidate.id })) }
        }
        return WatchUi.Ready(team, rows, marks.intersect(rows.mapTo(HashSet()) { it.candidate.id }))
    }

    fun onTeam(id: String) { _teamId.value = id }

    private val _messages = MutableSharedFlow<MetaMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MetaMessage> = _messages

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    /** Check now: both files, ignoring the 6 h wait; one tap at a time. */
    fun onCheck() {
        if (_checking.value) return
        _checking.value = true
        viewModelScope.launch {
            val r = try { check(true) } catch (e: CancellationException) { throw e } catch (e: Exception) { UpdateResult.FAILED }
            _checking.value = false
            _messages.tryEmit(MetaMessage(checkMessage(r)))
        }
    }

    /** One-tap copy of a tournament team into My teams ("Copied to My teams", Open). */
    fun onCopy(t: Tournament, team: TourTeam) {
        val id = newId()
        viewModelScope.launch {
            _messages.tryEmit(if (copyTournamentTeam(save, data, t, team, id)) MetaMessage(COPIED, id) else MetaMessage(SAVE_FAILED_MESSAGE))
        }
    }

    private val _fixes = MutableStateFlow<FixesUi?>(null)
    val fixes: StateFlow<FixesUi?> = _fixes.asStateFlow()

    fun onFixes(row: WatchRow, team: Team) {
        _fixes.value = FixesUi(row, team.id, null)
        viewModelScope.launch {
            val groups = try {
                val brain = brains.first()
                withContext(Dispatchers.Default) { watchFixes(brain, data, team.slots, row.candidate.threat) { ensureActive() } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList() // a brain failure shows the counter finder only
            }
            _fixes.value = _fixes.value?.takeIf { it.row == row && it.teamId == team.id }?.copy(groups = groups) ?: return@launch
        }
    }

    fun onCloseFixes() { _fixes.value = null }

    /** "Make a team" when there is none: an empty team at the top of My teams, then [onCreated] opens it. */
    fun onNewTeam(onCreated: (String) -> Unit) {
        val id = newId()
        viewModelScope.launch {
            val ok = try { save { listOf(Team(id, newTeamName(it.map(Team::name)))) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            if (ok) onCreated(id) else _messages.tryEmit(MetaMessage(SAVE_FAILED_MESSAGE))
        }
    }

    /** Applies [fix] to the newest copy of the team through the edit bus; a fix that no longer fits does nothing. */
    fun onApply(fix: Fix) {
        val open = _fixes.value ?: return
        viewModelScope.launch {
            val team = allTeams.first().teams.firstOrNull { it.id == open.teamId } ?: return@launch
            val done = applyFix(data, team, fix)
            if (done == null) { _messages.tryEmit(MetaMessage("That fix no longer fits the team.")); return@launch }
            applyEdit(done.team)
            _fixes.value = null
            _messages.tryEmit(MetaMessage(done.message))
        }
    }
}
