package app.pokihelp.feature.tracker

import app.pokihelp.feature.calc.CalcInputs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.pro.BattleEngine
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.PROTECT_MOVES
import app.pokihelp.core.domain.pro.SetInference
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.TurnIdea
import app.pokihelp.core.domain.pro.infer.DefaultSetInference
import app.pokihelp.feature.battle.filledCount
import app.pokihelp.feature.battle.leadCount
import app.pokihelp.feature.battle.pickCount
import app.pokihelp.feature.battle.sixSlots
import app.pokihelp.feature.ranked.CapOutcome
import app.pokihelp.feature.ranked.FULL_TOO_OLD
import app.pokihelp.feature.ranked.capOutcome
import app.pokihelp.feature.teams.slotWithSpecies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.coroutineContext
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.abilityShares

/**
 * One of theirs: the belief, whether the current game's logs stopped fitting ([Belief.misfitAt], so the card's note and the
 * sheet's guesses come from the same belief), and its Speed now and with no boosts;
 * [speedEarlier] is the latter as the games before the running one left it, null in the first game.
 */
data class OppRead(val belief: Belief, val misfit: Boolean, val speedNow: SpeedRange, val speedBase: SpeedRange, val speedEarlier: SpeedRange? = null) {
    // Grouping up to 1,000 sets is too slow for every redraw: once per belief.
    val itemShares: List<Weighted<String?>> by lazy { belief.itemShares() }
    val abilityShares: List<Weighted<String>> by lazy { belief.abilityShares() }
    /** The sheet's "many sets are still possible" note. Not under a misfit: there no usual set fits, and the misfit note says so. */
    val hardToRead: Boolean get() = !misfit && belief.sets.maxOf { it.p } < HARD_TO_READ
}

/** The session and its replay, worked out at once on every change (cheap and pure); [read] is null when the log can't be replayed. */
class Current(val session: TrackerSession, val read: TrackerRead?)

/** Beliefs for [session] (the log they were worked out for). [error]: the engine failed. */
class BeliefState(val session: TrackerSession, val opp: Map<Int, OppRead>?, val engine: BattleEngine?, val error: Boolean = false)

/**
 * What the screen draws: the current session and replay, plus the latest beliefs. [stale]: the beliefs are from an earlier log and
 * are being worked out again.
 */
data class TrackerState(val session: TrackerSession, val read: TrackerRead, val opp: Map<Int, OppRead>?, val engine: BattleEngine?,
                        val error: Boolean = false, val stale: Boolean = false)

/** Live numbers for one position: [session] is what they were worked out for; names come from [mineAt]/[theirsAt]/[bench] of the same moment. */
data class LiveState(val session: TrackerSession, val view: BattleView, val mineAt: List<Int?>, val theirsAt: List<Int?>, val bench: List<Int>,
                     val matchups: List<LiveMatchup>?, val error: Boolean = false)

sealed interface IdeasState {
    data object Closed : IdeasState
    data object Working : IdeasState
    /** [live] holds the position and names the ideas were worked out for. */
    data class Ready(val live: LiveState, val ideas: List<TurnIdea>) : IdeasState
    data object Failed : IdeasState
}

/** The Suggested bring from the brain; [note] says why there is none. */
data class PlanState(val plan: BringPlan?, val note: String?)

/** A best-of-1 match just saved: the battle as it ended, and the fresh session [nextId] that set up starts over with. */
data class SavedResult(val nextId: String, val battle: TrackerSession, val result: MatchResult, val matchId: String)

/** End game save: [ConfirmDrop] = the log is full and saving removes the oldest match. After a finished save it is [Idle]: the game has its result. */
sealed interface EndState {
    data object Idle : EndState
    data object Saving : EndState
    data object ConfirmDrop : EndState
    data class Failed(val message: String) : EndState
}

const val ENGINE_ERROR = "Numbers are unavailable right now. Logging still works."
const val BROKEN_LOG = "This battle's log couldn't be read. End it to start a new one."
const val SAVE_FAILED = "Couldn't save the battle on this phone. It stays open here."
/** Taps on Next turn closer than this count once (a double tap under pressure). Undo has no gap: two quick undos are two. */
const val TAP_GAP_MS = 400L

/**
 * The battle tracker (spec 8.4, 8.5). The session is the single source: every change replays it at once and saves it; beliefs,
 * live numbers and turn ideas follow on [Dispatchers.Default], latest only, each tagged with the session they belong to.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModel(
    /** The game data the screen opened with; the screen draws with it too, so a data update can't split them. */
    val data: GameData,
    val teams: Flow<List<Team>>,
    private val brains: Flow<TeamBrain>,
    val usage: Flow<UsageFile?>,
    private val appFormat: Flow<BattleFormat>,
    private val store: TrackerStore,
    private val matches: MatchLogStore,
    private val saveScope: CoroutineScope,
    private val routeTeamId: String?,
    private val engineFor: (UsageFormat?) -> BattleEngine = { BattleEngines.create(data, it) },
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    /** Where the engine and brain work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val compute: CoroutineDispatcher = Dispatchers.Default,
    /** MetaRepository.bestUsageFlow: live sets when usable; null reads [usage], the Smogon file, alone. */
    best: Flow<BestUsagePair>? = null,
) : ViewModel() {
    /** The usage the guesses and the source line read, for both formats. */
    val bestUsage: Flow<BestUsagePair> = best ?: usage.map { it.asBestPair() }

    val load = MutableStateFlow<TrackerLoad?>(null)
    val current = MutableStateFlow<Current?>(null)
    /** "Battle in progress: Resume / End" after a restart (spec 10). */
    val resumePrompt = MutableStateFlow(false)
    /** A one-off line for the screen (paste notes, save results). */
    val message = MutableStateFlow<String?>(null)
    /** The best-of-1 match just saved, for the sheet that says so: set up is already behind it. Null again once that sheet is closed. */
    val lastResult = MutableStateFlow<SavedResult?>(null)
    val ideasOpen = MutableStateFlow(false)
    val endState = MutableStateFlow<EndState>(EndState.Idle)
    /** The End game sheet is open; its answers stay in it until the save worked. */
    val ending = MutableStateFlow(false)
    private val saveLock = Mutex()
    private var lastTurnTap = Long.MIN_VALUE / 2
    /** The rating of the newest match that has one, for End game to start with. */
    val lastRating: Flow<Int?> = combine(matches.state, current.map { it?.session?.format }.distinctUntilChanged()) { m, f ->
        m.matches.filter { it.rating != null && (f == null || it.format == f) }.maxByOrNull { it.at }?.rating
    }
    /** The app's format, kept current so ending a battle starts the next one in it. */
    private var formatNow = BattleFormat.DOUBLES
    /** A number in a Pokémon's HP field, not logged yet: it may be on the way to another number (null = emptied). */
    private var typed: Pair<Ref, Int?>? = null
    /** An unreadable stored battle is kept until the user starts a new one (or ends it). */
    private var keepUnreadable = false
    @Volatile private var lastEngine: BattleEngine? = null

    val session: TrackerSession? get() = current.value?.session

    init {
        viewModelScope.launch {
            val l = store.session.first()
            val stored = l.session
            keepUnreadable = l.unreadable
            formatNow = appFormat.first()
            launch { appFormat.collect { formatNow = it } }
            setSession(stored ?: fresh(formatNow))
            resumePrompt.value = stored != null && stored.stage != TrackerStage.SETUP
            load.value = l
            // From a team's "Track a battle": that team, unless a battle is already past set up.
            if (stored == null || stored.stage == TrackerStage.SETUP) routeTeamId?.let { id ->
                teams.first().firstOrNull { it.id == id }?.takeIf { it.id != session?.teamId }?.let(::onTeam)
            }
        }
    }

    private fun dropUnreadable() {
        keepUnreadable = false
        load.value = load.value?.copy(unreadable = false)
    }

    private fun fresh(format: BattleFormat) = TrackerSession(id = newId(), startedAt = now(), format = format)

    private fun setSession(s: TrackerSession) {
        current.value = Current(s, try { readSession(s, data) } catch (e: Exception) { null })
    }

    private fun edit(change: (TrackerSession) -> TrackerSession) {
        val s = session ?: return
        val next = change(s)
        if (next == s) return
        setSession(next)
        persist()
    }

    /** Saves the latest session; never after a failed read (TeamsStore rule). Runs on the app scope so leaving the screen can't drop it. */
    private fun persist(clear: Boolean = false) {
        if (load.value?.error != false || keepUnreadable) return
        saveScope.launch {
            val ok = saveLock.withLock { store.save(if (clear) null else session) }
            if (!ok) message.value = SAVE_FAILED
        }
    }

    private val engines: Flow<BattleEngine> = combine(bestUsage, current.map { it?.session?.format }.distinctUntilChanged()) { b, f ->
        b.of(f != BattleFormat.SINGLES).format
    }.distinctUntilChanged().map { engineFor(it) }

    private val cache = HashMap<String, Cached>()
    private class Cached(val engine: BattleEngine, val obs: List<Observation>, val belief: Belief)

    val beliefs: StateFlow<BeliefState?> = combine(current, engines) { c, e -> c to e }
        .mapLatest { (c, e) ->
            lastEngine = e
            val read = c?.read ?: return@mapLatest null
            withContext(compute) {
                try {
                    BeliefState(c.session, beliefs(c.session, read, e), e)
                } catch (x: CancellationException) {
                    throw x
                } catch (x: Exception) {
                    BeliefState(c.session, null, null, error = true)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private suspend fun beliefs(s: TrackerSession, read: TrackerRead, engine: BattleEngine): Map<Int, OppRead> {
        val ctx = coroutineContext
        val cancel = { ctx.ensureActive() }
        val inf = engine.inference
        val field = read.fieldState(s.doubles)
        val base = field.copy(theirTailwind = false, trickRoom = false)
        return s.oppPreview.withIndex().mapNotNull { (j, sp) ->
            sp ?: return@mapNotNull null
            // Kept under its own key: it doesn't change while this game runs, and the belief of now goes on from its own last one.
            val earlier = if (read.earlierSpeedSeen(j)) fold(engine, inf, sp, read.observations[j].take(read.gameStart[j]), cancel, key = "$sp earlier") else null
            val belief = fold(engine, inf, sp, read.observations[j], cancel)
            val m = read.theirs[j]
            val now = if (m.active) inf.speed(belief, theirStateOf(m, field), field) else inf.speed(belief, TheirSpeedState(), base)
            // Only this game's logs can be undone, so only they raise the misfit note.
            j to OppRead(belief, belief.misfitAt.any { it >= read.gameStart[j] }, now, inf.speed(belief, TheirSpeedState(), base), earlier?.let { inf.speed(it, TheirSpeedState(), base) })
        }.toMap()
    }

    private fun fold(engine: BattleEngine, inf: SetInference, species: String, obs: List<Observation>, cancel: () -> Unit, key: String = species): Belief {
        val c = synchronized(cache) { cache[key] }?.takeIf { it.engine === engine && obs.size >= it.obs.size && obs.subList(0, it.obs.size) == it.obs }
        val fast = inf as? DefaultSetInference
        var b = c?.belief ?: fast?.prior(species, cancel) ?: inf.prior(species)
        for (k in (c?.obs?.size ?: 0) until obs.size) {
            cancel()
            b = fast?.update(b, obs[k], cancel) ?: inf.update(b, obs[k])
        }
        synchronized(cache) { cache[key] = Cached(engine, obs.toList(), b) }
        return b
    }

    /** The screen's state: always the current session and replay, with the latest beliefs (stale ones flagged). */
    fun stateOf(c: Current?, b: BeliefState?): TrackerState? {
        val read = c?.read ?: return null
        val match = b?.takeIf { it.session.oppPreview == c.session.oppPreview && it.session.format == c.session.format }
        return TrackerState(c.session, read, match?.opp, match?.engine, match?.error == true, stale = b?.session != c.session)
    }

    val live: StateFlow<LiveState?> = combine(current, beliefs) { c, b -> c to b }.transformLatest { (c, b) ->
        val s = c?.session?.takeIf { it.stage == TrackerStage.BATTLE } ?: return@transformLatest emit(null)
        val read = c.read ?: return@transformLatest emit(null)
        // Beliefs for an earlier log: keep the last numbers on screen (marked stale there) until these catch up.
        if (b?.session != s) return@transformLatest
        val opp = b.opp ?: return@transformLatest emit(null)
        val engine = b.engine
        emit(
            try {
                val live = liveView(s, read, opp)
                live.copy(matchups = engine?.let { e -> withContext(compute) { e.matchups(live.view) } }, error = engine == null)
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                null
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ideas: StateFlow<IdeasState> = combine(current, beliefs, ideasOpen) { c, b, open -> Triple(c, b, open) }.transformLatest { (c, b, open) ->
        if (!open) return@transformLatest emit(IdeasState.Closed)
        val s = c?.session?.takeIf { it.stage == TrackerStage.BATTLE } ?: return@transformLatest emit(IdeasState.Closed)
        val read = c.read ?: return@transformLatest emit(IdeasState.Failed)
        if (b?.session != s) return@transformLatest // stale ideas stay, hidden on screen until the new ones are there
        val opp = b.opp ?: return@transformLatest emit(IdeasState.Failed)
        val engine = b.engine ?: return@transformLatest emit(IdeasState.Failed)
        emit(
            try {
                val live = liveView(s, read, opp)
                IdeasState.Ready(live, withContext(compute) { engine.turnIdeas(live.view, 3) { ensureActive() } })
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                IdeasState.Failed
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdeasState.Closed)

    val plan: StateFlow<PlanState?> = combine(
        current.map { c -> c?.session?.takeIf { it.stage == TrackerStage.PREVIEW }?.let { Triple(it.slots, it.oppPreview, it.doubles) } }.distinctUntilChanged(), brains,
    ) { k, b -> k to b }
        .mapLatest { (k, brain) ->
            val (slots, preview, doubles) = k ?: return@mapLatest null
            if (brain.context.doubles != doubles) return@mapLatest PlanState(null, "Suggested picks follow the app's format. Switch it to ${if (doubles) "Doubles" else "Singles"} to see them.")
            if (preview.all { it == null }) return@mapLatest PlanState(null, null) // nobody to plan against
            val opp = preview.filterNotNull().mapNotNull { data.speciesById[it] }.map { slotWithSpecies(TeamSlot(), it) }
            try {
                val p = withContext(compute) { brain.bringFour(sixSlots(slots), opp) { ensureActive() } }
                // The plan fills the picks while none are made yet (spec 8.4: defaults from the plan).
                edit { s -> if (s.stage == TrackerStage.PREVIEW && s.game.myBrought.isEmpty()) s.withGame { it.copy(myBrought = p.bring, myLeads = p.lead) } else s }
                PlanState(p, null)
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                PlanState(null, app.pokihelp.feature.teams.brainui.UNAVAILABLE)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Resume prompt
    fun onResume() { resumePrompt.value = false }
    /** "End" on the battle in progress: a running game opens its End game sheet; before the first turn there is nothing to save. */
    fun onEndFromResume() {
        val s = session ?: return
        if (s.stage == TrackerStage.BATTLE) { onResume(); if (s.game.result == null) onEnding(true) } else onDiscard()
    }
    fun onEnding(open: Boolean) {
        onEndHandled()
        ending.value = open
    }
    fun onDiscard() {
        lastResult.value = null
        resumePrompt.value = false
        ideasOpen.value = false
        ending.value = false
        dropUnreadable()
        typed = null
        setSession(fresh(formatNow))
        persist(clear = true)
    }

    // Set up
    fun onTeam(team: Team) = setUp { it.copy(teamId = team.id, teamName = team.name, slots = sixSlots(team.slots)) }
    fun onFormat(doubles: Boolean) = setUp { it.copy(format = if (doubles) BattleFormat.DOUBLES else BattleFormat.SINGLES) }
    fun onOpponent(index: Int, speciesId: String?) = setUp { s ->
        s.copy(oppPreview = s.oppPreview.toMutableList().also { it[index] = speciesId }, oppFacts = s.oppFacts.filterNot { factRef(it)?.index == index })
    }
    fun onClearOpponents() = setUp { it.copy(oppPreview = List(6) { null }, oppFacts = emptyList()) }
    fun onPaste(r: PasteResult) {
        val change = { s: TrackerSession -> withPasted(s, r, data) }
        if (session?.stage == TrackerStage.SETUP) setUp(change) else edit(change)
    }
    /** A set-up change. Picks made in preview were for the old team, format or preview: they go when one of those changes,
     *  so the plan can fill them again. */
    private fun setUp(change: (TrackerSession) -> TrackerSession) = edit { s ->
        val n = change(s)
        if (n.games.isEmpty() || (n.slots == s.slots && n.format == s.format && n.oppPreview == s.oppPreview)) n
        else n.withGame { it.copy(myBrought = emptyList(), myLeads = emptyList(), oppLeads = emptyList()) }
    }
    fun onBestOf3(on: Boolean) = edit { it.copy(bestOf3 = on) }
    fun onSetName(name: String) = edit { it.copy(setName = name.take(40)) }

    /** Their six may still be empty: they are added as they come in. */
    fun canStart(s: TrackerSession): Boolean = filledCount(s.slots) >= pickCount(s.doubles)
    fun onStart() {
        val s = session ?: return
        if (!canStart(s)) return
        dropUnreadable() // a new battle replaces an unreadable one
        lastResult.value = null
        edit { it.copy(stage = TrackerStage.PREVIEW, startedAt = now(), setId = if (it.bestOf3) it.setId ?: newId() else null) }
    }

    // Preview
    fun onToggleBring(slot: Int) = edit { s ->
        s.withGame { g ->
            if (slot in g.myBrought) g.copy(myBrought = g.myBrought - slot, myLeads = g.myLeads - slot)
            else if (g.myBrought.size < pickCount(s.doubles)) g.copy(myBrought = g.myBrought + slot) else g
        }
    }
    fun onToggleLead(slot: Int) = edit { s ->
        s.withGame { g ->
            when {
                slot in g.myLeads -> g.copy(myLeads = g.myLeads - slot)
                g.myLeads.size >= leadCount(s.doubles) -> g
                slot in g.myBrought -> g.copy(myLeads = g.myLeads + slot)
                g.myBrought.size < pickCount(s.doubles) -> g.copy(myBrought = g.myBrought + slot, myLeads = g.myLeads + slot)
                else -> g
            }
        }
    }
    fun onTheirLead(index: Int) = edit { s ->
        s.withGame { g -> if (index in g.oppLeads) g.copy(oppLeads = g.oppLeads - index) else if (g.oppLeads.size < theirLeadCount(s)) g.copy(oppLeads = g.oppLeads + index) else g }
    }
    fun onUsePlan(p: BringPlan) = edit { s -> s.withGame { it.copy(myBrought = p.bring, myLeads = p.lead) } }
    /** Their leads are seen at the start of every battle: asking for them now saves the "log a Switch" taps on turn 1. */
    fun theirLeadCount(s: TrackerSession) = minOf(positions(s.doubles), s.oppPreview.count { it != null })
    fun canBattle(s: TrackerSession) = s.game.myBrought.size == pickCount(s.doubles) && s.game.myLeads.size == leadCount(s.doubles) &&
        s.game.oppLeads.size == theirLeadCount(s)
    /** Starts the game; its match id is fixed now, so saving it twice can only replace, never duplicate. */
    fun onBattle() = edit { s -> if (canBattle(s)) s.copy(stage = TrackerStage.BATTLE).withGame { it.copy(matchId = it.matchId ?: newId()) } else s }
    fun onBackToSetup() {
        lastResult.value = null
        edit { it.copy(stage = TrackerStage.SETUP) }
    }

    // Battle
    fun log(e: LoggedEvent) {
        commitTyped()
        edit { it.log(e) }
    }
    fun onNextTurn() {
        val t = clock()
        if (t - lastTurnTap < TAP_GAP_MS) return
        lastTurnTap = t
        commitTyped()
        edit { it.nextTurn() }
    }
    fun onUndo() {
        commitTyped()
        edit { it.undo() }
    }
    /** The entry at [index] of [turn] (from 0) becomes [e], or goes when null; everything after it is replayed. */
    fun onChangeEntry(turn: Int, index: Int, e: LoggedEvent?) {
        commitTyped()
        edit { it.changeEntry(turn, index, e) }
    }
    /** One of theirs that was not in the preview takes an empty place; its index, or null when there is none. */
    fun onAddFoe(speciesId: String): Int? {
        val s = session ?: return null
        s.oppPreview.indexOf(speciesId).takeIf { it >= 0 }?.let { return it }
        val at = s.oppPreview.indexOf(null).takeIf { it >= 0 } ?: return null
        edit { it.copy(oppPreview = it.oppPreview.toMutableList().also { l -> l[at] = speciesId }) }
        return at
    }
    fun onIdeas(open: Boolean) { ideasOpen.value = open }

    /** HP set to a value (a chip, a stepper); repeated edits on one Pokémon are one log. */
    fun setHp(ref: Ref, hp: Int) {
        if (typed?.first == ref) typed = null // replaced by this value
        log(LoggedEvent.Hp(ref, hp))
    }
    /**
     * A Pokémon's HP field as it is typed ([hp] null = emptied). The number waits for [commitTyped], so "100" never passes through
     * 1% and "05" never faints it on the way; an emptied field logs nothing.
     */
    fun typeHp(ref: Ref, hp: Int?) {
        if (typed != null && typed?.first != ref) commitTyped()
        typed = ref to hp
    }
    /** Logs the number in the field: when it loses focus or the sheet closes, the app stops, and before any other log, turn or save. */
    fun commitTyped() {
        val (ref, hp) = typed ?: return
        typed = null
        if (hp != null && hp != monOf(ref)?.hp) edit { it.log(LoggedEvent.Hp(ref, hp)) }
    }
    fun stepStage(ref: Ref, stat: String, delta: Int) {
        val m = monOf(ref) ?: return
        log(LoggedEvent.Stage(ref, stat, (m.stage(stat) + delta).coerceIn(-6, 6)))
    }
    private fun monOf(ref: Ref): MonNow? = current.value?.read?.let { r -> (if (ref.mine) r.mine else r.theirs).getOrNull(ref.index) }

    /**
     * Saves the game to the match log under its fixed id, once: a second call while saving does nothing, and a retry replaces.
     * The write runs on the app scope and can't be cancelled by leaving the screen. A full log asks first ([EndState.ConfirmDrop]).
     */
    fun onEndGame(result: MatchResult, note: String, rating: Int? = null, dropOldest: Boolean = false) {
        if (endState.value == EndState.Saving) return
        commitTyped()
        val c = current.value ?: return
        val read = c.read ?: return
        val s = c.session
        if (s.stage != TrackerStage.BATTLE || s.game.result != null) return // already saved
        val id = s.game.matchId ?: newId().also { mid -> edit { it.withGame { g -> g.copy(matchId = mid) } } }
        endState.value = EndState.Saving
        saveScope.launch {
            withContext(NonCancellable) {
              try {
                val speeds = lastEngine?.let { e ->
                    try { withContext(compute) { beliefs(s, read, e) }.mapValues { it.value.speedBase } } catch (x: Exception) { null }
                }.orEmpty()
                val record = matchRecordOf(s, read, speeds, result, note, id, now(), rating)
                val log = matches.state.first()
                val outcome = if (log.error) null else capOutcome(log.matches, log.unreadable, record)
                when {
                    outcome == CapOutcome.TOO_OLD -> endState.value = EndState.Failed(FULL_TOO_OLD)
                    outcome == CapOutcome.DROPS_OLDEST && !dropOldest -> endState.value = EndState.ConfirmDrop
                    !matches.update { list -> list.filterNot { it.id == record.id } + record } -> endState.value = EndState.Failed("Couldn't save to the match log. Try again.")
                    else -> {
                        ideasOpen.value = false
                        // The battle may have been ended meanwhile; only the game that was saved is marked.
                        if (session?.id == s.id && session?.gameNumber == s.gameNumber) {
                            if (s.bestOf3) {
                                edit { it.withGame { g -> g.copy(result = result, note = note.trim(), matchId = record.id) } }
                            } else {
                                val next = fresh(s.format)
                                setSession(next)
                                lastResult.value = SavedResult(next.id, s, result, record.id)
                                persist(clear = true)
                            }
                            if (outcome == CapOutcome.DROPS_OLDEST) message.value = "Your oldest match was removed."
                        }
                        ending.value = false
                        endState.value = EndState.Idle
                    }
                }
              } catch (x: Exception) { // never stuck on "Saving"
                endState.value = EndState.Failed("Couldn't save to the match log. Try again.")
              }
            }
        }
    }
    fun onEndHandled() { if (endState.value != EndState.Saving) endState.value = EndState.Idle }

    fun onNextGame() = edit { s -> if (s.game.result == null) s else s.copy(games = s.games + GameLog(), stage = TrackerStage.PREVIEW) }
    /** The set is over: its games are in the match log, so the battle goes and set up starts over. */
    fun onEndSet() {
        val s = session ?: return
        ideasOpen.value = false
        setSession(fresh(s.format))
        persist(clear = true)
    }
    /** The sheet about the last saved game was closed. */
    fun onResultShown() { lastResult.value = null }
    /** What the battle page does. */
    fun calls(onOpenCalc: (CalcInputs) -> Unit): TrackerCalls = object : TrackerCalls {
        override fun log(e: LoggedEvent) = this@TrackerViewModel.log(e)
        override fun nextTurn() = onNextTurn()
        override fun undo() = onUndo()
        override fun change(turn: Int, index: Int, e: LoggedEvent?) = onChangeEntry(turn, index, e)
        override fun setHp(r: Ref, hp: Int) = this@TrackerViewModel.setHp(r, hp)
        override fun typeHp(r: Ref, hp: Int?) = this@TrackerViewModel.typeHp(r, hp)
        override fun commitTyped() = this@TrackerViewModel.commitTyped()
        override fun stepStage(r: Ref, stat: String, delta: Int) = this@TrackerViewModel.stepStage(r, stat, delta)
        override fun addFoe(speciesId: String) = onAddFoe(speciesId)
        override fun paste(r: PasteResult) = onPaste(r)
        override fun ideas(open: Boolean) = onIdeas(open)
        override fun discard() = onDiscard()
        override fun openCalc(inputs: CalcInputs) = onOpenCalc(inputs)
    }
    override fun onCleared() = commitTyped() // saved on the app scope

    fun onMessageShown() { message.value = null }
}

/** The engine's view of the current position (spec 5.7): actives by position, my bench, field and turn. */
fun liveView(s: TrackerSession, read: TrackerRead, opp: Map<Int, OppRead>): LiveState {
    val n = positions(s.doubles)
    val field = read.fieldState(s.doubles)
    val mineAt = (0 until n).map { p -> read.mine.indices.firstOrNull { read.mine[it].position == p && read.mine[it].active } }
    val theirsAt = (0 until n).map { p -> read.theirs.indices.firstOrNull { read.theirs[it].position == p && read.theirs[it].active && opp[it] != null } }
    val bench = s.game.myBrought.filter { i -> read.mine.getOrNull(i)?.let { !it.fainted && it.position == null } == true }
    val view = BattleView(
        mine = mineAt.map { i -> i?.let { myMonOf(s.slots[it], read.mine[it], read.turn) } },
        theirs = theirsAt.map { j ->
            j?.let {
                val m = read.theirs[it]
                TheirMon(s.oppPreview[it]!!, opp.getValue(it).belief, m.hp.toDouble(), theirStateOf(m, field),
                    firstTurnOut = firstTurnOut(m, read.turn), protectedLastTurn = m.lastMove in PROTECT_MOVES && m.lastMoveTurn == read.turn - 1)
            }
        },
        bench = bench.map { myMonOf(s.slots[it], read.mine[it], read.turn) },
        field = field, turn = read.turn,
    )
    return LiveState(s, view, mineAt, theirsAt, bench, null)
}
