package app.pokihelp.feature.replay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.replay.ReplayReview
import app.pokihelp.core.domain.replay.TheirSet
import app.pokihelp.core.domain.replay.parseReplay
import app.pokihelp.core.domain.replay.replayBareId
import app.pokihelp.core.domain.replay.replayIdOf
import app.pokihelp.core.domain.replay.replayMatchRecord
import app.pokihelp.core.domain.replay.theirSets
import app.pokihelp.core.domain.replay.toId
import app.pokihelp.feature.ranked.CapOutcome
import app.pokihelp.feature.ranked.capOutcome
import app.pokihelp.feature.teams.PasteFetch
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ReplayState {
    data object Idle : ReplayState
    data object Loading : ReplayState
    /** [retry]: a network failure, so "Try again" is offered. */
    data class Problem(val message: String, val retry: Boolean = false) : ReplayState
    /** [sets]: "Their sets" for the picked side (empty until a side is picked); [source] names the usage the guesses come from. */
    data class Ready(val review: ReplayReview, val sets: List<TheirSet>, val team: Team?, val source: String? = null) : ReplayState
}

/**
 * The side whose name is [showdownName]: the exact name first, then by toID. Never the "Side N" placeholder of a replay
 * that has no names, and never a name of only symbols matched by its empty toID.
 */
fun sideOf(showdownName: String, players: List<String>): Int? {
    val name = showdownName.trim()
    if (name.isEmpty()) return null
    val real = players.withIndex().filter { (i, p) -> p != "Side ${i + 1}" }
    real.firstOrNull { it.value.equals(name, ignoreCase = true) }?.let { return it.index }
    val id = toId(name).takeIf { it.isNotEmpty() } ?: return null
    return real.firstOrNull { toId(it.value) == id }?.index
}

/** The link to open replay review with, from shared text: just the replay's own link (at most ~80 chars), or null. */
fun replayLinkFor(text: String): String? = replayIdOf(text.take(4_000))?.let { "https://replay.pokemonshowdown.com/$it" }

/** [openId]: a match to open in the match log editor. */
data class ReplayMessage(val text: String, val openId: String? = null, val openNow: Boolean = false)

const val NOT_A_LINK = "That isn't a Showdown replay link."
const val NOT_FOUND = "Replay not found. It may be private or deleted."
const val NO_NETWORK = "Couldn't reach Showdown. Check your connection, then try again."

/**
 * Replay review (spec 8.7). Fetches only when asked ([read]); the JSON is parsed and checked off the main thread. Picking a
 * side or linking a team re-reads the kept JSON (fast: 300 turns parse in well under 50 ms) so texts and tones follow it.
 */
class ReplayViewModel(
    private val data: GameData,
    private val fetch: suspend (id: String) -> PasteFetch,
    /**
     * The usage the guesses read for the replay's format and its Pokémon ([ids]): live sets when usable (MetaRepository.bestUsage
     * after asking for them), else the Smogon file.
     */
    private val usage: suspend (doubles: Boolean, ids: List<String>) -> BestUsage,
    private val showdownName: suspend () -> String,
    private val save: suspend ((List<MatchRecord>) -> List<MatchRecord>) -> Boolean,
    private val newId: () -> String,
    private val work: CoroutineDispatcher = Dispatchers.Default,
    private val unreadable: suspend () -> Int = { 0 }, // matches the log keeps but can't read: they count toward its limit
) : ViewModel() {
    private val _state = MutableStateFlow<ReplayState>(ReplayState.Idle)
    val state: StateFlow<ReplayState> = _state.asStateFlow()
    // A Channel, not a SharedFlow: "Saved" sent while the screen is rebuilt (rotation) waits for it instead of being lost.
    private val _messages = Channel<ReplayMessage>(Channel.BUFFERED)
    val messages: Flow<ReplayMessage> = _messages.receiveAsFlow()
    private var job: Job? = null
    private var lastId: String? = null
    private var json: String? = null
    private var saving = false

    /** Reads the replay in [text] (a link); a text without one is refused without any network call. */
    fun read(text: String) {
        // Stop the read still loading first, even for a text without a link, so its replay never shows up over the newer state.
        job?.cancel()
        val id = replayIdOf(text) ?: run { _state.value = ReplayState.Problem(NOT_A_LINK); return }
        lastId = id
        job = viewModelScope.launch {
            _state.value = ReplayState.Loading
            _state.value = when (val f = fetch(id)) {
                PasteFetch.NotFound -> ReplayState.Problem(NOT_FOUND)
                PasteFetch.Failed -> ReplayState.Problem(NO_NETWORK, retry = true)
                is PasteFetch.Text -> {
                    val name = showdownName()
                    val side = withContext(work) { parseReplay(f.text, data) }?.takeIf { it.id == replayBareId(id) }?.players?.let { sideOf(name, it) }
                    json = f.text
                    ready(side, null) ?: ReplayState.Problem(NOT_FOUND)
                }
            }
        }
    }

    fun retry() { lastId?.let { read("replay.pokemonshowdown.com/$it") } }

    fun pickSide(side: Int?) = redo(side, (state.value as? ReplayState.Ready)?.team)
    fun linkTeam(team: Team?) = redo((state.value as? ReplayState.Ready)?.review?.mySide, team)

    private fun redo(side: Int?, team: Team?) {
        if (state.value !is ReplayState.Ready) return
        job?.cancel()
        job = viewModelScope.launch { ready(side, team)?.let { _state.value = it } }
    }

    private suspend fun ready(side: Int?, team: Team?): ReplayState.Ready? {
        val text = json ?: return null
        val id = lastId?.let(::replayBareId) // the JSON never carries a private replay's password
        val u = withContext(work) { parseReplay(text, data) }?.let { r -> usage(r.doubles, r.mons.mapNotNull { it.megaForm ?: it.speciesId }.distinct()) }
        return withContext(work) {
            val review = parseReplay(text, data, side)?.takeIf { it.id == id } ?: return@withContext null
            val sets = if (side == null) emptyList() else theirSets(review, BattleEngines.create(data, u?.format).inference, data, team)
            ReplayState.Ready(review, sets, team, u?.let(::bestShortSource))
        }
    }

    /** Saves to the match log through MatchLogStore and opens the entry; a replay already logged opens its entry. */
    fun saveToLog() {
        val ready = state.value as? ReplayState.Ready ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                val record = replayMatchRecord(ready.review, newId(), ready.team)
                    ?: run {
                        _messages.trySend(ReplayMessage(if (ready.review.mySide == null) "Pick your side first." else "This replay has no result to log."))
                        return@launch
                    }
                var logged: String? = null
                // The check runs inside the store's atomic update, so two screens can't both add the same replay.
                var full = false
                val kept = unreadable()
                val ok = save { list ->
                    logged = list.firstOrNull { it.replayId == record.replayId }?.id
                    full = logged == null && capOutcome(list, kept, record) != CapOutcome.FITS // adding would silently drop a match
                    if (logged != null || full) list else listOf(record) + list
                }
                _messages.trySend(when {
                    !ok -> ReplayMessage("Couldn't save to the match log.")
                    full -> ReplayMessage("Your match log is full. Delete a match first, then save this one.")
                    logged != null -> ReplayMessage("Already in your match log.", logged)
                    else -> ReplayMessage("Saved to your match log.", record.id, openNow = true)
                })
            } finally {
                saving = false
            }
        }
    }
}
