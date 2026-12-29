package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.ResultKind
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.SAVE_FAILED_MESSAGE
import app.pokihelp.feature.teams.newTeamName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import app.pokihelp.feature.datastatus.LiveRetry
import app.pokihelp.feature.datastatus.liveRetryNote
import app.pokihelp.feature.datastatus.liveRetryResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The Usage tab's live ladder ranks ([updated] "2026-12-22", the day the site built them). */
data class LiveUsage(val format: UsageFormat, val rows: List<UsageRow>, val updated: String)

/** The Movers tab's live ladder moves since [since] (a snapshot day), for live data built on [updated]. */
data class LiveMoverState(val since: String, val updated: String, val sections: MoverSections)

/**
 * The Usage, Movers and Teams tabs. [format] is null when the file has no numbers for the app's format. [live]: the Usage
 * tab lists live ladder ranks instead of [rows]; Movers and the Watchlist keep the Smogon file, which has the shares and sets.
 */
data class MetaState(
    val doubles: Boolean, val file: UsageFile?, val format: UsageFormat?, val rows: List<UsageRow>, val movers: MoverSections,
    val tournaments: TournamentFile?, val regulationNote: String?, val live: LiveUsage? = null,
    /** Live movers once the phone has a snapshot 7 days old; the Movers tab shows them instead of [movers], never both. */
    val liveMovers: LiveMoverState? = null,
) {
    /** The Teams tab's tournaments: Limitless lists Doubles events only, so Singles has none rather than Doubles teams. */
    val events: List<Tournament> get() = if (doubles) tournaments?.tournaments.orEmpty() else emptyList()
    /** The day the Usage list was built: the live ranks' or the file's. */
    val day: String? get() = live?.updated ?: file?.generatedAt
}

/** The Watchlist tab. */
sealed interface WatchUi {
    data object Loading : WatchUi
    data object NoTeams : WatchUi
    data object NoUsage : WatchUi
    data class Problem(val title: String, val body: String) : WatchUi
    /**
     * [newIds]: rows that arrived with a newer usage file since this team's list was last shown. [best]: the usage the rows
     * come from, for the source line; [trends]: its live movers (ladder places), empty for Smogon or without 7 days of history.
     */
    data class Ready(val team: Team, val rows: List<WatchRow>, val newIds: Set<String>, val best: BestUsage? = null, val trends: List<MoverRow> = emptyList()) : WatchUi
}

/**
 * The live-ranks notice's Retry for [doubles]: [running] while it sends; [gate] null before it is read (Retry stays on); [result]
 * the line after a try. [allowed] is the only state that sends.
 */
data class FallbackRetry(val doubles: Boolean = true, val running: Boolean = false, val gate: LiveRetry? = null, val result: String? = null) {
    val allowed: Boolean get() = !running && (gate == null || gate == LiveRetry.Allowed)
    /** The line under the notice: how the last try ended, else why Retry is off; null when it may send. */
    val note: String? get() = result ?: gate?.let(::liveRetryNote)
}

/**
 * The open Fix sheet: [options] null while the first ones are worked out; [searching] while the best single change is still looked for.
 * [ended]: that longer search is over. [late] is that change when it came while options were on screen: it waits for a tap, so no row moves under a finger.
 */
data class FixesUi(val row: WatchRow, val teamId: String, val options: List<FixOption>?, val searching: Boolean = false, val late: FixOption? = null, val ended: Boolean = false)

/**
 * A snackbar line. [openTeamId] adds an "Open" action, [undo] an "Undo" that puts the changed slot back. [kind] carries the outcome for the
 * result blip; null leaves it to the wording (PixelSnackbarHost).
 */
data class MetaMessage(val text: String, val openTeamId: String? = null, val kind: ResultKind? = null, val undo: FixUndo? = null)

const val FIX_STALE = "That fix no longer fits the team."
const val UNDO_STALE = "The team changed since, so this can no longer be undone."
const val COPIED_MESSAGE = "Copied"
const val UNUSABLE_MESSAGE = "This team uses something this app's data doesn't have yet, so it can't be copied."

/** How long a cold start may show the skeleton before "no data" counts as a real failure (the bundled files load in well under it). */
const val LOAD_GRACE_MS = 3_000L

/**
 * Spec 8.2 snackbar words for Check now. [r] is the monthly files' result. Under [live] ranks it never says "up to date" for
 * them: they are asked for again, but load at most once a day, so the check may not have changed them.
 */
fun checkMessage(r: UpdateResult, live: Boolean = false): String = when (r) {
    UpdateResult.FAILED -> "Couldn't check. Try again later."
    UpdateResult.UPDATED -> if (live) "Updated the monthly files. Live ranks refresh once a day." else "Updated meta data"
    UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT -> if (live) "Monthly files are up to date. Live ranks refresh once a day." else "Meta data is up to date"
}

/**
 * How a pull to refresh ended. [day]: the shown list's new day, null when it did not change. [files]: the monthly files' result.
 * [gate]: what the live ranks' limits said before the try, [live]: how that try went (null: not made), [after]: the limits once it ended.
 */
fun refreshMessage(day: String?, files: UpdateResult, gate: LiveRetry?, live: Boolean?, after: LiveRetry?): MetaMessage = when {
    day != null -> MetaMessage("Loaded ${dateText(day)}", kind = ResultKind.Success)
    files == UpdateResult.FAILED -> MetaMessage(checkMessage(files), kind = ResultKind.Failure)
    live == false -> MetaMessage(liveRetryResult(ok = false, fetchedNow = false, gateAfter = after ?: LiveRetry.Allowed), kind = ResultKind.Failure)
    gate is LiveRetry.BackingOff -> MetaMessage(liveRetryNote(gate)!!, kind = ResultKind.Neutral)
    files == UpdateResult.UPDATED -> MetaMessage(checkMessage(files, live = true), kind = ResultKind.Neutral)
    else -> MetaMessage("Already the newest", kind = ResultKind.Neutral)
}

/** How long a refresh waits for the new list to be on the page before it says how it ended. */
private const val REFRESH_SETTLE_MS = 1_000L

/**
 * [shown]: MetaRepository.shownUsage for [doubles]; only live data changes anything, as the Usage tab's [MetaState.live].
 * [movers]: MetaRepository.liveMovers, shown as [MetaState.liveMovers] while live ranks are shown.
 */
fun buildMetaState(data: GameData, usage: UsageFile?, tournaments: TournamentFile?, doubles: Boolean, shown: ShownUsage? = null, movers: LiveMovers? = null): MetaState {
    val format = if (doubles) usage?.doubles else usage?.singles
    val rows = format?.let { usageRows(it, data, smogonArrows(it)) }.orEmpty()
    val smogonMovers = format?.let { moverSections(rows, it) } ?: MoverSections(emptyList(), emptyList(), emptyList())
    // Rank arrows on live rows only once a snapshot 7 days old exists (the live movers' base); until then none, never "NEW" on all.
    val live = shown?.takeIf { it.live }?.format?.let { f ->
        LiveUsage(f, usageRows(f, data, liveArrows(f.pokemon.associate { it.id to it.rank }, movers?.base)), shown.updated.orEmpty())
    }
    val liveMovers = movers?.takeIf { live != null }?.let { LiveMoverState(it.since, it.updated, liveMoverSections(it, data)) }
    return MetaState(doubles, usage, format, rows, smogonMovers, tournaments, format?.let { regulationNote(it, data.regulation) }, live, liveMovers)
}

enum class CopyResult { COPIED, NOT_SAVED, UNUSABLE }

/** Adds a whole copy of a tournament team at the top of My teams; an unusable team is never saved, not even in part. */
suspend fun copyTournamentTeam(save: suspend ((List<Team>) -> List<Team>) -> Boolean, data: GameData, t: Tournament, team: TourTeam, id: String): CopyResult {
    val copy = copiedTeam(t, team, data, id) ?: return CopyResult.UNUSABLE
    val ok = try { save { listOf(copy) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
    return if (ok) CopyResult.COPIED else CopyResult.NOT_SAVED
}

/**
 * The "New on list" version: the Smogon file's own (yyyyMMddN), or the live site's build day in the same shape. Each source
 * keeps its own record ([seenKey]), so a live version is only ever compared with an older live one.
 */
fun watchVersion(best: BestUsage, fileVersion: Long?): Long =
    if (best.live) best.updated.orEmpty().filter(Char::isDigit).take(8).toLongOrNull()?.times(10) ?: 0L else fileVersion ?: 0L

/**
 * The "New on list" store key: per team, per format and per source, so Singles and Doubles never overwrite each other, and a
 * cold start's Smogon list then the live one never marks their differences as new. The Smogon key keeps its old shape.
 */
fun seenKey(teamId: String, doubles: Boolean, live: Boolean = false): String = (if (doubles) "doubles_" else "singles_") + (if (live) "live_" else "") + teamId

/** Spec 6.11 step 5 for one team and format: the rows a newer file added since the last look, then this look is stored. */
suspend fun newMarksFor(
    rows: List<WatchRow>, version: Long, key: String, seen: suspend (String) -> WatchSeen?, markSeen: suspend (String, WatchSeen) -> Unit,
): Set<String> {
    val before = seen(key)
    return newRowIds(rows, version, before?.version, before?.ids.orEmpty()).also { markSeen(key, WatchSeen(version, rows.mapTo(HashSet()) { it.candidate.id })) }
}

/**
 * Team writes from the meta screens (copy a tournament team, make a team): one at a time. A tap while a write is in flight
 * does nothing, and [writing] disables the buttons, so a double tap never saves two teams. Runs in [scope] (a view model's),
 * so leaving the screen does not cancel a write halfway.
 */
class TeamWriter(
    private val scope: CoroutineScope, private val data: GameData, private val save: suspend ((List<Team>) -> List<Team>) -> Boolean,
    private val newId: () -> String, private val say: (MetaMessage) -> Unit,
) {
    private val _writing = MutableStateFlow(false)
    val writing: StateFlow<Boolean> = _writing.asStateFlow()

    private fun write(block: suspend () -> Unit) {
        if (!_writing.compareAndSet(false, true)) return
        scope.launch { try { block() } finally { _writing.value = false } }
    }

    fun copy(t: Tournament, team: TourTeam) = write {
        val id = newId()
        say(
            when (copyTournamentTeam(save, data, t, team, id)) {
                CopyResult.COPIED -> MetaMessage(COPIED_MESSAGE, id, ResultKind.Success)
                CopyResult.NOT_SAVED -> MetaMessage(SAVE_FAILED_MESSAGE, kind = ResultKind.Failure)
                CopyResult.UNUSABLE -> MetaMessage(UNUSABLE_MESSAGE, kind = ResultKind.Failure)
            },
        )
    }

    /** An empty team at the top of My teams, then [onCreated] opens it. */
    fun newTeam(onCreated: (String) -> Unit) = write {
        val id = newId()
        val ok = try { save { listOf(Team(id, newTeamName(it.map(Team::name)))) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
        if (ok) onCreated(id) else say(MetaMessage(SAVE_FAILED_MESSAGE, kind = ResultKind.Failure))
    }
}

/** The Meta tab. Everything heavy (rows, duels, the brain) runs on Dispatchers.Default; a newer input cancels an older run. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaViewModel(
    private val data: GameData,
    usage: Flow<UsageFile?>,
    tournaments: Flow<TournamentFile?>,
    format: Flow<BattleFormat>,
    teams: Flow<TeamsState>,
    pending: Flow<Map<String, Team>>,
    /** BrainHub.brains for a team id: the team's own "Don't suggest" entries hold in its fixes. */
    private val brains: (teamId: String) -> Flow<TeamBrain>,
    private val check: suspend (force: Boolean) -> UpdateResult,
    private val save: suspend ((List<Team>) -> List<Team>) -> Boolean,
    private val applyEdit: (Team) -> Unit,
    private val seen: suspend (String) -> WatchSeen?,
    private val markSeen: suspend (String, WatchSeen) -> Unit,
    newId: () -> String,
    loadGraceMs: Long = LOAD_GRACE_MS,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** MetaRepository.shownUsage: what the Usage tab lists (live ladder ranks when usable). */
    private val shown: (doubles: Boolean) -> Flow<ShownUsage?> = { flowOf(null) },
    /** MetaRepository.refreshLive: Check now asks for live ranks again too (BattleDataSource's once-a-day limit still applies). */
    private val refreshLive: suspend (doubles: Boolean) -> Boolean = { false },
    /** MetaRepository.liveMovers: rank changes from the phone's own snapshots, once one is 7 days old (local files only). */
    private val liveMovers: suspend (doubles: Boolean) -> LiveMovers? = { null },
    /** The Watchlist's usage (MetaRepository.bestUsage: live sets when usable); null reads [usage], the Smogon file. */
    private val watchUsage: ((doubles: Boolean) -> Flow<BestUsage?>)? = null,
    /** Wave 3 item 11: what Data status's Retry would do now for a format ([liveRetry] over the live cache and back-off; files only). */
    private val liveGate: suspend (doubles: Boolean) -> LiveRetry = { LiveRetry.Allowed },
    /** The notice's Retry: MetaRepository.refreshLive never forced, so the day cache and back-off apply, as on Data status. */
    private val retryLive: suspend (doubles: Boolean) -> Boolean = { false },
    /** Whether live ranks for a format were fetched in the last minute (the "Fetched just now" line). */
    private val fetchedJustNow: suspend (doubles: Boolean) -> Boolean = { false },
) : ViewModel() {
    // False for the first moments of a cold start: no file yet then means "still loading", not "couldn't load".
    private val settled = flow { emit(false); delay(loadGraceMs); emit(true) }
    private val doubles = format.catch { emit(BattleFormat.DOUBLES) }.map { it == BattleFormat.DOUBLES }.distinctUntilChanged()
    // Paired with its format, so a toggle never shows the other format's live list for a frame.
    private val shownNow = doubles.flatMapLatest { d -> shown(d).catch { emit(null) }.map { d to it } }

    val state: StateFlow<MetaState?> = combine(usage, tournaments, shownNow, settled) { u, t, (d, sh), ok -> if (u == null && t == null && sh?.live != true && !ok) null else MetaInputs(u, t, d, sh) }
        .mapLatest { it?.let { i -> val m = moversFor(i.doubles); withContext(work) { buildMetaState(data, i.usage, i.tournaments, i.doubles, i.shown, m) } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class MetaInputs(val usage: UsageFile?, val tournaments: TournamentFile?, val doubles: Boolean, val shown: ShownUsage?)

    private suspend fun moversFor(doubles: Boolean): LiveMovers? = try { liveMovers(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    /** The newest copy of every team: the saver's unsaved copy when there is one (as the editor loads it). */
    private val allTeams: Flow<TeamsState> = combine(teams, pending) { s, p -> s.copy(teams = s.teams.map { p[it.id] ?: it }) }

    private val _teamId = MutableStateFlow<String?>(null)
    val teamList: StateFlow<List<Team>> = allTeams.map { it.teams }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val teamId: StateFlow<String?> = _teamId.asStateFlow()

    // New marks are worked out once per team and usage version, then kept while the screen lives (the store then says "seen").
    private val newMarks = HashMap<String, Set<String>>()

    /** Only collected by the Watchlist tab, so the duels run (and the list counts as seen) only when it is shown. */
    private val watchBest: Flow<Pair<Boolean, BestUsage?>> = doubles.flatMapLatest { d -> (watchUsage?.invoke(d) ?: usage.map { it?.asBest(d) }).catch { emit(null) }.map { d to it } }

    val watch: StateFlow<WatchUi> = combine(allTeams, _teamId, watchBest, usage, settled) { t, id, (d, u), file, ok -> if (u == null && !ok) null else WatchInput(t, id, u, d, file?.version) }
        .mapLatest { input -> input?.let { watchOf(it) } ?: WatchUi.Loading }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WatchUi.Loading)

    private data class WatchInput(val teams: TeamsState, val teamId: String?, val usage: BestUsage?, val doubles: Boolean, val fileVersion: Long?)

    private suspend fun watchOf(i: WatchInput): WatchUi {
        if (i.teams.error) return WatchUi.Problem("Couldn't read your teams", "Try again in a moment.")
        val team = i.teams.teams.firstOrNull { it.id == i.teamId } ?: i.teams.teams.firstOrNull() ?: return WatchUi.NoTeams
        val best = i.usage
        val format = best?.format ?: return WatchUi.NoUsage
        // Live risers only from live history: without a 7-day snapshot a live list is the top 12, never Smogon's movers.
        val movers = if (best.live) moversFor(i.doubles)?.rows.orEmpty() else null
        if (team.slots.none { it.speciesId != null }) return WatchUi.Ready(team, emptyList(), emptySet(), best, movers.orEmpty())
        val rows = try {
            withContext(work) { watchlistFor(format, data, team.slots, i.doubles, { ensureActive() }, movers) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return WatchUi.Problem("Watchlist unavailable", "Something in the data couldn't be worked out. Try another team.")
        }
        val version = watchVersion(best, i.fileVersion)
        val key = "${team.id}@$version@${i.doubles}@${best.live}"
        val marks = newMarks.getOrPut(key) { newMarksFor(rows, version, seenKey(team.id, i.doubles, best.live), seen, markSeen) }
        return WatchUi.Ready(team, rows, marks.intersect(rows.mapTo(HashSet()) { it.candidate.id }), best, movers.orEmpty())
    }

    fun onTeam(id: String) { _teamId.value = id }

    private val _fallbackRetry = MutableStateFlow(FallbackRetry())
    /** The live-ranks notice's Retry (wave 3 item 11): the same gate and words as Data status, one tap at a time. */
    val fallbackRetry: StateFlow<FallbackRetry> = _fallbackRetry.asStateFlow()

    private suspend fun gateFor(doubles: Boolean): LiveRetry? = try { liveGate(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    /** Reads the gate for [doubles] again (files only): the notice calls it when it shows. A result line already shown stays. */
    fun readFallbackGate(doubles: Boolean) {
        viewModelScope.launch {
            val g = gateFor(doubles)
            _fallbackRetry.update { r -> if (r.running) r else FallbackRetry(doubles, gate = g, result = r.result.takeIf { r.doubles == doubles }) }
        }
    }

    /** Retry on the notice: sends only when the gate allows it (a held-back tap sends nothing), never forced. */
    fun onFallbackRetry(doubles: Boolean) {
        if (_fallbackRetry.value.running) return
        _fallbackRetry.value = FallbackRetry(doubles, running = true, gate = _fallbackRetry.value.gate)
        viewModelScope.launch {
            val g = gateFor(doubles)
            if (g != LiveRetry.Allowed) { _fallbackRetry.value = FallbackRetry(doubles, gate = g, result = g?.let(::liveRetryNote)); return@launch }
            val ok = try { retryLive(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            val fresh = ok && try { fetchedJustNow(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            val after = gateFor(doubles) ?: LiveRetry.Allowed
            _fallbackRetry.value = FallbackRetry(doubles, gate = after, result = liveRetryResult(ok, fresh, after))
        }
    }

    private val _messages = MutableSharedFlow<MetaMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MetaMessage> = _messages

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    /** Check now: both files, ignoring the 6 h wait, and the live ranks (even when not shown, so a failed first try can recover); one tap at a time. */
    fun onCheck() {
        if (_checking.value) return
        _checking.value = true
        val live = state.value?.live != null
        val shownDoubles = state.value?.doubles
        viewModelScope.launch {
            val r = try { check(true) } catch (e: CancellationException) { throw e } catch (e: Exception) { UpdateResult.FAILED }
            val gotLive = try { refreshLive(shownDoubles ?: doubles.first()) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            _checking.value = false
            _messages.tryEmit(MetaMessage(checkMessage(r, live || gotLive), kind = if (r == UpdateResult.FAILED) ResultKind.Failure else ResultKind.Neutral))
        }
    }

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Pull to refresh (Z9): the monthly files, and the live ranks only when their limits allow it (once a day, the back-off), never forced. */
    fun onRefresh() {
        if (_refreshing.value || _checking.value) return
        _refreshing.value = true
        viewModelScope.launch {
            val d = state.value?.doubles ?: doubles.first()
            val before = state.value?.day
            val files = try { check(true) } catch (e: CancellationException) { throw e } catch (e: Exception) { UpdateResult.FAILED }
            val gate = gateFor(d)
            val live = if (gate != LiveRetry.Allowed) null else try { retryLive(d) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            // The list is built off the main thread: the words wait for it, not the other way round.
            if (files == UpdateResult.UPDATED || live == true) withTimeoutOrNull(REFRESH_SETTLE_MS) { state.first { it?.day != before } }
            val day = state.value?.takeIf { it.doubles == d }?.day?.takeIf { it != before }
            _refreshing.value = false
            _messages.tryEmit(refreshMessage(day, files, gate, live, if (live == false) gateFor(d) else null))
        }
    }

    private val writer = TeamWriter(viewModelScope, data, save, newId) { _messages.tryEmit(it) }
    /** True while a copy or a new team is being saved: the buttons are disabled meanwhile. */
    val writing: StateFlow<Boolean> = writer.writing

    /** One-tap copy of a tournament team into My teams ("Copied", Open). */
    fun onCopy(t: Tournament, team: TourTeam) = writer.copy(t, team)

    private val _fixes = MutableStateFlow<FixesUi?>(null)
    val fixes: StateFlow<FixesUi?> = _fixes.asStateFlow()

    /**
     * Opens the Fix sheet for [row]: the options against the types that hurt first, then the one change that beats the foe outright,
     * whose search takes longer ([bestFix]). With options already on screen it waits as [FixesUi.late] until [onShowLate].
     */
    fun onFixes(row: WatchRow, team: Team) {
        fixJob?.cancel()
        _fixes.value = FixesUi(row, team.id, null, searching = true)
        fixJob = viewModelScope.launch {
            fun show(options: List<FixOption>, searching: Boolean, late: FixOption? = null) =
                _fixes.update { f -> f?.takeIf { it.row == row && it.teamId == team.id }?.copy(options = options, searching = searching, late = late, ended = !searching) ?: f }
            val brain = tryOrNull { brains(team.id).first() }
            val first = brain?.let { b -> tryOrNull { withContext(work) { fixOptions(b, data, team, row.candidate.threat) { ensureActive() } } } }.orEmpty()
            show(first, searching = brain != null)
            val best = brain?.let { b -> tryOrNull { withContext(work) { bestFix(b, data, team, row.candidate.id) { ensureActive() } } } }
            if (first.isEmpty()) show(listOfNotNull(best), searching = false)
            else show(first, searching = false, late = best.takeIf { withBest(first, it) != first })
        }
    }

    /** Puts the change found late in its place, most gained first. */
    fun onShowLate() = _fixes.update { f -> f?.copy(options = withBest(f.options.orEmpty(), f.late), late = null) }

    private var fixJob: Job? = null

    /** A failure of the brain leaves its part of the sheet out; the counter finder stays. */
    private suspend fun <T> tryOrNull(block: suspend () -> T): T? = try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    fun onCloseFixes() { fixJob?.cancel(); _fixes.value = null }

    /** "Make a team" when there is none: an empty team at the top of My teams, then [onCreated] opens it. */
    fun onNewTeam(onCreated: (String) -> Unit) = writer.newTeam(onCreated)

    /** Applies [option] to the newest copy of the team through the edit bus, with Undo; one that no longer fits does nothing. */
    fun onApply(option: FixOption) {
        val open = _fixes.value ?: return
        viewModelScope.launch {
            val team = allTeams.first().teams.firstOrNull { it.id == open.teamId } ?: return@launch
            val done = option.apply(team)
            if (done == null) { _messages.tryEmit(MetaMessage(FIX_STALE, kind = ResultKind.Failure)); return@launch }
            applyEdit(done.team)
            onCloseFixes()
            _messages.tryEmit(MetaMessage(done.message, kind = ResultKind.Success, undo = undoOf(team, done.team)))
        }
    }

    /** Undo on the message after [onApply]: puts back the one slot on the newest copy of the team, or says that it changed since ([undoFix]). */
    fun onUndo(undo: FixUndo) {
        viewModelScope.launch {
            val back = allTeams.first().teams.firstOrNull { it.id == undo.teamId }?.let { undoFix(data, it, undo) }
            if (back != null) applyEdit(back) else _messages.tryEmit(MetaMessage(UNDO_STALE, kind = ResultKind.Failure))
        }
    }
}
