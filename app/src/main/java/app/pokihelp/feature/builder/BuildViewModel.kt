package app.pokihelp.feature.builder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.StepView
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.builtAroundName
import app.pokihelp.feature.teams.brainui.freeTeamName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** The builder with the game data it was made for. */
class BuildEngine(val data: GameData, val builder: TeamBuilder)

/** What couldn't be done: the step itself, or the finishing (an error, not "no team found"). */
enum class BuildTrouble { STEP, FINISH }

/** What a chip on the first step locks besides a move. */
enum class LockPart(val label: String) { ITEM("Item"), ABILITY("Ability"), NATURE("Nature"), POINTS("Stat Points") }

/**
 * Building around a Pokémon. [main]: the form it is built around (null: still to choose). [view]: what the step says, null while it is worked
 * out. [progress]: "Finish it for me" runs. [finished]: its teams, [shown] the one on screen. [score]: the team's, on the last step with six.
 * [taken]: something was chosen on this step, so the way on is "Next" and not "Skip". [own]: the verdict on a Pokémon chosen by hand.
 */
data class BuildUi(
    val main: String? = null, val slots: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() }, val step: BuildStep = BuildStep.SET, val reached: BuildStep = BuildStep.SET,
    val style: BuilderStyle = BuilderStyle.ANY, val exclude: Set<String> = emptySet(), val view: StepView? = null, val loading: Boolean = false,
    val progress: BuilderProgress? = null, val finished: FinishedTeams? = null, val shown: Int = 0, val score: TeamScore? = null, val taken: Boolean = false,
    val own: OwnVerdict? = null, val ownLoading: Boolean = false, val trouble: BuildTrouble? = null, val savedId: String? = null, val saveFailed: Boolean = false,
) {
    val filled: Int get() = slots.count { it.speciesId != null }
    val full: Boolean get() = filled >= TEAM_SIZE
    /** The team Save would save. */
    val result: List<TeamSlot>? get() = if (finished != null) finished.teams.getOrNull(shown)?.slots else slots.takeIf { full && step == BuildStep.FINISH && !loading }
}

/**
 * The page's state: one step at a time, worked out again after every choice, "Finish it for me" at any of them. One job runs at a time off
 * the main thread, and its answer counts only for the team it was asked about. Every change goes to [drafts], so the build comes back after
 * leaving the page or the end of the process; [saved] remembers which Pokémon this page is about after a change.
 */
class BuildViewModel(
    engines: Flow<BuildEngine>, private val store: TeamsStore, around: String? = null, private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() }, private val drafts: BuildDrafts? = null, private val saved: SavedStateHandle? = null,
) : ViewModel() {
    private val engine = engines.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _ui = MutableStateFlow(BuildUi(loading = true))
    val ui: StateFlow<BuildUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var ownJob: Job? = null
    private var saving = false
    /** A page that was only opened leaves another Pokémon's draft alone until something is chosen here. */
    private var changed = false

    init {
        viewModelScope.launch {
            val mine = if (saved?.contains(MAIN) == true) saved.get<String>(MAIN)?.ifEmpty { null } else around
            val draft = drafts?.read()
            if (_ui.value.main != null) return@launch // one was chosen while the draft was read
            if (draft != null && (mine == null || draft.main == mine)) resume(draft) else if (mine != null) start(mine) else _ui.value = BuildUi()
        }
        // New game data or usage: the step is worked out again, without what the data no longer knows.
        viewModelScope.launch {
            engine.filterNotNull().drop(1).collect { e ->
                val s = _ui.value
                val main = s.main ?: return@collect
                val clean = BuildDraft(main, s.slots, s.step, s.reached, s.style, s.exclude).cleaned(e.data)
                if (clean == null) startOver()
                else if (s.savedId == null) { _ui.update { it.copy(slots = clean.slots, finished = null, progress = null) }; load() }
            }
        }
    }

    private fun resume(d: BuildDraft) {
        changed = true
        saved?.set(MAIN, d.main)
        _ui.value = BuildUi(d.main, d.slots, d.step, d.reached, d.style, d.exclude)
        load()
    }

    private suspend fun start(id: String) {
        val data = engine.filterNotNull().first().data
        val t = anchorTarget(data, id)
        if (t == null) { _ui.value = BuildUi(); return }
        saved?.set(MAIN, id)
        val first = TeamSlot(t.speciesId, item = t.megaStone, locks = SlotLocks(pokemon = true))
        _ui.value = BuildUi(id, listOf(first) + List(TEAM_SIZE - 1) { TeamSlot() })
        load()
    }

    /** Picks the Pokémon to build around. */
    fun setMain(id: String) { changed = true; job?.cancel(); job = viewModelScope.launch { start(id) } }

    /** Everything goes: the page is back at choosing a Pokémon. */
    fun startOver() {
        job?.cancel(); ownJob?.cancel()
        saved?.set(MAIN, "")
        _ui.value = BuildUi()
        drafts?.save(null)
    }

    private fun keepDraft() {
        val s = _ui.value
        if (changed) drafts?.save(s.main?.takeIf { s.savedId == null }?.let { BuildDraft(it, s.slots, s.step, s.reached, s.style, s.exclude) })
    }

    // ---------------------------------------------------------------- the steps

    /** The next step, whether something was chosen on this one or it is skipped. */
    fun next() {
        val s = _ui.value
        if (s.main == null || s.progress != null || s.step == BuildStep.FINISH) return
        open(BuildStep.entries[s.step.ordinal + 1])
    }

    /** One step back; false on the first one (Back then leaves the page). */
    fun back(): Boolean {
        val s = _ui.value
        when {
            s.progress != null -> cancel()
            s.finished != null -> { _ui.update { it.copy(finished = null, savedId = null, saveFailed = false) }; load() }
            s.main == null || s.step == BuildStep.SET -> return false
            else -> open(BuildStep.entries[s.step.ordinal - 1])
        }
        return true
    }

    /** Opens [step] when it was reached before (the ruler). */
    fun goTo(step: BuildStep) {
        val s = _ui.value
        if (s.main != null && s.progress == null && step <= s.reached) open(step)
    }

    private fun open(step: BuildStep) {
        changed = true
        _ui.update { it.copy(step = step, reached = maxOf(it.reached, step), view = null, finished = null, score = null, taken = false, savedId = null, saveFailed = false) }
        keepDraft()
        load()
    }

    // ---------------------------------------------------------------- the choices

    private fun change(taken: Boolean = true, f: (BuildUi) -> BuildUi) {
        if (_ui.value.progress != null) return
        changed = true
        _ui.update { f(it).copy(taken = taken || it.taken, finished = null, score = null, savedId = null, saveFailed = false, own = null) }
        keepDraft()
        load()
    }

    private fun put(slot: TeamSlot, place: Int?) {
        val s = _ui.value
        val at = place?.takeIf { s.slots.getOrNull(it)?.speciesId == null && it in s.slots.indices } ?: s.slots.indexOfFirst { it.speciesId == null }
        if (at < 0 || s.slots.any { it.speciesId == slot.speciesId }) return
        // Item Clause: the one that comes later gives the item up; the last step finds another.
        val held = s.slots.mapNotNullTo(HashSet()) { it.item }
        change { it.copy(slots = it.slots.toMutableList().also { l -> l[at] = if (slot.item in held) slot.copy(item = null) else slot }) }
    }

    fun add(pick: BuilderPick) = put(pick.set, pick.place)

    /** Takes the Pokémon in [place] out; the main one stays. */
    fun remove(place: Int) {
        val s = _ui.value
        if (place == mainAt(s) || s.slots.getOrNull(place)?.speciesId == null) return
        change(taken = false) { it.copy(slots = it.slots.toMutableList().also { l -> l[place] = TeamSlot() }) }
    }

    /** "Not for me": it is not offered again for this team, and the next one takes its place. */
    fun notForMe(pick: BuilderPick) = change(taken = false) { it.copy(exclude = it.exclude + pick.speciesId) }

    fun setStyle(style: BuilderStyle) { if (_ui.value.style != style) change { it.copy(style = style) } }

    private fun mainAt(s: BuildUi): Int {
        val id = s.main?.let { m -> engine.value?.data?.let { anchorTarget(it, m)?.speciesId } ?: m }
        return s.slots.indexOfFirst { it.speciesId == id }
    }

    private fun editMain(f: (TeamSlot) -> TeamSlot) {
        val at = mainAt(_ui.value)
        if (at >= 0) change(taken = false) { it.copy(slots = it.slots.toMutableList().also { l -> l[at] = f(l[at]) }) }
    }

    /** Locks or frees the move in [place] of the main Pokémon. */
    fun keepMove(place: Int) = editMain { s -> if (s.moves.getOrNull(place) == null) s else s.copy(keep = if (place in s.keep) s.keep - place else s.keep + place) }

    fun keepPart(part: LockPart) = editMain { s ->
        val l = s.locks
        s.copy(locks = when (part) {
            LockPart.ITEM -> l.copy(item = !l.item)
            LockPart.ABILITY -> l.copy(ability = !l.ability)
            LockPart.NATURE -> l.copy(nature = !l.nature)
            LockPart.POINTS -> l.copy(points = !l.points)
        })
    }

    /** The set as the player edited it, the main Pokémon first ([mainFirst]): what was changed by hand is locked, so nothing changes it back. */
    fun setsEdited(edited: List<TeamSlot>) {
        val s = _ui.value
        val order = mainFirst(s)
        if (edited == order.map { s.slots[it] } || edited.map { it.speciesId } != order.map { s.slots[it].speciesId }) return
        val old = s.slots[order[0]]
        val new = edited[0]
        val hand = new.copy(
            keep = new.keep + new.moves.indices.filter { new.moves[it] != null && new.moves[it] !in old.moves },
            locks = new.locks.copy(
                item = new.locks.item || new.item != old.item, ability = new.locks.ability || new.ability != old.ability,
                nature = new.locks.nature || new.nature != old.nature, points = new.locks.points || new.sp != old.sp,
            ),
        )
        val form = engine.value?.data?.let { battleSpecies(it, new)?.id } ?: s.main
        saved?.set(MAIN, form.orEmpty())
        change(taken = false) { u -> u.copy(main = form, slots = u.slots.toMutableList().also { l -> order.forEachIndexed { i, at -> l[at] = if (i == 0) hand else edited[i] } }) }
    }

    /** The six places with the main Pokémon's first, for the set editor. */
    fun mainFirst(s: BuildUi = _ui.value): List<Int> = mainAt(s).coerceAtLeast(0).let { at -> listOf(at) + s.slots.indices.filter { it != at } }

    /** "Choose my own": what the builder thinks of [speciesId] here. */
    fun own(speciesId: String) {
        val s = _ui.value
        if (s.progress != null) return
        ownJob?.cancel()
        _ui.update { it.copy(own = null, ownLoading = true) }
        ownJob = viewModelScope.launch {
            val v = work { builder, scope -> builder.ownChoice(request(s), speciesId, null) { scope.ensureActive() } }
            _ui.update { if (request(it) == request(s)) it.copy(own = v, ownLoading = false) else it.copy(ownLoading = false) }
        }
    }

    fun dropOwn() { ownJob?.cancel(); _ui.update { it.copy(own = null, ownLoading = false) } }

    /** Added whatever the verdict says; it counts as the player's own choice, so it is locked. */
    fun addOwn() {
        val v = _ui.value.own ?: return
        val slot = v.slots?.firstOrNull { it.speciesId == v.speciesId } ?: return
        put(slot.copy(locks = slot.locks.copy(pokemon = true)), v.place)
    }

    // ---------------------------------------------------------------- the work

    private fun request(s: BuildUi) = BuilderRequest(
        BuilderTask.AROUND, s.slots, s.main?.let { m -> engine.value?.data?.let { anchorTarget(it, m)?.speciesId } ?: m }, ChangeLimit.ANY, s.style, exclude = s.exclude,
    )

    /** [f] off the main thread; null after an error. */
    private suspend fun <T> work(f: (TeamBuilder, CoroutineScope) -> T): T? = try {
        val e = engine.filterNotNull().first()
        withContext(dispatcher) { f(e.builder, this) }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    private fun load() {
        job?.cancel()
        val s = _ui.value
        if (s.main == null) return
        _ui.update { it.copy(loading = true, trouble = null, progress = null) }
        job = viewModelScope.launch {
            engine.filterNotNull().first()
            val ask = request(s)
            val r = work { b, scope ->
                val v = b.step(ask, s.step) { scope.ensureActive() }
                v to if (s.step == BuildStep.FINISH && v.slots.all { it.speciesId != null }) b.scoreOf(v.slots, emptyList()) { scope.ensureActive() } else null
            }
            _ui.update { u ->
                if (u.step != s.step || request(u) != ask) u
                else if (r == null) u.copy(loading = false, trouble = BuildTrouble.STEP)
                else u.copy(loading = false, view = r.first, slots = r.first.slots, score = r.second)
            }
            keepDraft()
        }
    }

    /** "Finish it for me": what is chosen stays, the rest is filled and every set finished. */
    fun finish() {
        val s = _ui.value
        if (s.main == null || s.progress != null) return
        changed = true
        job?.cancel()
        _ui.update { it.copy(progress = BuilderProgress(0f), loading = false, trouble = null, own = null) }
        job = viewModelScope.launch {
            engine.filterNotNull().first()
            val ask = request(s)
            val r = work { b, scope -> b.finish(ask, { scope.ensureActive() }) { p -> _ui.update { u -> if (u.progress != null) u.copy(progress = p) else u } } }
            _ui.update { u ->
                if (request(u) != ask) u.copy(progress = null)
                else if (r == null) u.copy(progress = null, trouble = BuildTrouble.FINISH)
                else u.copy(progress = null, finished = r, shown = 0, savedId = null, saveFailed = false)
            }
            if (_ui.value.finished == null && _ui.value.view == null && _ui.value.trouble == null) load()
        }
    }

    /** Which of the finished teams is on screen. */
    fun show(team: Int) { _ui.update { if (it.finished?.teams?.getOrNull(team) == null || it.shown == team) it else it.copy(shown = team, savedId = null, saveFailed = false) } }

    /** Stop: what was chosen so far stays, and the step or the teams from before show again. */
    fun cancel() {
        job?.cancel()
        _ui.update { it.copy(progress = null, loading = false) }
        if (_ui.value.finished == null) load()
    }

    fun retry() { if (_ui.value.trouble == BuildTrouble.FINISH) finish() else load() }

    /** Saves the team on screen as "Built around …" with its main Pokémon marked, and hands its id to [onSaved]. The draft has done its work. */
    fun save(onSaved: (String) -> Unit) {
        val s = _ui.value
        s.savedId?.let { return onSaved(it) }
        val slots = s.result ?: return
        val data = engine.value?.data ?: return
        if (saving) return
        saving = true
        val id = newId()
        viewModelScope.launch {
            val name = builtAroundName(s.main?.let { displayName(data, it) } ?: "")
            val ok = try {
                store.update { teams -> listOf(Team(id, freeTeamName(name, teams.map { it.name }), slots, main = request(s).main)) + teams }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _ui.update { if (it.result == slots) it.copy(saveFailed = !ok, savedId = if (ok) id else null) else it }
            if (ok) { changed = true; drafts?.save(null); onSaved(id) }
        }
    }

    private companion object { const val MAIN = "buildMain" }
}
