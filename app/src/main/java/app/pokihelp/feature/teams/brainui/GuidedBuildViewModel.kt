package app.pokihelp.feature.teams.brainui

import app.pokihelp.feature.teams.battleSpecies
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.TeamBrain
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * The guided build's screen state (guided spec G1). [team]: six places, the anchor in place 0. [reached]: the furthest step opened, so the
 * ruler can go back to any step up to it; [complete]: past the last step, the finished team. [content]: what the step works out.
 * [progress]: Auto the rest is running. [loading]: the step's lines and picks are being worked out.
 */
data class GuidedUi(
    val step: GuidedStep = GuidedStep.ANCHOR,
    val reached: GuidedStep = GuidedStep.ANCHOR,
    val complete: Boolean = false,
    val anchorId: String? = null,
    val team: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() },
    val content: GuidedStepContent = GuidedStepContent(),
    val loading: Boolean = false,
    val progress: Float? = null,
    /** The step couldn't be worked out ([GuidedTrouble.STEP]), or Auto the rest ended without a team. */
    val trouble: GuidedTrouble? = null,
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

/** [STEP] and [AUTO]: an error; [NO_TEAM]: Auto the rest looked and found no team that keeps the picks. */
enum class GuidedTrouble { STEP, AUTO, NO_TEAM }

/**
 * The guided build (guided spec G1): five steps around one anchor, picks added one at a time, "Auto the rest" at any step, then the
 * finished team and Save. All brain work runs on [dispatcher], one job at a time; [nameOf] names the anchor for the saved team. Every change
 * goes to [drafts], so the build comes back after leaving the page or the end of the process; a page opened around another Pokémon starts
 * its own and takes the draft's place with its first change. [saved] remembers which Pokémon this page is about by now: after Change that is
 * no longer [initialAnchor], and the draft is still this page's own.
 */
class GuidedBuildViewModel(
    brains: Flow<TeamBrain>,
    private val store: TeamsStore,
    initialAnchor: String? = null,
    private val nameOf: (String) -> String = { it },
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val drafts: GuidedDrafts? = null,
    private val saved: SavedStateHandle? = null,
) : ViewModel() {
    private val brain = brains.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _ui = MutableStateFlow(GuidedUi(loading = drafts != null))
    val ui: StateFlow<GuidedUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var engine: GuidedBuild? = null
    private var saving = false
    /** The Pokémon on the Don't suggest list: choosing one by hand is fine, but its row says so. */
    val blocked: StateFlow<Set<String>> = brain.map(::blockedPokemon).stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    /** Whether the anchor being worked out replaces the draft: picked by hand, not just opened. */
    private var startChanges = false
    /** "Play it as" per anchor while the screen lives: going back to an anchor finds the choice again. */
    private val roles = HashMap<String, AnchorRole>()
    /** The anchor and its set as they were left in each role: going back to a role brings back what the player changed there. */
    private val sets = HashMap<AnchorRole, Pair<String, TeamSlot>>()

    init {
        val mine = if (saved?.contains(ANCHOR) == true) saved.get<String>(ANCHOR)?.ifEmpty { null } else initialAnchor
        if (drafts == null) { if (mine != null) start(mine) }
        else viewModelScope.launch {
            val draft = drafts.read()
            if (_ui.value.anchorId != null) return@launch // a Pokémon was picked while the draft was read
            if (draft != null && (mine == null || draft.anchorId == mine)) resume(draft) else if (mine != null) start(mine) else _ui.value = GuidedUi()
        }
        // New game data or usage: what the step says is worked out again, without what the data no longer knows.
        viewModelScope.launch {
            brain.filterNotNull().drop(1).collect {
                val s = _ui.value
                if (s.anchorId == null || s.progress != null) return@collect
                val clean = GuidedDraft(s.anchorId, s.role, s.step, s.reached, s.complete, s.team).cleaned(it.context.data)
                sets.clear()
                if (clean == null) startOver()
                else if (clean.team[0].speciesId == null) start(clean.anchorId, startChanges, clean.team.drop(1)) // its set was still being worked out
                else { _ui.update { u -> u.copy(team = clean.team, complete = clean.complete) }; load() }
            }
        }
    }

    private suspend fun engine(): GuidedBuild? {
        val b = brain.filterNotNull().first() as? DefaultTeamBrain ?: return null
        return engine?.takeIf { it.b === b } ?: GuidedBuild(b).also { engine = it }
    }

    private fun resume(d: GuidedDraft) {
        roles[d.anchorId] = d.role
        saved?.set(ANCHOR, d.anchorId)
        _ui.value = GuidedUi(d.step, d.reached, d.complete, d.anchorId, d.team, role = d.role)
        if (d.team[0].speciesId == null) start(d.anchorId, keep = d.team.drop(1)) else load()
    }

    private fun keepDraft() {
        val s = _ui.value
        drafts?.save(s.anchorId?.takeIf { s.savedId == null }?.let { GuidedDraft(it, s.role, s.step, s.reached, s.complete, s.team) })
    }

    /** Picks the anchor: the team starts again from it, on step 1. */
    fun setAnchor(id: String) { sets.clear(); start(id, change = true) }

    /** The anchor with its set for the role it plays; with [set] that one; the partners [keep] stay beside it, also while the set is worked out or after an error. */
    private fun start(id: String, change: Boolean = false, keep: List<TeamSlot> = emptyList(), set: TeamSlot? = null) {
        job?.cancel()
        val role = roles[id] ?: AnchorRole.AUTO
        startChanges = change
        saved?.set(ANCHOR, id)
        _ui.value = GuidedUi(anchorId = id, role = role, loading = true, team = six(listOf(TeamSlot()) + keep))
        job = viewModelScope.launch {
            val slot = set ?: try { withContext(dispatcher) { engine()?.anchorSlot(id, role) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (slot == null) { _ui.update { it.copy(loading = false, trouble = GuidedTrouble.STEP) }; return@launch }
            // Item Clause: a partner that holds what the new set asks for gives it up.
            val others = _ui.value.team.drop(1).map { if (it.item != null && it.item == slot.item) it.copy(item = null) else it }
            _ui.update { it.copy(team = six(listOf(slot) + others)) }
            if (change) keepDraft()
            load()
        }
    }

    private fun six(slots: List<TeamSlot>) = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

    /** "Play it as": the anchor takes the role's set, or the one it had there before, on step 1; its partners stay. */
    fun setRole(role: AnchorRole) {
        val s = _ui.value
        val id = s.anchorId ?: return
        if (s.role == role) return
        if (s.team[0].speciesId != null) sets[s.role] = id to s.team[0]
        val back = sets[role]
        val form = back?.first ?: id
        roles[form] = role
        start(form, change = true, keep = s.team.drop(1), set = back?.second)
    }

    /** Everything goes: the page is back at choosing a Pokémon. */
    fun startOver() {
        job?.cancel()
        sets.clear()
        saved?.set(ANCHOR, "")
        _ui.value = GuidedUi()
        drafts?.save(null)
    }

    /** The next step; from the last one, with all six in, the finished team. */
    fun next() {
        val s = _ui.value
        if (s.team[0].speciesId == null) return
        if (s.step == GuidedStep.FILL) { if (s.full && !s.complete) open(s.step, complete = true) }
        else open(GuidedStep.entries[s.step.ordinal + 1])
    }

    /** One step back; false on step 1 (Back then leaves the screen). */
    fun back(): Boolean {
        val s = _ui.value
        when {
            s.progress != null -> cancel()
            s.complete -> open(GuidedStep.FILL)
            s.step == GuidedStep.ANCHOR -> return false
            else -> open(GuidedStep.entries[s.step.ordinal - 1])
        }
        return true
    }

    /** Opens [step] when it was reached before (the ruler). */
    fun goTo(step: GuidedStep) {
        val s = _ui.value
        if (step.ordinal > s.reached.ordinal || s.team[0].speciesId == null || s.progress != null) return
        open(step)
    }

    private fun open(step: GuidedStep, complete: Boolean = false) {
        _ui.update { it.copy(step = step, complete = complete, reached = maxOf(it.reached, step), content = GuidedStepContent(), trouble = null) }
        keepDraft()
        load()
    }

    /** Puts [pick] in the first empty place; on Fill the picks are worked out again for the next place. */
    fun add(pick: GuidedPick) {
        val s = _ui.value
        val at = s.team.indexOfFirst { it.speciesId == null }
        if (at <= 0 || s.progress != null || s.team.any { it.speciesId == pick.candidate.speciesId }) return
        val held = s.team.mapNotNullTo(HashSet()) { it.item }
        // Item Clause: two picks from one list may both hold the same item; the second one gives it up.
        val slot = pick.candidate.slot.let { if (it.item != null && it.item in held) it.copy(item = null) else it }
        change(s.team.toMutableList().also { t -> t[at] = slot })
    }

    /** Takes the member in place [index] out (never the anchor). */
    fun remove(index: Int) {
        val s = _ui.value
        if (index <= 0 || s.progress != null) return
        change(s.team.toMutableList().also { t -> t[index] = TeamSlot() })
    }

    /** A second tap on "Added": the picked species leaves again. */
    fun remove(pick: GuidedPick) = remove(_ui.value.team.indexOfFirst { it.speciesId == pick.candidate.speciesId })

    /** The finished team with the changes ticked in Improve team; it stays finished. */
    fun improved(slots: List<TeamSlot>) = change(slots, stay = true)

    /** "Edit its set": the anchor's set as the player wants it; the same six Pokémon, and a partner may have given up its item. A Mega Stone put on or taken off makes it that form. */
    fun setsEdited(slots: List<TeamSlot>) {
        val s = _ui.value
        if (s.progress != null || slots == s.team || slots.map { it.speciesId } != s.team.map { it.speciesId }) return
        val form = if (slots[0].item == s.team[0].item) null else brain.value?.let { battleSpecies(it.context.data, slots[0])?.id }
        if (form != null && form != s.anchorId) {
            roles[form] = s.role
            saved?.set(ANCHOR, form)
            _ui.update { it.copy(anchorId = form) }
        }
        change(slots)
        if (s.step != GuidedStep.FILL) load()
    }

    private fun change(team: List<TeamSlot>, stay: Boolean = false) {
        _ui.update { it.copy(team = team, savedId = null, saveFailed = false, complete = stay && it.complete, trouble = null, content = if (it.complete) GuidedStepContent() else it.content) } // never the old team's score under the new one
        keepDraft()
        if (_ui.value.step == GuidedStep.FILL) load()
    }

    /** Auto the rest: TeamSearch keeps every pick so far and fills the empty places, then the finished team shows. */
    fun autoRest() {
        val s = _ui.value
        if (s.team[0].speciesId == null || s.full || s.progress != null) return
        job?.cancel()
        _ui.update { it.copy(progress = 0f, loading = false, trouble = null) }
        job = viewModelScope.launch {
            var trouble: GuidedTrouble? = null
            val full = try {
                withContext(dispatcher) { engine()?.autoRest(s.team, s.role, { ensureActive() }) { p -> _ui.update { u -> if (u.progress != null) u.copy(progress = p) else u } } }
                    .also { if (it == null) trouble = GuidedTrouble.NO_TEAM }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { trouble = GuidedTrouble.AUTO; null }
            _ui.update { it.copy(progress = null, team = full ?: it.team, savedId = null) }
            if (full == null) { load(); _ui.update { it.copy(trouble = trouble) } }
            else open(GuidedStep.FILL, complete = full.all { it.speciesId != null })
        }
    }

    /** Stop: the members chosen so far stay, and the step shows again. */
    fun cancel() {
        job?.cancel()
        _ui.update { it.copy(progress = null, loading = false) }
        if (_ui.value.team[0].speciesId != null) load()
    }

    /** Works the step out again after an error. */
    fun retry() {
        val s = _ui.value
        if (s.trouble == GuidedTrouble.AUTO) autoRest() else if (s.team[0].speciesId == null) s.anchorId?.let { start(it, startChanges, s.team.drop(1)) } else load()
    }

    private fun load() {
        job?.cancel()
        val s = _ui.value
        _ui.update { it.copy(loading = true, trouble = null) }
        job = viewModelScope.launch {
            val result = try {
                withContext(dispatcher) {
                    val g = engine() ?: return@withContext null
                    Triple(guidedStepContent(g, s.step, s.team, s.role, s.complete) { ensureActive() }, g.b.context.owned.isNotEmpty(), s.anchorId?.let { roleWarning(g.b, it, s.role) })
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            _ui.update {
                if (result == null) it.copy(loading = false, trouble = GuidedTrouble.STEP)
                else it.copy(loading = false, content = result.first, ownedMarked = result.second, roleWarning = result.third)
            }
        }
    }

    /** Saves the team as "Built around <anchor>" and hands its id to [onSaved]; a second tap opens the same team. The draft has done its work. */
    fun save(onSaved: (String) -> Unit) {
        val s = _ui.value
        if (!s.full || saving) return
        s.savedId?.let { return onSaved(it) }
        saving = true
        val name = s.anchorId?.let { builtAroundName(nameOf(it)) } ?: BEST_SIX_NAME
        val id = newId()
        viewModelScope.launch {
            val ok = try { store.update { teams -> listOf(Team(id, freeTeamName(name, teams.map { it.name }), s.team)) + teams } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _ui.update { if (it.team == s.team) it.copy(saveFailed = !ok, savedId = if (ok) id else null) else it }
            if (ok) { keepDraft(); onSaved(id) }
        }
    }

    private companion object { const val ANCHOR = "guidedAnchor" }
}
