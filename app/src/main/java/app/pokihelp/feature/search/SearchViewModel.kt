package app.pokihelp.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.search
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.teamListItems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

data class SearchUiState(
    val query: String = "",
    val results: SearchResults? = null,
    val foundTools: List<SearchTool> = emptyList(),
    val foundTeams: List<FoundTeam> = emptyList(),
    val recent: List<Species> = emptyList(),
    /** Places in the ranking by species id, 1 is the most used; empty until read. */
    val ranks: Map<String, Int> = emptyMap(),
    /** Grades of the found teams by id, filled in one after the other. */
    val grades: Map<String, GradeView> = emptyMap(),
    /** Found teams that could not be graded: their tile stays empty instead of loading for ever. */
    val ungraded: Set<String> = emptySet(),
)

class SearchSources(
    val teams: Flow<TeamsState>,
    val pending: Flow<Map<String, Team>> = flowOf(emptyMap()), // the editor's copies not yet saved
    val recent: Flow<List<String>> = flowOf(emptyList()),
    val ranking: Flow<UsageFormat?> = flowOf(null), // live when there is live data, else Smogon
    val brains: Flow<TeamBrain> = emptyFlow(), // grades the found teams
)

internal const val TEAMS_RETRY_MS = 2_000L
private const val TEAMS_RETRIES = 4L

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val data: GameData, from: SearchSources, private val work: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private val queries = MutableStateFlow("")
    private val tools by lazy { searchTools() }

    /** The teams to match come from the store itself, with unsaved editor copies laid over them; a broken store gives none. */
    private val teams: StateFlow<List<Pair<Team, TeamListItem>>> = combine(from.teams, from.pending.catch { emit(emptyMap()) }) { s, pending ->
        if (s.error) emptyList() else s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }.let { it.zip(teamListItems(it, data)) }
    }.retryWhen { cause, attempt ->
        // A failed read gives no teams for now, then the store is read again (a few times, a little later each): one throw must not leave the session without teams.
        if (cause is CancellationException || attempt >= TEAMS_RETRIES) false else { emit(emptyList()); delay(TEAMS_RETRY_MS * (attempt + 1)); true }
    }.catch { if (it is CancellationException) throw it else emit(emptyList()) } // out of retries: no teams, never a crash
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var gradedBy: TeamBrain? = null
    private val graded = HashMap<List<TeamSlot>, GradeView>()

    init {
        // A failed read leaves the recent row empty; it isn't worth an error.
        from.recent.onEach { ids -> _state.update { it.copy(recent = ids.mapNotNull(data.speciesById::get)) } }.catch { }.launchIn(viewModelScope)
        from.ranking.onEach { f -> _state.update { s -> s.copy(ranks = f?.pokemon?.associate { it.id to it.rank }.orEmpty()) } }.catch { }.launchIn(viewModelScope)
        // Off the main thread, one team after the other; another search, an edited team or a new brain starts afresh, slots already graded are kept.
        combine(_state.map { s -> s.foundTeams.map { it.team.id } }.distinctUntilChanged(), teams, from.brains) { ids, all, brain ->
            brain to ids.mapNotNull { id -> all.firstOrNull { it.first.id == id }?.let { id to it.first.slots } }
        }.distinctUntilChanged { a, b -> a.first === b.first && a.second == b.second }.mapLatest { (brain, found) ->
            if (gradedBy !== brain) { gradedBy = brain; graded.clear() }
            found.forEach { (id, slots) ->
                // One team that cannot be scored must not stop the next ones.
                val grade = try {
                    graded.getOrPut(slots) { withContext(work) { val context = currentCoroutineContext(); gradeView(brain.score(slots) { context.ensureActive() }) } }
                } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                _state.update { if (grade == null) it.copy(grades = it.grades - id, ungraded = it.ungraded + id) else it.copy(grades = it.grades + (id to grade), ungraded = it.ungraded - id) }
            }
        }.catch { if (it is CancellationException) throw it }.launchIn(viewModelScope) // the brain could not be read: no grades
        // The ranking can come in after the search: the same words are then looked up again, in its order.
        combine(queries.debounce(150), _state.map { it.ranks }.distinctUntilChanged()) { q, ranks -> q to ranks }
            .mapLatest { (q, ranks) ->
                if (q.isBlank()) null else withContext(work) {
                    Triple(searchEverything(q, data, ranks), matchTools(q, tools), matchTeams(q, teams.value.map { it.second }))
                }
            }
            // A half-typed filter keeps the last results instead of flashing "No results".
            .onEach { r ->
                _state.update {
                    if (r?.first?.incomplete == true) it
                    else it.copy(results = r?.first, foundTools = r?.second.orEmpty(), foundTeams = r?.third.orEmpty())
                }
            }
            .launchIn(viewModelScope)
    }

    fun onQuery(q: String) {
        queries.value = q
        _state.update { if (q.isBlank()) it.copy(query = q, results = null, foundTools = emptyList(), foundTeams = emptyList()) else it.copy(query = q) }
    }
}
