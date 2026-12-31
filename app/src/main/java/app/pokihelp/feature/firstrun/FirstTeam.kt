package app.pokihelp.feature.firstrun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.DefaultTeamBuilder
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.builder.BuildEngine
import app.pokihelp.feature.builder.builtAroundName
import app.pokihelp.feature.builder.freeTeamName
import app.pokihelp.feature.calc.Rosters
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The first team, from the pick to the finished six. */
sealed interface FirstTeamUi {
    data object None : FirstTeamUi
    data class Looking(val progress: BuilderProgress = BuilderProgress(0f)) : FirstTeamUi
    data class Found(val team: FinishedTeam, val saving: Boolean = false, val saveFailed: Boolean = false) : FirstTeamUi
    /** No team came out of it: an error, or nothing fits this Pokémon. */
    data object Failed : FirstTeamUi
}

/** Well-known Pokémon, in the order they are shown; only the ones that can be used now are. */
private val WELL_KNOWN = listOf(
    "charizard", "garchomp", "dragonite", "greninja", "gengar", "lucario", "tyranitar", "gardevoir", "gyarados", "sylveon", "metagross", "scizor",
    "venusaur", "blastoise", "incineroar", "snorlax", "umbreon", "aegislash", "rillaboom", "alakazam",
)
internal const val WELL_KNOWN_SHOWN = 12

fun wellKnown(data: GameData): List<String> = Rosters.of(data).attackerIds.let { can -> WELL_KNOWN.filter { it in can }.take(WELL_KNOWN_SHOWN) }

/** New usage comes in bursts at the very first start: the search waits for a quiet moment, but never longer than the limit. */
private const val SETTLE_MS = 2_000L
private const val SETTLE_LIMIT_MS = 6_000L

/**
 * Builds the first team with the app's own builder while the other questions are answered. One search at a time: another Pokémon or format
 * starts it anew, the same one again changes nothing. It is not the team page's search, so no message about it shows up later.
 */
@OptIn(FlowPreview::class)
class FirstTeamViewModel(
    private val engines: Flow<BuildEngine>, private val store: TeamsStore, private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val settleMs: Long = SETTLE_MS, private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val _ui = MutableStateFlow<FirstTeamUi>(FirstTeamUi.None)
    val ui: StateFlow<FirstTeamUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var asked: Any? = null
    private var pick: String? = null
    private var data: GameData? = null

    /** Looks for a team around [id] in the format [format]; null stops. */
    fun look(id: String?, format: Any? = null) {
        if (asked == id to format) return
        asked = id to format
        pick = id
        job?.cancel()
        _ui.value = if (id == null) FirstTeamUi.None else FirstTeamUi.Looking()
        if (id != null) job = viewModelScope.launch { search(id) }
    }

    fun retry() { val id = pick ?: return; if (_ui.value == FirstTeamUi.Failed) { _ui.value = FirstTeamUi.Looking(); job = viewModelScope.launch { search(id) } } }

    private suspend fun search(id: String) {
        val e = withTimeoutOrNull(SETTLE_LIMIT_MS) { engines.debounce(settleMs).first() } ?: engines.first()
        data = e.data
        val t = anchorTarget(e.data, id)
        val open = t?.let { listOf(TeamSlot(it.speciesId, item = it.megaStone, locks = SlotLocks(pokemon = true))) + List(TEAM_SIZE - 1) { TeamSlot() } }
        val found = open?.let { finish(e, it, t.speciesId) { p -> if (job?.isActive == true && pick == id) _ui.value = FirstTeamUi.Looking(p) } }
        if (pick != id) return
        _ui.value = found?.let { FirstTeamUi.Found(it) } ?: FirstTeamUi.Failed
        if (found == null) return
        // The ranks of today often arrive while the first search runs: the same six are then finished and graded again, so the team's page says the same.
        engines.debounce(settleMs).distinctUntilChangedBy { it.key }.filter { it.key != e.key }.collectLatest { new ->
            val now = _ui.value as? FirstTeamUi.Found ?: return@collectLatest
            val again = finish(new, now.team.slots, t.speciesId) {} ?: return@collectLatest
            data = new.data
            _ui.update { if (it is FirstTeamUi.Found && !it.saving) it.copy(team = again) else it }
        }
    }

    /** What tells one engine from another: a new builder over the same data and usage says the same. */
    private val BuildEngine.key: Any get() = (builder as? DefaultTeamBuilder)?.brain ?: builder

    private suspend fun finish(e: BuildEngine, slots: List<TeamSlot>, main: String, onProgress: (BuilderProgress) -> Unit): FinishedTeam? = try {
        withContext(dispatcher) { e.builder.finish(BuilderRequest(BuilderTask.AROUND, slots, main), { ensureActive() }, onProgress) }.teams.firstOrNull { it.surprise == null }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    /** Saves the team under the name the builder gives such teams and hands its id to [onSaved]; a second tap while it saves does nothing. */
    fun keep(onSaved: suspend (String) -> Unit) {
        val s = _ui.value as? FirstTeamUi.Found ?: return
        val d = data ?: return
        val main = pick ?: return
        if (s.saving) return
        _ui.value = s.copy(saving = true, saveFailed = false)
        val id = newId()
        viewModelScope.launch {
            val ok = try {
                store.update { teams -> listOf(Team(id, freeTeamName(builtAroundName(displayName(d, main)), teams.map { it.name }), s.team.slots, main = anchorTarget(d, main)?.speciesId)) + teams }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            if (ok) { job?.cancel(); onSaved(id) } else _ui.value = s.copy(saveFailed = true)
        }
    }
}

/** What a beginner needs to know to play it, all from the builder's own answer: the plan and who starts, what it is good at, what to watch. */
internal fun howToPlay(t: FinishedTeam): List<Pair<String, String>> =
    listOfNotNull("How it plays" to t.plays, t.beats.firstOrNull()?.let { "Good at" to it }, t.risks.firstOrNull()?.let { "Watch out for" to it })
