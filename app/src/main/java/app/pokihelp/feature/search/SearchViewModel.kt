package app.pokihelp.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.search
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.teamListItems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
    val foundTeams: List<TeamListItem> = emptyList(),
    val recent: List<Species> = emptyList(),
)

class SearchSources(
    val teams: Flow<TeamsState>,
    val pending: Flow<Map<String, Team>> = flowOf(emptyMap()), // the editor's copies not yet saved
    val recent: Flow<List<String>> = flowOf(emptyList()),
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
    private val teams: StateFlow<List<TeamListItem>> = combine(from.teams, from.pending.catch { emit(emptyMap()) }) { s, pending ->
        if (s.error) emptyList() else teamListItems(s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }, data)
    }.retryWhen { cause, attempt ->
        // A failed read gives no teams for now, then the store is read again (a few times, a little later each): one throw must not leave the session without teams.
        if (cause is CancellationException || attempt >= TEAMS_RETRIES) false else { emit(emptyList()); delay(TEAMS_RETRY_MS * (attempt + 1)); true }
    }.catch { if (it is CancellationException) throw it else emit(emptyList()) } // out of retries: no teams, never a crash
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // A failed read leaves the recent row empty; it isn't worth an error.
        from.recent.onEach { ids -> _state.update { it.copy(recent = ids.mapNotNull(data.speciesById::get)) } }.catch { }.launchIn(viewModelScope)
        queries.debounce(150)
            .mapLatest { q ->
                if (q.isBlank()) null else withContext(work) {
                    Triple(search(q, data), matchTools(q, tools), matchTeams(q, teams.value))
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
