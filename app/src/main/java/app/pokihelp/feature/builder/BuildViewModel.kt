package app.pokihelp.feature.builder

import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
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
import app.pokihelp.core.domain.builder.StepView
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CompletableDeferred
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

/** One step's answer, there or on its way; null when it could not be worked out. */
private class ReadyStep(val engine: BuildEngine, val ask: BuilderRequest, val step: BuildStep, val work: CompletableDeferred<Pair<StepView, TeamScore?>?>) {
    fun of(e: BuildEngine, a: BuilderRequest, s: BuildStep) = engine === e && step == s && ask == a
}

/** A team built around [name] saves as "Built around <name>". */
fun builtAroundName(name: String) = "Built around $name"

/** [name], then "[name] (2)", "[name] (3)": the first no team in [existing] has. */
internal fun freeTeamName(name: String, existing: Collection<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name ($it)" }.first { it !in existing }

/** The name of a team that is built around nobody in particular. */
internal const val STRONG_TEAM_NAME = "Strong team"

/** What couldn't be done: the step itself, or the finishing (an error, not "no team found"). */
enum class BuildTrouble { STEP, FINISH }

/** What the chips on the first step lock besides the moves. */
internal val SET_PARTS = listOf(LockPart.ITEM, LockPart.ABILITY, LockPart.NATURE, LockPart.POINTS)

/**
 * Building a team. [main]: the form it is built around (null: still to choose, or "Build me a strong team" while there is [progress] or
 * [finished]). [view]: what the step says, null while it is worked out. [progress]: "Finish it for me" runs. [finished]: its teams, [shown] the one on screen. [score]: the team's, on the last step with six.
 * [taken]: something was chosen on this step, so the way on is "Next" and not "Skip". [own]: a Pokémon chosen by hand and what the builder says.
 * [exclude]: left out, [disliked] among them for good; [ownedOnly]: only the player's own Pokémon. [styles]: the ones that can be built.
 */
data class BuildUi(
    val main: String? = null, val slots: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() }, val step: BuildStep = BuildStep.SET, val reached: BuildStep = BuildStep.SET,
    val style: BuilderStyle = BuilderStyle.ANY, val exclude: Set<String> = emptySet(), val ownedOnly: Boolean = false, val disliked: Set<String> = emptySet(),
    val styles: List<BuilderStyle> = emptyList(), val view: StepView? = null, val loading: Boolean = false,
    val progress: BuilderProgress? = null, val finished: FinishedTeams? = null, val shown: Int = 0, val score: TeamScore? = null, val taken: Boolean = false,
    val own: OwnUi? = null, val trouble: BuildTrouble? = null, val savedId: String? = null, val saveFailed: Boolean = false,
) {
    val filled: Int get() = slots.count { it.speciesId != null }
    val full: Boolean get() = filled >= TEAM_SIZE
    /** The team Save would save. */
    val result: List<TeamSlot>? get() = if (finished != null) finished.teams.getOrNull(shown)?.slots else slots.takeIf { full && step == BuildStep.FINISH && !loading }
    /** Nothing to show yet but the question who the team is about. */
    val starting: Boolean get() = main == null && !loading && progress == null && finished == null
}

/** The same question: an answer to one is an answer to the other. */
internal fun BuildUi.asksLike(o: BuildUi): Boolean = main == o.main && slots == o.slots && style == o.style && exclude == o.exclude && ownedOnly == o.ownedOnly

/** What [ui] asks the builder: around its main Pokémon, or for a strong team while there is none. */
internal fun buildRequest(data: GameData?, ui: BuildUi) = BuilderRequest(
    if (ui.main == null) BuilderTask.BETTER else BuilderTask.AROUND, ui.slots, ui.main?.let { m -> data?.let { anchorTarget(it, m)?.speciesId } ?: m }, ChangeLimit.ANY, ui.style,
    ownedOnly = ui.ownedOnly, exclude = ui.exclude,
)

/**
 * The page's state: one step at a time, worked out again after every choice, "Finish it for me" at any of them. One job runs at a time off
 * the main thread, and its answer counts only for the team it was asked about. Every change goes to [drafts], so the build comes back after
 * leaving the page or the end of the process; [saved] remembers which Pokémon this page is about after a change. The finishing belongs to
 * [search], so it goes on without the page. [styles]: what can be built around a main Pokémon. [onDislike]: a saved team's id and the
 * Pokémon that are never to be suggested for it. [ownedFirst]: whether a new build starts with only the player's own Pokémon, as the last
 * one was set; [onOwnedOnly] keeps that choice. [workAhead]: while a step is read, the ones
 * that come next are worked out, so they open at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BuildViewModel(
    private val engines: Flow<BuildEngine>, private val store: TeamsStore, around: String? = null, private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() }, private val drafts: BuildDrafts? = null, private val saved: SavedStateHandle? = null,
    private val search: BuildSearch = BuildSearch(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)), styles: (main: String?) -> Flow<List<BuilderStyle>> = { flowOf(BuilderStyle.entries) },
    private val onDislike: (teamId: String, species: Set<String>) -> Unit = { _, _ -> },
    private val ownedFirst: suspend () -> Boolean = { false }, private val onOwnedOnly: (Boolean) -> Unit = {}, private val workAhead: Boolean = false,
) : ViewModel() {
    private val engine = engines.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _ui = MutableStateFlow(BuildUi(loading = true))
    val ui: StateFlow<BuildUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var ownJob: Job? = null
    /** Steps worked out already or being worked out, the newest last, and the job that goes on ahead. Main thread only. */
    private val ready = ArrayList<ReadyStep>()
    private var aheadJob: Job? = null
    private var saving = false
    /** A page that was only opened leaves another Pokémon's draft alone until something is chosen here. */
    private var changed = false

    init {
        viewModelScope.launch {
            restore(around)
            search.run.collect { r -> if (r != null) _ui.update { if (it.asksLike(r.from)) it.with(r) else it } }
        }
        viewModelScope.launch { ui.map { it.main }.distinctUntilChanged().flatMapLatest(styles).collect { s -> _ui.update { it.copy(styles = s) } } }
        // New game data or usage: the step is worked out again, without what the data no longer knows.
        viewModelScope.launch {
            engine.filterNotNull().drop(1).collect { e ->
                val s = _ui.value
                if (s.progress != null) search.stop() else search.forget(s.main)
                val main = s.main
                if (main == null) {
                    if (s.savedId == null) _ui.update { it.copy(progress = null, finished = null) }
                    if (s.progress != null) finish()
                    return@collect
                }
                val clean = s.draft(main).cleaned(e.data)
                if (clean == null) startOver()
                else if (s.savedId == null) { _ui.update { it.copy(slots = clean.slots, finished = null, progress = null) }; load() }
            }
        }
    }

    /** The build this page is about: one that runs or waits for this visit, the draft, or a new one around the Pokémon it was opened for. */
    private suspend fun restore(around: String?) {
        val mine = if (saved?.contains(MAIN) == true) saved.get<String>(MAIN)?.ifEmpty { null } else around
        // A build that went on without its page, or that waits for this visit.
        search.run.value?.takeIf { mine == null || it.from.main == mine }?.let { r ->
            changed = true
            saved?.set(MAIN, r.from.main.orEmpty())
            _ui.value = r.from.copy(styles = _ui.value.styles).with(r)
            return
        }
        val draft = drafts?.read()
        val mineOnly = ownedFirst()
        if (_ui.value.main != null) return // one was chosen while the draft was read
        if (draft != null && (mine == null || draft.main == mine)) resume(draft)
        else { _ui.update { BuildUi(styles = it.styles, ownedOnly = mineOnly, loading = mine != null) }; if (mine != null) start(mine) }
        if (saved?.get<Boolean>(FINISHING) == true) finish() // the process ended while it ran
    }

    private fun resume(d: BuildDraft) {
        changed = true
        saved?.set(MAIN, d.main)
        _ui.update { BuildUi(d.main, d.slots, d.step, d.reached, d.style, d.exclude, d.ownedOnly, d.disliked, it.styles) }
        load()
    }

    private suspend fun start(id: String) {
        val data = engine.filterNotNull().first().data
        val t = anchorTarget(data, id)
        if (t == null) { _ui.update { BuildUi(styles = it.styles, ownedOnly = it.ownedOnly) }; return }
        saved?.set(MAIN, id)
        val first = TeamSlot(t.speciesId, item = t.megaStone, locks = SlotLocks(pokemon = true))
        // The limits set on the first page hold for the steps too.
        _ui.update {
            BuildUi(
                id, listOf(first) + List(TEAM_SIZE - 1) { TeamSlot() }, style = it.style, exclude = it.exclude - t.speciesId, ownedOnly = it.ownedOnly,
                disliked = it.disliked - t.speciesId, styles = it.styles,
            )
        }
        load()
    }

    private fun BuildUi.with(r: BuildRun) = when {
        r.progress != null -> copy(progress = r.progress, loading = false, trouble = null)
        r.finished == null -> copy(progress = null, trouble = BuildTrouble.FINISH)
        r.finished === finished -> copy(progress = null)
        else -> copy(progress = null, finished = r.finished, shown = 0, savedId = null, saveFailed = false)
    }.also { saved?.set(FINISHING, it.progress != null) }

    private fun BuildUi.draft(main: String) = BuildDraft(main, slots, step, reached, style, exclude, ownedOnly, disliked)

    /** Picks the Pokémon to build around. */
    fun setMain(id: String) { changed = true; job?.cancel(); job = viewModelScope.launch { start(id) } }

    /** Everything goes: the page is back at choosing a Pokémon. */
    fun startOver() {
        job?.cancel(); ownJob?.cancel(); aheadJob?.cancel()
        search.forget(_ui.value.main)
        saved?.set(MAIN, "")
        _ui.update { BuildUi(styles = it.styles, ownedOnly = it.ownedOnly) }
        drafts?.save(null)
    }

    private fun keepDraft() {
        val s = _ui.value
        if (changed && s.main != null) drafts?.save(if (s.savedId == null) s.draft(s.main) else null)
    }

    // ---------------------------------------------------------------- the steps

    /** The next step, whether something was chosen on this one or it is skipped. */
    fun next() {
        val s = _ui.value
        if (s.main == null || s.progress != null || s.step == BuildStep.FINISH) return
        open(BuildStep.entries[s.step.ordinal + 1])
    }

    /** One step back; false on the first one and while the rest is being filled (Back then leaves the page, and the search goes on). */
    fun back(): Boolean {
        val s = _ui.value
        when {
            s.progress != null -> return false
            s.finished != null -> { search.forget(s.main); _ui.update { it.copy(finished = null, savedId = null, saveFailed = false) }; load() }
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
        search.forget(_ui.value.main)
        _ui.update { f(it).copy(taken = taken || it.taken, finished = null, score = null, savedId = null, saveFailed = false, own = null) }
        keepDraft()
        load()
    }

    private fun put(slot: TeamSlot, place: Int?) { with(_ui.value, slot, place)?.let { slots -> change { it.copy(slots = slots) } } }

    /** [s]'s places with [slot] added; null when there is no room for it or it is on the team. */
    private fun with(s: BuildUi, slot: TeamSlot, place: Int?): List<TeamSlot>? {
        val at = place?.takeIf { s.slots.getOrNull(it)?.speciesId == null && it in s.slots.indices } ?: s.slots.indexOfFirst { it.speciesId == null }
        if (at < 0 || s.slots.any { it.speciesId == slot.speciesId }) return null
        // Item Clause: the one that comes later gives the item up; the last step finds another.
        val held = s.slots.mapNotNullTo(HashSet()) { it.item }
        return s.slots.toMutableList().also { l -> l[at] = if (slot.item in held) slot.copy(item = null) else slot }
    }

    fun add(pick: BuilderPick) = put(pick.set, pick.place)

    /** Takes the Pokémon in [place] out; the main one stays. */
    fun remove(place: Int) {
        val s = _ui.value
        if (place == mainAt(s) || s.slots.getOrNull(place)?.speciesId == null) return
        change(taken = false) { it.copy(slots = it.slots.toMutableList().also { l -> l[place] = TeamSlot() }) }
    }

    /**
     * "Not for me": it is not offered again here, and the next one takes its place. One the player does not like is kept for the team once it is
     * saved; one the player does not own means that only owned ones are offered from now on.
     */
    fun notForMe(pick: BuilderPick, why: NotForMe) = change(taken = false) {
        it.copy(
            exclude = it.exclude + pick.speciesId, disliked = if (why == NotForMe.DISLIKE) it.disliked + pick.speciesId else it.disliked,
        ).ownedOnly(it.ownedOnly || why == NotForMe.NOT_OWNED)
    }

    /** Turned on, partners the player does not own leave the team; the main Pokémon and those added by hand (locked) stay. */
    private fun BuildUi.ownedOnly(on: Boolean): BuildUi {
        if (on == ownedOnly) return this
        onOwnedOnly(on)
        val mine = engine.value?.builder?.ownedIds.orEmpty()
        if (!on || mine.isEmpty()) return copy(ownedOnly = on)
        val main = mainAt(this)
        return copy(ownedOnly = true, slots = slots.mapIndexed { i, s -> if (i == main || s.speciesId == null || s.speciesId in mine || s.locks.pokemon) s else TeamSlot() })
    }

    /** Which Pokémon may be used at all. One that is allowed again is liked again. */
    fun setLimits(ownedOnly: Boolean, exclude: Set<String>) = change(taken = false) { it.copy(exclude = exclude, disliked = it.disliked intersect exclude).ownedOnly(ownedOnly) }

    fun setStyle(style: BuilderStyle) { if (_ui.value.style != style) change(taken = _ui.value.main != null) { it.copy(style = style) } }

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

    fun keepPart(part: LockPart) = editMain { s -> withLock(s, part, part !in lockedParts(s)) }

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

    /** "Pick any Pokémon by hand": what the builder thinks of [speciesId] here. */
    fun own(speciesId: String) {
        val s = _ui.value
        if (s.progress != null) return
        ownJob?.cancel()
        _ui.update { it.copy(own = OwnUi(speciesId)) }
        ownJob = viewModelScope.launch {
            val v = work { builder, scope -> builder.ownChoice(request(s), speciesId, null) { scope.ensureActive() } }
            _ui.update { if (it.own?.speciesId != speciesId) it else if (request(it) == request(s)) it.copy(own = OwnUi(speciesId, v, failed = v == null)) else it.copy(own = null) }
        }
    }

    fun dropOwn() { ownJob?.cancel(); _ui.update { it.copy(own = null) } }

    /** Added whatever the verdict says; it counts as the player's own choice, so it is locked. */
    fun addOwn() {
        val v = _ui.value.own?.verdict ?: return
        val team = v.slots ?: return
        val at = team.indexOfFirst { it.speciesId == v.speciesId }
        if (at < 0) return
        change { it.copy(slots = team.toMutableList().also { l -> l[at] = l[at].copy(locks = l[at].locks.copy(pokemon = true)) }) }
    }

    // ---------------------------------------------------------------- the work

    private fun request(s: BuildUi) = buildRequest(engine.value?.data, s)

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
            val r = answer(ask, s.step)
            _ui.update { u ->
                if (u.step != s.step || request(u) != ask) u
                else if (r == null) u.copy(loading = false, trouble = BuildTrouble.STEP)
                else u.copy(loading = false, view = r.first, slots = r.first.slots, score = r.second)
            }
            keepDraft()
            if (r != null && workAhead) goAhead()
        }
    }

    /** What step [step] says about [ask]: from [ready] when it was worked out ahead, or as soon as the job ahead has it; else worked out now, alone. */
    private suspend fun answer(ask: BuilderRequest, step: BuildStep): Pair<StepView, TeamScore?>? {
        val e = engine.filterNotNull().first()
        ready.firstOrNull { it.of(e, ask, step) }?.let { r -> r.work.await()?.let { return it } }
        aheadJob?.cancel()
        return workOut(ask, step)?.also { keep(ReadyStep(e, ask, step, CompletableDeferred(it))) }
    }

    private suspend fun workOut(ask: BuilderRequest, step: BuildStep) = work { b, scope ->
        val v = b.step(ask, step) { scope.ensureActive() }
        v to if (step == BuildStep.FINISH && v.slots.all { it.speciesId != null }) b.scoreOf(v.slots, emptyList()) { scope.ensureActive() } else null
    }

    private fun keep(r: ReadyStep) { ready += r; if (ready.size > READY_KEPT) ready.removeAt(0) }

    /** The two ways on from the step on screen: its best pick added, and the next step as the team is now. */
    private fun goAhead() {
        val s = _ui.value
        val e = engine.value ?: return
        val best = s.view?.choices?.firstNotNullOfOrNull { it.best }
        val next = BuildStep.entries.getOrNull(s.step.ordinal + 1)
        val ways = listOfNotNull(best?.let { with(s, it.set, it.place) }?.let { request(s.copy(slots = it)) to s.step }, next?.let { request(s) to it })
            .filter { (ask, step) -> ready.none { it.of(e, ask, step) } }
        if (ways.isEmpty()) return
        aheadJob?.cancel()
        aheadJob = viewModelScope.launch {
            for ((ask, step) in ways) {
                val r = ReadyStep(e, ask, step, CompletableDeferred())
                keep(r)
                try { r.work.complete(workOut(ask, step)) } finally { if (!r.work.isCompleted) { ready -= r; r.work.complete(null) } }
            }
        }
    }

    /**
     * "Finish it for me": what is chosen stays, the rest is filled and every set finished. Without a main Pokémon it is "Build me a strong
     * team". Asked again when the time ran out, it never loses the better teams from before.
     */
    fun finish() {
        val s = _ui.value
        if (s.progress != null || s.main == null && s.loading) return
        changed = true
        job?.cancel(); ownJob?.cancel(); aheadJob?.cancel()
        val from = s.copy(loading = false, trouble = null, own = null, savedId = null, saveFailed = false)
        _ui.value = from.copy(progress = BuilderProgress(0f))
        // Only what the search needs: it may outlive this page.
        val engines = this.engines
        val dispatcher = this.dispatcher
        search.start(from) { onProgress ->
            val e = engines.first()
            betterTeams(from.finished, withContext(dispatcher) { e.builder.finish(buildRequest(e.data, from), { ensureActive() }, onProgress) })
        }
    }

    /** Which of the finished teams is on screen. */
    fun show(team: Int) { _ui.update { if (it.finished?.teams?.getOrNull(team) == null || it.shown == team) it else it.copy(shown = team, savedId = null, saveFailed = false) } }

    /** Stop: what was chosen so far stays, and the step or the teams from before show again. */
    fun cancel() {
        search.stop()
        saved?.set(FINISHING, false)
        job?.cancel()
        _ui.update { it.copy(progress = null, loading = false) }
        if (_ui.value.finished == null) load()
    }

    fun retry() { if (_ui.value.trouble == BuildTrouble.FINISH) finish() else load() }

    /** Saves the team on screen as "Built around …" with its main Pokémon marked, or as "Strong team", and hands its id to [onSaved]. The draft has done its work. */
    fun save(onSaved: (String) -> Unit) {
        val s = _ui.value
        s.savedId?.let { return onSaved(it) }
        val slots = s.result ?: return
        val data = engine.value?.data ?: return
        if (saving) return
        saving = true
        val id = newId()
        viewModelScope.launch {
            val name = s.main?.let { builtAroundName(displayName(data, it)) } ?: STRONG_TEAM_NAME
            val ok = try {
                store.update { teams -> listOf(Team(id, freeTeamName(name, teams.map { it.name }), slots, main = request(s).main)) + teams }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            // Before the team counts as saved: who leaves the page then must not lose them.
            if (ok && s.disliked.isNotEmpty()) onDislike(id, s.disliked)
            saving = false
            _ui.update { if (it.result == slots) it.copy(saveFailed = !ok, savedId = if (ok) id else null) else it }
            if (ok) {
                if (s.main != null) { changed = true; drafts?.save(null) }
                onSaved(id)
            }
        }
    }

    /** The page is on screen ([on]) or not: teams that are ready then need no message. */
    fun shown(main: String?, on: Boolean) = search.shown(main, on)

    override fun onCleared() = search.left(_ui.value.main)

    private companion object { const val MAIN = "buildMain"; /** Enough for the way there and back again. */ const val READY_KEPT = 12; const val FINISHING = "buildFinishing" }
}
