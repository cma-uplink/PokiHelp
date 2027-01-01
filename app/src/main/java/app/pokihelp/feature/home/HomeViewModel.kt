package app.pokihelp.feature.home

import app.pokihelp.feature.drills.QuizState
import app.pokihelp.core.data.meta.UsageFormat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.SavedResults
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.calc.decodeLastCalc
import app.pokihelp.feature.meta.LOAD_GRACE_MS
import app.pokihelp.feature.meta.MetaMessage
import app.pokihelp.feature.meta.TeamWriter
import app.pokihelp.feature.ranked.SeasonsState
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.teamListItems
import app.pokihelp.feature.tracker.TrackerLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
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
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** A saved team on Home: what its card draws, and the slots its glance is worked out from. */
data class HomeTeam(val item: TeamListItem, val slots: List<TeamSlot>) { val id: String get() = item.id }

/** Edited last first. [Error] when the store can't be read (never sample data). */
sealed interface HomeTeams {
    data class Loaded(val teams: List<HomeTeam>) : HomeTeams
    data object Error : HomeTeams
}

/**
 * Everything under the update card. [glances] fill in per team as they are worked out; an edited team has none until its new one is
 * ready, any other shows its last one until then. [battle] and [pickUp]: the battle to go on with over the team card, the last calc (or Pokémon) under it. [metaLoading]: the
 * usage and tournament data have not been read yet, so [meta] null does not mean there is none. [quiz]: null until its store is read.
 * [riser]: about the first team, null when there is nothing to say (or not yet).
 */
data class HomePage(
    val teams: HomeTeams, val pickUp: PickUp? = null, val glances: Map<HomeTeam, TeamGlance> = emptyMap(), val meta: MetaNow? = null, val season: SeasonNow? = null,
    val battle: PickUp? = null, val metaLoading: Boolean = false, val quiz: QuizNow? = null, val riser: RiserNow? = null,
)

/** The update card. */
data class HomeUiState(val update: UpdateState = UpdateState.Idle)

/** What Home reads, beside the game data and the updater. The defaults are "nothing saved yet". */
class HomeSources(
    val teams: Flow<TeamsState>,
    val pending: Flow<Map<String, Team>> = flowOf(emptyMap()), // the editor's copies not yet saved
    val editedAt: Flow<Map<String, Long>> = flowOf(emptyMap()),
    val recent: Flow<List<String>> = flowOf(emptyList()),
    val lastCalc: Flow<String?> = flowOf(null),
    val battle: Flow<TrackerLoad> = flowOf(TrackerLoad(null)),
    val format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
    val brains: Flow<TeamBrain>,
    val threatIds: (doubles: Boolean) -> List<String>,
    val usage: Flow<UsageFile?> = flowOf(null),
    val tournaments: Flow<TournamentFile?> = flowOf(null),
    val matches: Flow<MatchLogState> = flowOf(MatchLogState(emptyList())),
    val seasons: Flow<SeasonsState> = flowOf(SeasonsState(emptyList())),
    val save: suspend ((List<Team>) -> List<Team>) -> Boolean,
    /** MetaRepository.shownUsage, for Meta now; [usage] stays the Smogon file for the glances' threat sets unless [liveThreats] answers. */
    val shown: (doubles: Boolean) -> Flow<ShownUsage?> = { flowOf(null) },
    /** MetaRepository.cachedLiveThreats: the live threat list from cached sets only (never a request); null keeps [threatIds] and [usage]. */
    val liveThreats: suspend (doubles: Boolean) -> TopThreats? = { null },
    /** MetaRepository.liveMovers: rank changes from the phone's own snapshots (local files only, never a request). */
    val liveMovers: suspend (doubles: Boolean) -> LiveMovers? = { null },
    /** The daily quiz's store: what was played last and the run that is not finished. */
    val quiz: Flow<QuizState?> = flowOf(null),
    /** The live list the team page's Threats tab checks (the user's own size), from cached sets only; null without live data. */
    val topFoes: suspend (doubles: Boolean) -> TopThreats? = { null },
    /** Each team's last glance, shown until the one for now is worked out; null shows none. */
    val saved: SavedResults<TeamGlance>? = null,
)

/** Glances start this long after their inputs settle: the first frames come first, and a burst of store reads is one run. */
private const val GLANCE_DEBOUNCE_MS = 150L

private const val BELOW_FOLD_MS = 400L

/** [work] runs everything but state updates. The page's flows run only while Home is on screen. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val data: GameData,
    private val updates: UpdateController,
    private val from: HomeSources,
    private val work: CoroutineDispatcher = Dispatchers.Default,
    private val today: () -> LocalDate = LocalDate::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(update = updates.state.value))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val doubles = from.format.catch { emit(BattleFormat.DOUBLES) }.map { it == BattleFormat.DOUBLES }.distinctUntilChanged()

    /** Counts "Try again" on the teams that could not load: each reads the store afresh. */
    private val teamReads = MutableStateFlow(0)
    fun onRetryTeams() { teamReads.value++ }

    private val teams: Flow<HomeTeams> = combine(teamReads.flatMapLatest { from.teams.catch { emit(TeamsState(emptyList(), error = true)) } }, from.pending, from.editedAt.catch { emit(emptyMap()) }) { s, pending, editedAt ->
        if (s.error) HomeTeams.Error
        else homeTeams(recentTeams(s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }, editedAt)).let { list -> HomeTeams.Loaded(teamListItems(list, data).zip(list) { i, t -> HomeTeam(i, t.slots) }) }
    }.catch { emit(HomeTeams.Error) }.distinctUntilChanged()

    /** The battle to go on with, and the last calc or Pokémon. */
    private val pickUps: Flow<Pair<PickUp?, PickUp?>> = combine(
        from.battle.map { it.session }.catch { emit(null) }, from.lastCalc.catch { emit(null) }.map { decodeLastCalc(it, data) }, from.recent.catch { emit(emptyList()) },
    ) { battle, calc, recent -> battlePickUp(battle).let { it to pickUp(calc, recent.firstOrNull { id -> id in data.speciesById }, data, battle = it != null) } }.distinctUntilChanged()

    /** The usage file once it is loaded, or null when it still isn't after the grace time. */
    private val usage: Flow<UsageFile?> = combine(from.usage, flow { emit(false); delay(LOAD_GRACE_MS); emit(true) }) { u, late -> u to (u != null || late) }
        .filter { it.second }.map { it.first }.distinctUntilChanged()

    // The live data paired with its format, so a toggle never shows the other format's ranks for a frame. The glances read it
    // too: live sets a threat surface cached make them look again.
    private val shown = doubles.flatMapLatest { d -> from.shown(d).catch { emit(null) }.map { d to it } }

    private class GlanceInputs(
        val teams: List<HomeTeam>, val brain: TeamBrain, val doubles: Boolean, val threats: List<String>, val usage: UsageFormat?, val label: String?, val updated: String?,
    ) {
        /** What a glance depends on: the threats' own sets, not the whole format, so a set merged for another species changes nothing. */
        val key: List<Any?> = listOf(brain, doubles, threats, threats.map { id -> usage?.pokemon?.firstOrNull { it.id == id } }, label, updated)
    }
    private class GlanceRaw(val teams: List<HomeTeam>, val brain: TeamBrain, val doubles: Boolean, val usage: UsageFile?)
    /** Glances for one set of inputs ([key]: brain, format, threats). Other inputs get a cache of their own, so a cancelled run's last write never reaches them. */
    private class GlanceCache(val key: List<Any?>) { val done = ConcurrentHashMap<HomeTeam, TeamGlance>() }
    @Volatile private var glanceCache = GlanceCache(emptyList())

    /** The shown teams' glances, one after the other from the first card; a team that did not change is not worked out again. */
    private val glances: Flow<Map<HomeTeam, TeamGlance>> = combine(teams, from.brains, shown, usage) { t, brain, (d, _), u ->
        GlanceRaw((t as? HomeTeams.Loaded)?.teams.orEmpty().take(MAX_HOME_TEAMS), brain, d, u)
    }.debounce(GLANCE_DEBOUNCE_MS).mapLatest { r ->
        // After the debounce, so a burst of set merges reads the cache once.
        val live = try { from.liveThreats(r.doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        val u = r.usage
        if (live != null) GlanceInputs(r.teams, r.brain, r.doubles, live.ids, live.format, live.label, live.updated)
        else GlanceInputs(r.teams, r.brain, r.doubles, from.threatIds(r.doubles), if (r.doubles) u?.doubles else u?.singles, u?.label?.takeIf { it != SAMPLE_LABEL }, null)
    }.distinctUntilChanged { a, b -> a.teams == b.teams && a.key == b.key }.transformLatest { i ->
        val key = i.key
        val cache = glanceCache.takeIf { it.key == key } ?: GlanceCache(key).also { glanceCache = it }
        cache.done.keys.retainAll(i.teams.toSet())
        emit(cache.done.toMap())
        val context = currentCoroutineContext()
        i.teams.filterNot(cache.done::containsKey).forEach { t ->
            cache.done[t] = teamGlance(Team(t.id, t.item.name, t.slots), data, i.doubles, i.brain, i.threats, { context.ensureActive() }, i.usage, i.label, i.updated)
                .also { if (it.grade != null) from.saved?.put(t.id, t.slots, i.doubles, it) }
            emit(cache.done.toMap())
        }
    }.catch { }

    /** [glances], with each team's saved one in the place of one still being worked out. Never waits for the brain or the usage data. */
    private val shownGlances: Flow<Map<HomeTeam, TeamGlance>> = combine(teams, glances.onStart { emit(glanceCache.done.toMap()) }, doubles) { t, now, d ->
        val saved = from.saved ?: return@combine now
        now + (t as? HomeTeams.Loaded)?.teams.orEmpty().take(MAX_HOME_TEAMS).filterNot(now::containsKey).mapNotNull { x -> saved.get(x.id, x.slots, d)?.let { x to it } }
    }.distinctUntilChanged()

    /** The last live movers read, by format and live day: [shown] emits on every set merge, and the snapshot file only changes with the day. */
    @Volatile private var moversRead: Pair<Pair<Boolean, String?>, LiveMovers?>? = null

    private val meta: Flow<MetaNow?> = combine(usage, from.tournaments, shown) { u, t, ds -> Triple(u, t, ds) }
        .mapLatest { (u, t, ds) ->
            val (d, sh) = ds
            val movers = if (sh?.live == true) liveMoversOf(d, sh.updated) else null
            metaNow(data, u, t, d, sh, movers)
        }.catch { emit(null) }

    private suspend fun liveMoversOf(doubles: Boolean, updated: String?): LiveMovers? {
        val key = doubles to updated
        moversRead?.takeIf { it.first == key }?.let { return it.second }
        return try { from.liveMovers(doubles).also { moversRead = key to it } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }

    /** The phone's day and time zone, read again on each [onResume]. */
    private val clock = MutableStateFlow(today() to zone())
    fun onResume() { clock.value = today() to zone() }

    private val season: Flow<SeasonNow?> = combine(from.seasons, from.matches, clock) { s, m, (day, zone) -> seasonNow(s.seasons, m.matches, day, zone) }.catch { emit(null) }

    private val quiz: Flow<QuizNow?> = combine(from.quiz.catch { emit(QuizState()) }, clock) { q, (day, _) -> q?.let { quizNow(it, day.toEpochDay()) } }

    /** The last riser worked out and what it was worked out from: a set merged for another Pokémon changes nothing. */
    @Volatile private var riserRead: Pair<List<Any?>, RiserNow?>? = null

    /** The line about the first team: worked out from cached live data alone, never a request. */
    private val riser: Flow<RiserNow?> = combine(teams, from.brains, shown) { t, brain, ds -> Triple((t as? HomeTeams.Loaded)?.teams?.firstOrNull(), brain, ds) }
        .debounce(GLANCE_DEBOUNCE_MS).mapLatest { (team, brain, ds) ->
            val (d, sh) = ds
            if (team == null || sh?.live != true) return@mapLatest null
            val top = from.topFoes(d) ?: return@mapLatest null
            val movers = liveMoversOf(d, sh.updated) ?: return@mapLatest null
            val moved = movers.rows.mapTo(HashSet()) { it.mon.id }
            val key = listOf(team, brain, d, top.ids, top.format?.pokemon?.filter { it.id in moved }, movers)
            riserRead?.takeIf { it.first == key }?.let { return@mapLatest it.second }
            val context = currentCoroutineContext()
            riserNow(data, team, d, brain, top, movers) { context.ensureActive() }.also { riserRead = key to it }
        }.catch { emit(null) }

    private class News(val season: SeasonNow?, val quiz: QuizNow?, val riser: RiserNow?)

    /** What [cards] showed last, then, once the team card and the tools have had time to draw, its news. Building every card in one go held up the first picture by half a second. */
    private fun <T> belowTheFold(cards: Flow<T>, last: () -> T): Flow<T> = flow { emit(last()); delay(BELOW_FOLD_MS); emitAll(cards) }

    /** Null until the teams and the pick-up row are known; coming back to Home starts from what it showed last, so nothing jumps. */
    val page: StateFlow<HomePage?> = combine(
        teams, pickUps, shownGlances,
        belowTheFold(meta.map { it to false }) { page.value?.meta.let { it to (it == null && page.value?.metaLoading != false) } },
        combine(belowTheFold(season) { page.value?.season }, quiz.onStart { emit(page.value?.quiz) }, belowTheFold(riser) { page.value?.riser }, ::News),
    ) { t, (battle, last), g, (m, loading), n ->
        // Only for the team it was worked out from: an edited or deleted team never keeps its old line.
        val riser = n.riser?.takeIf { it.team == (t as? HomeTeams.Loaded)?.teams?.firstOrNull() }
        HomePage(t, last, g, m, n.season, battle, loading, n.quiz, riser)
    }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<MetaMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MetaMessage> = _messages
    private val writer = TeamWriter(viewModelScope, data, from.save, newId) { _messages.tryEmit(it) }
    val writing: StateFlow<Boolean> = writer.writing

    init {
        updates.state.onEach { s -> _state.update { it.copy(update = s) } }.launchIn(viewModelScope)
    }

    fun onNewTeam(onCreated: (String) -> Unit) = writer.newTeam(onCreated)
    fun onDismissUpdate() = updates.dismiss()
}
