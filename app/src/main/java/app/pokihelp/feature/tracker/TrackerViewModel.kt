package app.pokihelp.feature.tracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.UsageFile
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
import app.pokihelp.core.domain.pro.infer.MISFIT
import app.pokihelp.feature.battle.filledCount
import app.pokihelp.feature.battle.leadCount
import app.pokihelp.feature.battle.pickCount
import app.pokihelp.feature.battle.sixSlots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.coroutineContext

/** One of theirs: the belief, whether the logs stopped fitting, and its Speed now and with no boosts (for the preview and records). */
data class OppRead(val belief: Belief, val misfit: Boolean, val speedNow: SpeedRange, val speedBase: SpeedRange)

/** The session, its replay and (once worked out, off the main thread) every belief; [error]: the engine failed. */
data class TrackerState(val session: TrackerSession, val read: TrackerRead, val opp: Map<Int, OppRead>?, val engine: BattleEngine?, val error: Boolean = false)

/** Live numbers for the current position: the engine's view, who is where (session indices) and the matchups. */
data class LiveState(val view: BattleView, val mineAt: List<Int?>, val theirsAt: List<Int?>, val bench: List<Int>, val matchups: List<LiveMatchup>?, val error: Boolean = false)

sealed interface IdeasState {
    data object Closed : IdeasState
    data object Working : IdeasState
    data class Ready(val ideas: List<TurnIdea>) : IdeasState
    data object Failed : IdeasState
}

/** The Suggested bring from the brain; [note] says why there is none. */
data class PlanState(val plan: BringPlan?, val note: String?)

const val ENGINE_ERROR = "Numbers are unavailable right now. Logging still works."

/**
 * The battle tracker (spec 8.4, 8.5). The session is the single source; every change is saved. Beliefs are the engine's prior
 * plus a fold of the observations, on [Dispatchers.Default], latest only; an appended log continues from the cached belief.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModel(
    private val data: GameData,
    val teams: Flow<List<Team>>,
    private val brains: Flow<TeamBrain>,
    usage: Flow<UsageFile?>,
    private val appFormat: Flow<BattleFormat>,
    private val store: TrackerStore,
    private val matches: MatchLogStore,
    private val saveScope: CoroutineScope,
    private val routeTeamId: String?,
    private val engineFor: (UsageFormat?) -> BattleEngine = { BattleEngines.create(data, it) },
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    val load = MutableStateFlow<TrackerLoad?>(null)
    val session = MutableStateFlow<TrackerSession?>(null)
    /** "Battle in progress: Resume / End" after a restart (spec 10). */
    val resumePrompt = MutableStateFlow(false)
    /** A one-off line for the screen (paste notes, save results). */
    val message = MutableStateFlow<String?>(null)
    /** The last match saved, for "Open match". */
    val lastSaved = MutableStateFlow<String?>(null)
    val ideasOpen = MutableStateFlow(false)
    private val saveLock = Mutex()

    init {
        viewModelScope.launch {
            val l = store.session.first()
            val stored = l.session
            session.value = stored ?: fresh(appFormat.first())
            resumePrompt.value = stored != null && stored.stage != TrackerStage.SETUP
            load.value = l
            if (stored == null) routeTeamId?.let { id -> teams.first().firstOrNull { it.id == id }?.let(::onTeam) }
        }
    }

    private fun fresh(format: BattleFormat) = TrackerSession(id = newId(), startedAt = now(), format = format)

    private fun edit(change: (TrackerSession) -> TrackerSession) {
        val s = session.value ?: return
        val next = change(s)
        if (next == s) return
        session.value = next
        persist()
    }

    /** Saves the latest session; never after a failed read (TeamsStore rule). Runs on the app scope so leaving the screen can't drop it. */
    private fun persist() {
        if (load.value?.error != false) return
        saveScope.launch { saveLock.withLock { store.save(session.value) } }
    }

    private val engines: Flow<BattleEngine> = combine(usage, session.map { it?.format }.distinctUntilChanged()) { file, f ->
        if (f == BattleFormat.SINGLES) file?.singles else file?.doubles
    }.distinctUntilChanged().map { engineFor(it) }

    private val cache = HashMap<String, Cached>()
    private class Cached(val engine: BattleEngine, val obs: List<Observation>, val belief: Belief, val misfit: Boolean)

    val state: StateFlow<TrackerState?> = combine(session, engines) { s, e -> s to e }
        .mapLatest { (s, e) ->
            s ?: return@mapLatest null
            withContext(Dispatchers.Default) {
                val read = readSession(s, data)
                try {
                    TrackerState(s, read, beliefs(s, read, e), e)
                } catch (c: CancellationException) {
                    throw c
                } catch (x: Exception) {
                    TrackerState(s, read, null, null, error = true)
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
            val (belief, misfit) = fold(engine, inf, sp, read.observations[j], cancel)
            val m = read.theirs[j]
            val now = if (m.active) inf.speed(belief, theirStateOf(m, field), field) else inf.speed(belief, TheirSpeedState(), base)
            j to OppRead(belief, misfit, now, inf.speed(belief, TheirSpeedState(), base))
        }.toMap()
    }

    private fun fold(engine: BattleEngine, inf: SetInference, species: String, obs: List<Observation>, cancel: () -> Unit): Pair<Belief, Boolean> {
        val c = synchronized(cache) { cache[species] }?.takeIf { it.engine === engine && obs.size >= it.obs.size && obs.subList(0, it.obs.size) == it.obs }
        val fast = inf as? DefaultSetInference
        var b = c?.belief ?: fast?.prior(species, cancel) ?: inf.prior(species)
        var misfit = c?.misfit ?: false
        for (o in obs.drop(c?.obs?.size ?: 0)) {
            cancel()
            if (inf.evidence(b, o) < MISFIT) misfit = true
            b = fast?.update(b, o, cancel) ?: inf.update(b, o)
        }
        synchronized(cache) { cache[species] = Cached(engine, obs.toList(), b, misfit) }
        return b to misfit
    }

    val live: StateFlow<LiveState?> = state.mapLatest { st ->
        val s = st?.session?.takeIf { it.stage == TrackerStage.BATTLE } ?: return@mapLatest null
        val opp = st.opp ?: return@mapLatest null
        val live = liveView(s, st.read, opp)
        val engine = st.engine ?: return@mapLatest live
        try {
            live.copy(matchups = withContext(Dispatchers.Default) { engine.matchups(live.view) })
        } catch (c: CancellationException) {
            throw c
        } catch (x: Exception) {
            live.copy(error = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ideas: StateFlow<IdeasState> = combine(state, ideasOpen) { st, open -> st to open }.mapLatest { (st, open) ->
        if (!open) return@mapLatest IdeasState.Closed
        val s = st?.session?.takeIf { it.stage == TrackerStage.BATTLE } ?: return@mapLatest IdeasState.Closed
        val opp = st.opp ?: return@mapLatest IdeasState.Working
        val engine = st.engine ?: return@mapLatest IdeasState.Failed
        try {
            val view = liveView(s, st.read, opp).view
            IdeasState.Ready(withContext(Dispatchers.Default) { engine.turnIdeas(view, 3) { ensureActive() } })
        } catch (c: CancellationException) {
            throw c
        } catch (x: Exception) {
            IdeasState.Failed
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdeasState.Closed)

    val plan: StateFlow<PlanState?> = combine(session.map { s -> s?.takeIf { it.stage == TrackerStage.PREVIEW }?.let { Triple(it.slots, it.oppPreview, it.doubles) } }.distinctUntilChanged(), brains) { k, b -> k to b }
        .mapLatest { (k, brain) ->
            val (slots, preview, doubles) = k ?: return@mapLatest null
            if (brain.context.doubles != doubles) return@mapLatest PlanState(null, "Suggested picks follow the app's format. Switch it to ${if (doubles) "Doubles" else "Singles"} to see them.")
            val opp = preview.filterNotNull().mapNotNull { data.speciesById[it] }.map { app.pokihelp.feature.teams.slotWithSpecies(app.pokihelp.core.data.TeamSlot(), it) }
            try {
                val p = withContext(Dispatchers.Default) { brain.bringFour(sixSlots(slots), opp) { ensureActive() } }
                // The plan fills the picks while none are made yet (spec 8.4: defaults from the plan).
                edit { s -> if (s.stage == TrackerStage.PREVIEW && s.game.myBrought.isEmpty()) s.withGame { it.copy(myBrought = p.bring, myLeads = p.lead) } else s }
                PlanState(p, null)
            } catch (c: CancellationException) {
                throw c
            } catch (x: Exception) {
                PlanState(null, app.pokihelp.feature.teams.brainui.UNAVAILABLE)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Resume prompt
    fun onResume() { resumePrompt.value = false }
    fun onDiscard() {
        resumePrompt.value = false
        ideasOpen.value = false
        viewModelScope.launch { session.value = fresh(appFormat.first()); persistClear() }
    }

    private fun persistClear() {
        if (load.value?.error != false) return
        saveScope.launch { saveLock.withLock { store.save(null) } }
    }

    // Set up
    fun onTeam(team: Team) = edit { it.copy(teamId = team.id, teamName = team.name, slots = sixSlots(team.slots)) }
    fun onFormat(doubles: Boolean) = edit { it.copy(format = if (doubles) BattleFormat.DOUBLES else BattleFormat.SINGLES) }
    fun onOpponent(index: Int, speciesId: String?) = edit { s ->
        s.copy(oppPreview = s.oppPreview.toMutableList().also { it[index] = speciesId }, oppFacts = s.oppFacts.filterNot { refOf(it)?.index == index })
    }
    fun onClearOpponents() = edit { it.copy(oppPreview = List(6) { null }, oppFacts = emptyList()) }
    fun onPaste(text: String) {
        val r = pasteTheirTeam(text, data)
        if (r.preview.all { it == null }) { message.value = "No Pokémon found in that text."; return }
        edit { it.copy(oppPreview = r.preview, oppFacts = r.facts) }
        message.value = (listOf("Their team is in.") + r.notes.take(3)).joinToString(" ")
    }
    fun onBestOf3(on: Boolean) = edit { it.copy(bestOf3 = on) }
    fun onSetName(name: String) = edit { it.copy(setName = name.take(40)) }

    fun canStart(s: TrackerSession): Boolean = filledCount(s.slots) >= pickCount(s.doubles) && s.oppPreview.any { it != null }
    fun onStart() = edit { s -> if (!canStart(s)) s else s.copy(stage = TrackerStage.PREVIEW, startedAt = now(), setId = if (s.bestOf3) s.setId ?: newId() else null) }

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
        s.withGame { g -> if (index in g.oppLeads) g.copy(oppLeads = g.oppLeads - index) else if (g.oppLeads.size < positions(s.doubles)) g.copy(oppLeads = g.oppLeads + index) else g }
    }
    fun onUsePlan(p: BringPlan) = edit { s -> s.withGame { it.copy(myBrought = p.bring, myLeads = p.lead) } }
    fun canBattle(s: TrackerSession) = s.game.myBrought.size == pickCount(s.doubles) && s.game.myLeads.size == leadCount(s.doubles)
    fun onBattle() = edit { s -> if (canBattle(s)) s.copy(stage = TrackerStage.BATTLE) else s }
    fun onBackToSetup() = edit { it.copy(stage = TrackerStage.SETUP) }

    // Battle
    fun log(e: LoggedEvent) = edit { it.log(e) }
    fun onNextTurn() = edit { it.nextTurn() }
    fun onUndo() = edit { it.undo() }
    fun onIdeas(open: Boolean) { ideasOpen.value = open }

    /** Saves the game to the match log; a single game then ends the session, a set waits for "Next game" or "End set". */
    fun onEndGame(result: MatchResult, note: String) {
        val st = state.value ?: return
        val s = st.session
        val speeds = st.opp.orEmpty().mapValues { it.value.speedBase }
        val record = matchRecordOf(s, st.read, speeds, result, note, s.game.matchId ?: newId(), now())
        viewModelScope.launch {
            val ok = matches.update { list -> listOf(record) + list.filterNot { it.id == record.id } }
            if (!ok) { message.value = "Couldn't save to the match log. Try again."; return@launch }
            lastSaved.value = record.id
            ideasOpen.value = false
            if (s.bestOf3) {
                edit { it.withGame { g -> g.copy(result = result, note = note.trim(), matchId = record.id) } }
                message.value = "Game ${s.gameNumber} saved."
            } else {
                session.value = fresh(s.format)
                persistClear()
                message.value = "Saved to the match log."
            }
        }
    }
    fun onNextGame() = edit { s -> if (s.game.result == null) s else s.copy(games = s.games + GameLog(), stage = TrackerStage.PREVIEW) }
    fun onEndSet() {
        val s = session.value ?: return
        ideasOpen.value = false
        session.value = fresh(s.format)
        persistClear()
        message.value = "Set ended."
    }
    fun onMessageShown() { message.value = null }
}

private fun refOf(e: LoggedEvent): Ref? = when (e) {
    is LoggedEvent.Item -> e.ref
    is LoggedEvent.Ability -> e.ref
    is LoggedEvent.Move -> e.user
    else -> null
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
                    firstTurnOut = !m.moved, protectedLastTurn = m.lastMove in PROTECT_MOVES && m.lastMoveTurn == read.turn - 1)
            }
        },
        bench = bench.map { myMonOf(s.slots[it], read.mine[it], read.turn) },
        field = field, turn = read.turn,
    )
    return LiveState(view, mineAt, theirsAt, bench, null)
}
