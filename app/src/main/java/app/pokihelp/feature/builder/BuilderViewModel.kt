package app.pokihelp.feature.builder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.key
import app.pokihelp.core.domain.builder.BuilderCheck
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.feature.teams.page.changeLine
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the builder shows. [request] is what it was asked; null only while nothing was. */
sealed interface BuilderUi {
    val request: BuilderRequest?

    /** The empty place the question is only about; null for the whole team. */
    val place: Int? get() = null

    /** Nothing asked yet, or the search was cancelled: the pop-up, with the cancelled [request] filled in. */
    data class Ask(override val request: BuilderRequest? = null) : BuilderUi

    /** Locks that contradict each other, or a style that needs more than the request allows: settled before any search. */
    data class Settle(override val request: BuilderRequest, val check: BuilderCheck) : BuilderUi

    /** Every part of every Pokémon is locked, so there is nothing to search. */
    data class AllLocked(override val request: BuilderRequest) : BuilderUi

    /** [before]: the answer "Keep looking" started from; Cancel goes back to it. */
    data class Working(override val request: BuilderRequest, val progress: BuilderProgress = BuilderProgress(0f), val before: BuilderUi? = null, override val place: Int? = null) : BuilderUi

    /**
     * The answer. [ticked]: places in [rows], the changes first and then what else could be done. [score]: the real score of exactly what is
     * ticked, null while it is worked out (or [scoreFailed]). [choosing]: the choice is being worked out again. [own]: the player's own Pokémon.
     * [place]: the question was "who fits here?" for this empty place, so the choice is the whole answer.
     */
    data class Done(
        override val request: BuilderRequest, val result: BuilderResult, val ticked: Set<Int>, val score: TeamScore?, val scoreFailed: Boolean = false,
        val choice: BuilderChoice? = result.choice, val choosing: Boolean = false, val own: OwnUi? = null, val teamChanged: Boolean = false, override val place: Int? = null,
    ) : BuilderUi {
        val rows: List<Change> get() = result.changes + result.more
        val chosen: List<Change> get() = rows.filterIndexed { i, _ -> i in ticked }
        /** The lines on what it beats and gives up are about all the changes and nothing else. */
        val asFound: Boolean get() = ticked == result.changes.indices.toSet()
    }

    /** Whole teams, for an empty team: one is [picked]. */
    data class Teams(override val request: BuilderRequest, val result: FinishedTeams, val picked: Int = 0, val teamChanged: Boolean = false) : BuilderUi

    data class Failed(override val request: BuilderRequest, override val place: Int? = null) : BuilderUi
}

internal const val SAME_AS_BETTER = "These are the changes Make the team better found too: they help most against the meta as well."

/** The player's own Pokémon: [verdict] null while it is worked out, or when that [failed]. */
data class OwnUi(val speciesId: String, val verdict: OwnVerdict? = null, val failed: Boolean = false)

/**
 * The builder's answers (one builder, task 3). One search at a time, on [dispatcher]; a new one or [cancel] stops the old one, and an answer
 * that comes too late is dropped. The request and the ticks are kept in [saved], so after the end of the process the same search runs again.
 * Nothing changes the team but [apply], in one step. [onDislike] gets a team species the player does not like, to be kept for this team.
 */
class BuilderViewModel(
    builder: Flow<TeamBuilder>,
    private val saved: SavedStateHandle = SavedStateHandle(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Gets what a search needs first, such as the sets of a longer top list. What fails or takes longer than [PREPARE_MS] is left out. */
    private val prepare: suspend (BuilderRequest) -> Unit = {},
    private val onDislike: (String) -> Unit = {},
) : ViewModel() {
    private val engine = builder.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _ui = MutableStateFlow<BuilderUi>(BuilderUi.Ask())
    val ui: StateFlow<BuilderUi> = _ui.asStateFlow()
    private var job: Job? = null
    private var scoring: Job? = null
    private var side: Job? = null // the choice or the own Pokémon: only the last question counts

    init {
        saved.get<String>(REQUEST)?.let(::requestFromJson)?.let { run(it, settled = saved.get<Boolean>(SETTLED) == true) }
    }

    /** The empty place the question is about, null for the whole team. */
    private var place: Int?
        get() = saved[PLACE]
        set(value) { saved[PLACE] = value }

    /**
     * Checks [request], then searches; with a [place], only for who fits there. What must be settled first shows as [BuilderUi.Settle]. A new
     * question: who was allowed to go for an earlier one is protected again.
     */
    fun start(request: BuilderRequest, place: Int? = null) {
        this.place = place
        fresh(request.copy(release = emptySet()), settled = false)
    }

    /** The player chose one of the two ways out of a style that needs more ([request] is that way out): it is not asked again. */
    fun settle(request: BuilderRequest) = fresh(request, settled = true)

    /** The same question for the team as it is now. */
    fun again(slots: List<TeamSlot>) { _ui.value.request?.let { start(it.copy(slots = slots), place?.takeIf { p -> slots.getOrNull(p)?.speciesId == null }) } }

    private fun fresh(request: BuilderRequest, settled: Boolean) {
        saved[OFF] = null
        saved[ON] = null
        run(request, settled)
    }

    private fun stopAll() { job?.cancel(); scoring?.cancel(); side?.cancel() }

    private fun run(request: BuilderRequest, settled: Boolean, before: BuilderUi? = null) {
        stopAll()
        saved[REQUEST] = request.toJson()
        saved[SETTLED] = settled
        val at = place
        if (at == null && allLocked(request)) { _ui.value = BuilderUi.AllLocked(request); return }
        _ui.value = BuilderUi.Working(request, before = before, place = at)
        job = viewModelScope.launch {
            val me = coroutineContext[Job]
            try { withTimeoutOrNull(PREPARE_MS) { prepare(request) } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* the sets held are used */ }
            val next = attempt { b ->
                val check = b.check(request)
                if (check.conflicts.isNotEmpty() || check.style != null && !settled) return@attempt BuilderUi.Settle(request, check)
                val cancel = { ensureActive() }
                val progress = { p: BuilderProgress -> _ui.update { u -> if (u is BuilderUi.Working && me?.isActive == true) u.copy(progress = p) else u } }
                if (at != null) forPlace(b, request, at, cancel)
                else if (request.task == BuilderTask.AROUND || request.slots.none { it.speciesId != null }) BuilderUi.Teams(request, betterTeams((before as? BuilderUi.Teams)?.result, b.finish(request, cancel, progress)))
                else done(request, sameAsBetter(request, betterOf((before as? BuilderUi.Done)?.result, b.improve(request, cancel, progress))))
            } ?: before ?: BuilderUi.Failed(request, at)
            _ui.value = next
            if (next is BuilderUi.Done && next.score == null) rescore()
        }
    }

    /** What "Make the team better" last found, and for which team. */
    private var better: Pair<List<TeamSlot>, Set<String>>? = null

    /** "Beat the meta" that ends where "Make the team better" did says so: two buttons with one answer look broken otherwise. */
    private fun sameAsBetter(request: BuilderRequest, r: BuilderResult): BuilderResult {
        val found = r.changes.mapTo(HashSet()) { it.key }
        if (request.task == BuilderTask.BETTER) better = request.slots to found
        val same = request.task == BuilderTask.META && found.isNotEmpty() && better?.let { it.first == request.slots && it.second == found } == true
        return if (same) r.copy(verdict = SAME_AS_BETTER) else r
    }

    /** [work] with the builder off the main thread; null when it failed. */
    private suspend fun <T : Any> attempt(work: suspend CoroutineScope.(TeamBuilder) -> T): T? = try {
        val b = engine.filterNotNull().first()
        withContext(dispatcher) { work(b) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Who fits in the empty place [at]: the three-part choice, over the team as it is. */
    private fun forPlace(b: TeamBuilder, request: BuilderRequest, at: Int, cancel: () -> Unit): BuilderUi.Done {
        val choice = b.choose(request, at, cancel)
        val score = b.scoreOf(request.slots, emptyList(), cancel)
        val r = BuilderResult(request, score, score, emptyList(), emptyList(), emptyList(), choice = choice, timedOut = choice.timedOut)
        return BuilderUi.Done(request, r, emptySet(), score, place = at)
    }

    /** The answer with the ticks as they were left: found again by their words. */
    private fun done(request: BuilderRequest, r: BuilderResult): BuilderUi.Done {
        val off = saved.get<ArrayList<String>>(OFF).orEmpty()
        val on = saved.get<ArrayList<String>>(ON).orEmpty()
        val ticked = r.changes.indices.filter { changeLine(r.changes[it]) !in off } + r.more.indices.filter { changeLine(r.more[it]) in on }.map { it + r.changes.size }
        return withTicks(BuilderUi.Done(request, r, emptySet(), null), ticked.toSet())
    }

    /** The score is known without work when all changes are ticked, or nothing is. */
    private fun withTicks(d: BuilderUi.Done, ticked: Set<Int>): BuilderUi.Done {
        val next = d.copy(ticked = ticked, scoreFailed = false)
        return next.copy(score = if (ticked.isEmpty()) d.result.before else if (next.asFound) d.result.after else null)
    }

    /** Ticks the change in place [index] of [BuilderUi.Done.rows] on or off. The old score goes at once; the real one of what is left follows. */
    fun tick(index: Int) {
        val d = _ui.value as? BuilderUi.Done ?: return
        if (index !in d.rows.indices) return
        retick(d, if (index in d.ticked) d.ticked - index else d.ticked + index)
    }

    private fun retick(d: BuilderUi.Done, ticked: Set<Int>) {
        val n = d.result.changes.size
        saved[OFF] = ArrayList(d.result.changes.filterIndexed { i, _ -> i !in ticked }.map(::changeLine))
        saved[ON] = ArrayList(d.result.more.filterIndexed { i, _ -> i + n in ticked }.map(::changeLine))
        val next = withTicks(d, ticked)
        _ui.value = next
        scoring?.cancel()
        if (next.score == null) rescore()
    }

    private fun rescore() {
        val d = _ui.value as? BuilderUi.Done ?: return
        scoring?.cancel()
        scoring = viewModelScope.launch {
            val score = attempt { it.scoreOf(d.request.slots, d.chosen) { ensureActive() } }
            onDone { if (it.ticked == d.ticked) it.copy(score = score, scoreFailed = score == null) else it }
        }
    }

    private fun onDone(change: (BuilderUi.Done) -> BuilderUi.Done) = _ui.update { if (it is BuilderUi.Done) change(it) else it }

    /** Takes [speciesId] out of the choice; the next one takes its place. [NotForMe.DISLIKE] is kept for this team, the others count for this search: after [NotForMe.NOT_OWNED] only owned ones are offered. */
    fun notForMe(speciesId: String, why: NotForMe) {
        val d = _ui.value as? BuilderUi.Done ?: return
        if (why == NotForMe.DISLIKE) onDislike(speciesId)
        val request = d.request.copy(exclude = d.request.exclude + speciesId, ownedOnly = d.request.ownedOnly || why == NotForMe.NOT_OWNED)
        saved[REQUEST] = request.toJson()
        val old = d.choice
        val gone = (listOfNotNull(old?.best) + old?.alsoGood.orEmpty()).firstOrNull { it.speciesId == speciesId }
        val left = old?.let { c -> (listOfNotNull(c.best) + c.alsoGood).filter { it.speciesId != speciesId && (it.owned || !request.ownedOnly) } }
        onDone { it.copy(request = request, choice = old?.copy(best = left?.firstOrNull(), alsoGood = left.orEmpty().drop(1)), own = null) }
        // A change that would bring it in is no longer ticked.
        val now = _ui.value as? BuilderUi.Done ?: return
        val without = now.ticked.filterTo(HashSet()) { i -> now.rows[i].let { c -> c.apply(request.slots.getOrElse(c.slot) { TeamSlot() }).speciesId != speciesId || request.slots.getOrNull(c.slot)?.speciesId == speciesId } }
        if (without != now.ticked) retick(now, without)
        if (old != null) choose(gone?.place)
    }

    /** Works out the choice for [place] with everything left out so far. What is shown stays until the new one is there. */
    private fun choose(place: Int?) {
        val d = _ui.value as? BuilderUi.Done ?: return
        side?.cancel()
        onDone { it.copy(choosing = true) }
        side = viewModelScope.launch {
            val choice = attempt { it.choose(d.request, place) { ensureActive() } }
            onDone { it.copy(choice = choice ?: it.choice, choosing = false) }
        }
    }

    /** What the builder says about the player's own [speciesId]. */
    fun own(speciesId: String) {
        val d = _ui.value as? BuilderUi.Done ?: return
        side?.cancel()
        onDone { it.copy(own = OwnUi(speciesId), choosing = false) }
        side = viewModelScope.launch {
            val verdict = attempt { it.ownChoice(d.request, speciesId, d.place ?: d.choice?.best?.place) { ensureActive() } }
            onDone { if (it.own?.speciesId == speciesId) it.copy(own = OwnUi(speciesId, verdict, failed = verdict == null)) else it }
        }
    }

    /** Closes the own Pokémon; [better]: "See better fits" shows the choice for its place. */
    fun closeOwn(better: Boolean = false) {
        val d = _ui.value as? BuilderUi.Done ?: return
        val place = d.own?.verdict?.place
        side?.cancel()
        onDone { it.copy(own = null, choosing = false) }
        if (better && d.choice == null) choose(place)
    }

    /** Which of the finished teams is chosen. */
    fun pickTeam(index: Int) = _ui.update { if (it is BuilderUi.Teams && index in it.result.teams.indices) it.copy(picked = index) else it }

    /** Searches on from what is known; a worse answer never replaces a better one. */
    fun keepLooking() {
        val now = _ui.value
        val request = now.request ?: return
        if (now is BuilderUi.Working || now is BuilderUi.Settle || now is BuilderUi.Ask) return
        run(request, settled = true, before = now.takeIf { it is BuilderUi.Done || it is BuilderUi.Teams })
    }

    /** Stops the search: back to the answer "Keep looking" started from, else to the question. One about a single place or Pokémon had no pop-up. */
    fun cancel() {
        val now = _ui.value
        val before = (now as? BuilderUi.Working)?.before
        stopAll()
        if (before == null) forget(now.request?.takeIf { place == null && it.onlySlot == null }) else {
            _ui.value = before
            if (before is BuilderUi.Done && before.score == null) rescore()
        }
    }

    /** Leaves the builder: nothing is kept and nothing is asked. */
    fun close() { stopAll(); forget() }

    private fun forget(asked: BuilderRequest? = null) {
        listOf(REQUEST, OFF, ON, SETTLED, PLACE).forEach { saved.remove<Any>(it) }
        _ui.value = BuilderUi.Ask(asked)
    }

    /** The team with exactly what is ticked, or the finished team that is picked; empty when there is no answer. */
    fun chosen(): List<TeamSlot> = when (val u = _ui.value) {
        is BuilderUi.Done -> applyChanges(u.request.slots, u.chosen)
        is BuilderUi.Teams -> u.result.teams.getOrNull(u.picked)?.slots.orEmpty()
        else -> emptyList()
    }

    /**
     * Gives [slots] to [set] once, so one Undo takes everything back, and closes the answer. When the [current] team is no longer the one it was
     * worked out for, nothing is applied, the page says so, and this is false.
     */
    fun apply(current: List<TeamSlot>, slots: List<TeamSlot> = chosen(), set: (List<TeamSlot>) -> Unit): Boolean {
        val now = _ui.value
        val asked = now.request?.slots ?: return false
        if (slots.isEmpty() || now !is BuilderUi.Done && now !is BuilderUi.Teams) return false
        if (!sameTeam(asked, current)) {
            _ui.value = when (now) { is BuilderUi.Done -> now.copy(teamChanged = true, own = null); is BuilderUi.Teams -> now.copy(teamChanged = true); else -> now }
            return false
        }
        stopAll()
        forget()
        set(slots)
        return true
    }

    private companion object {
        const val REQUEST = "builderRequest"
        const val SETTLED = "builderSettled"
        const val OFF = "builderOff"
        const val ON = "builderOn"
        const val PLACE = "builderPlace"
        const val PREPARE_MS = 8000L
    }
}

/** Of two answers to one question the one that scores higher: "Keep looking" never loses what was found before. */
internal fun betterOf(old: BuilderResult?, new: BuilderResult): BuilderResult =
    if (old == null || new.after.total >= old.after.total - 1e-9) new else old.copy(timedOut = new.timedOut)

internal fun betterTeams(old: FinishedTeams?, new: FinishedTeams): FinishedTeams {
    fun top(t: FinishedTeams) = t.teams.maxOfOrNull { it.score.total } ?: -1.0
    return if (old == null || top(new) >= top(old) - 1e-9) new else old.copy(timedOut = new.timedOut)
}

/** [now] is the team that was [asked] about: the same Pokémon and sets, and no lock the search did not know. New locks set in the pop-up are fine. */
internal fun sameTeam(asked: List<TeamSlot>, now: List<TeamSlot>): Boolean {
    fun bare(s: TeamSlot) = s.copy(keep = emptySet(), locks = SlotLocks.NONE)
    fun filled(l: List<TeamSlot>) = l.dropLastWhile { it.speciesId == null }
    val a = filled(asked)
    val b = filled(now)
    return a.size == b.size && a.indices.all { bare(a[it]) == bare(b[it]) && lockedParts(b[it]).all { p -> p in lockedParts(a[it]) } }
}
