package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.guidedCoverLines
import app.pokihelp.core.domain.brain.guidedNeedLines
import app.pokihelp.core.domain.brain.guidedWeakLines
import app.pokihelp.core.domain.brain.roleWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** One lane of picks on a step: [picks] best first; empty with [note] saying why. */
data class GuidedLaneView(val lane: GuidedLane, val picks: List<GuidedPick>, val note: String? = null)

/**
 * The guided build's screen state (guided spec G1). [team]: six places, the anchor in place 0. [reached]: the furthest step opened, so the
 * ruler can go back to any step up to it. [lines]: the step's own lines (what it covers, its weak spots, what is still open). [score]:
 * the team's grade once all six are in. [progress]: Auto the rest is running. [loading]: the step's lines and picks are being worked out.
 */
data class GuidedUi(
    val step: GuidedStep = GuidedStep.ANCHOR,
    val reached: GuidedStep = GuidedStep.ANCHOR,
    val anchorId: String? = null,
    val team: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() },
    val lines: List<Reason> = emptyList(),
    val lanes: List<GuidedLaneView> = emptyList(),
    val score: TeamScore? = null,
    val loading: Boolean = false,
    val progress: Float? = null,
    val failed: Boolean = false,
    val savedId: String? = null,
    /** "Play it as" for the anchor, and why it does not suit it (null: it does). */
    val role: AnchorRole = AnchorRole.AUTO,
    val roleWarning: String? = null,
    val saveFailed: Boolean = false,
    /** Some Pokémon are marked owned: only then does a pick say "Not owned" (as Best 6). */
    val ownedMarked: Boolean = false,
) {
    val filled: Int get() = team.count { it.speciesId != null }
    val full: Boolean get() = filled >= TEAM_SIZE
}

/** The lanes each step offers. */
internal fun lanesOf(step: GuidedStep): List<GuidedLane> = when (step) {
    GuidedStep.WEAK -> listOf(GuidedLane.PULL_AWAY, GuidedLane.SWITCH_IN)
    GuidedStep.MODE -> listOf(GuidedLane.SPEED, GuidedLane.SUPPORT)
    GuidedStep.FILL -> listOf(GuidedLane.FILL)
    else -> emptyList()
}

/** What an empty lane says. */
internal fun emptyLaneNote(lane: GuidedLane): String = when (lane) {
    GuidedLane.PULL_AWAY -> "No partner in use pulls these attacks away"
    GuidedLane.SWITCH_IN -> "No partner in use takes these attacks safely"
    GuidedLane.SPEED -> "No setter in use fits this plan"
    GuidedLane.SUPPORT -> "The team already has these jobs"
    GuidedLane.FILL -> "No partner in use closes what is left"
}

/** Need lines shown on step 5 at most; the rest fold into "+N more". */
const val GUIDED_NEED_LINES = 5

/**
 * The guided build (guided spec G1): five steps around one anchor, picks added one at a time, "Auto the rest" at any step, then Save.
 * All brain work runs on [dispatcher], one job at a time; [nameOf] names the anchor for the saved team.
 */
class GuidedBuildViewModel(
    brains: Flow<TeamBrain>,
    private val store: TeamsStore,
    initialAnchor: String? = null,
    private val nameOf: (String) -> String = { it },
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val brain = brains.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _ui = MutableStateFlow(GuidedUi())
    val ui: StateFlow<GuidedUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var engine: GuidedBuild? = null
    private var saving = false
    /** "Play it as" per anchor while the screen lives: going back to an anchor finds the choice again. */
    private val roles = HashMap<String, AnchorRole>()

    init { if (initialAnchor != null) setAnchor(initialAnchor) }

    private suspend fun engine(): GuidedBuild? {
        val b = brain.filterNotNull().first() as? DefaultTeamBrain ?: return null
        return engine?.takeIf { it.b === b } ?: GuidedBuild(b).also { engine = it }
    }

    /** Picks the anchor: the team starts again from it, on step 1. */
    fun setAnchor(id: String) {
        job?.cancel()
        val role = roles[id] ?: AnchorRole.AUTO
        _ui.value = GuidedUi(anchorId = id, role = role, loading = true)
        job = viewModelScope.launch {
            val (slot, warning) = withContext(dispatcher) { engine()?.let { it.anchorSlot(id, role) to roleWarning(it.b, id, role) } ?: (null to null) }
            _ui.update {
                if (slot == null) it.copy(loading = false, failed = true)
                else it.copy(team = listOf(slot) + List(TEAM_SIZE - 1) { TeamSlot() }, roleWarning = warning, loading = false)
            }
        }
    }

    /** "Play it as": the anchor takes the role's set, so the team starts again from it on step 1. */
    fun setRole(role: AnchorRole) {
        val id = _ui.value.anchorId ?: return
        if (_ui.value.role == role) return
        roles[id] = role
        setAnchor(id)
    }

    /** The next step (none past Fill). */
    fun next() {
        val s = _ui.value
        if (s.team[0].speciesId == null) return
        val to = GuidedStep.entries.getOrNull(s.step.ordinal + 1) ?: return
        open(to)
    }

    /** One step back; false on step 1 (Back then leaves the screen). */
    fun back(): Boolean {
        val s = _ui.value
        if (s.step == GuidedStep.ANCHOR) return false
        open(GuidedStep.entries[s.step.ordinal - 1])
        return true
    }

    /** Opens [step] when it was reached before (the ruler). */
    fun goTo(step: GuidedStep) {
        val s = _ui.value
        if (step.ordinal > s.reached.ordinal || s.team[0].speciesId == null) return
        open(step)
    }

    private fun open(step: GuidedStep) {
        _ui.update { it.copy(step = step, reached = if (step.ordinal > it.reached.ordinal) step else it.reached, lines = emptyList(), lanes = emptyList(), score = null) }
        load()
    }

    /** Puts [pick] in the first empty place; on Fill the picks are worked out again for the next place. */
    fun add(pick: GuidedPick) {
        val s = _ui.value
        val at = s.team.indexOfFirst { it.speciesId == null }
        if (at < 0 || s.team.any { it.speciesId == pick.candidate.speciesId }) return
        val held = s.team.mapNotNullTo(HashSet()) { it.item }
        // Item Clause: two picks from one list may both hold the same item; the second one gives it up.
        val slot = pick.candidate.slot.let { if (it.item != null && it.item in held) it.copy(item = null) else it }
        _ui.update { it.copy(team = it.team.toMutableList().also { t -> t[at] = slot }, savedId = null) }
        if (s.step == GuidedStep.FILL) load()
    }

    /** Takes the member in place [index] out (never the anchor). */
    fun remove(index: Int) {
        if (index <= 0) return
        _ui.update { it.copy(team = it.team.toMutableList().also { t -> t[index] = TeamSlot() }, savedId = null) }
        if (_ui.value.step == GuidedStep.FILL) load()
    }

    /** Auto the rest: TeamSearch keeps every pick so far and fills the empty places, then the page goes to Fill with the grade. */
    fun autoRest() {
        val s = _ui.value
        if (s.team[0].speciesId == null || s.full) return
        job?.cancel()
        _ui.update { it.copy(progress = 0f) }
        job = viewModelScope.launch {
            val full = try {
                withContext(dispatcher) { engine()?.autoRest(s.team, s.role, { ensureActive() }) { p -> _ui.update { u -> if (u.progress != null) u.copy(progress = p) else u } } }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            _ui.update { it.copy(progress = null, team = full ?: it.team, failed = full == null, savedId = null) }
            if (full != null) open(GuidedStep.FILL)
        }
    }

    fun cancel() {
        job?.cancel()
        _ui.update { it.copy(progress = null, loading = false) }
    }

    private fun load() {
        job?.cancel()
        val s = _ui.value
        _ui.update { it.copy(loading = true, failed = false) }
        job = viewModelScope.launch {
            val result = try {
                withContext(dispatcher) {
                    val g = engine() ?: return@withContext null
                    stepContent(g, s.step, s.team, s.role) { ensureActive() } to g.b.context.owned.isNotEmpty()
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            _ui.update {
                if (result == null) it.copy(loading = false, failed = true)
                else result.first.let { r -> it.copy(loading = false, lines = r.first, lanes = r.second, score = r.third, ownedMarked = result.second) }
            }
        }
    }

    /** Saves the team as "Built around <anchor>" and hands its id to [onSaved]; a second tap opens the same team. */
    fun save(onSaved: (String) -> Unit) {
        val s = _ui.value
        if (!s.full || saving) return
        s.savedId?.let { return onSaved(it) }
        saving = true
        val name = s.anchorId?.let { builtAroundName(nameOf(it)) } ?: BEST_SIX_NAME
        val team = Team(newId(), name, s.team)
        viewModelScope.launch {
            val ok = try { store.update { listOf(team) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _ui.update { it.copy(saveFailed = !ok, savedId = if (ok) team.id else null) }
            if (ok) onSaved(team.id)
        }
    }
}

/**
 * One step's lines, lanes and (on Fill with six) the score, as the screen shows them: step 2 what the anchor covers, step 3 its weak
 * spots and the two lanes, step 4 the mode and support lanes, step 5 what is still open and the fill lane (or the grade when full).
 */
internal fun stepContent(g: GuidedBuild, step: GuidedStep, team: List<TeamSlot>, role: AnchorRole = AnchorRole.AUTO, checkCancel: () -> Unit = {}): Triple<List<Reason>, List<GuidedLaneView>, TeamScore?> {
    val b = g.b
    val anchor = b.member(team[0]) ?: return Triple(emptyList(), emptyList(), null)
    val lines = when (step) {
        GuidedStep.ANCHOR -> emptyList()
        GuidedStep.COVERS -> guidedCoverLines(g.cover(anchor))
        GuidedStep.WEAK -> guidedWeakLines(g.weakSpots(anchor), b.threats.size)
        GuidedStep.MODE -> emptyList()
        GuidedStep.FILL -> guidedNeedLines(b.data, g.needs(team)).let { l ->
            if (l.size <= GUIDED_NEED_LINES) l else l.take(GUIDED_NEED_LINES) + Reason("need:more", "+${l.size - GUIDED_NEED_LINES} more open")
        }
    }
    val full = team.all { it.speciesId != null }
    val lanes = if (full) emptyList() else lanesOf(step).map { lane ->
        checkCancel()
        val picks = g.picks(team, lane, role = role, checkCancel = checkCancel)
        GuidedLaneView(lane, picks, if (picks.isEmpty()) emptyLaneNote(lane) else null)
    }
    return Triple(lines, lanes, if (step == GuidedStep.FILL && full) b.score(team) else null)
}
