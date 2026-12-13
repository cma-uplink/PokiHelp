package app.pokihelp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.sample.MetaSnapshot
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.teamListItems
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.dailyQuiz
import app.pokihelp.core.domain.search
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class MetaSource { TOURNAMENT, LADDER }

/** The "My teams" card: [Loading] until the store answers; [Error] when it can't be read (never sample data). */
sealed interface HomeTeams {
    data object Loading : HomeTeams
    data class Loaded(val teams: List<TeamListItem>) : HomeTeams
    data object Error : HomeTeams
}

const val HOME_TEAMS_SHOWN = 3

data class HomeUiState(
    val loading: Boolean = true,
    val query: String = "",
    val results: SearchResults? = null,
    val regulation: String = "",
    val rules: Rules = Rules(50, 32, 66),
    val meta: MetaSnapshot? = null,
    val metaSource: MetaSource = MetaSource.TOURNAMENT,
    val quiz: QuizQuestion? = null,
    val quizAnswer: Double? = null,
    val teams: HomeTeams = HomeTeams.Loading,
    val update: UpdateState = UpdateState.Idle,
    /** Lets the cards show names, types and sprites for sample ids. */
    val speciesById: Map<String, Species> = emptyMap(),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val data: GameData,
    sample: SampleRepository,
    private val updates: UpdateController,
    teams: Flow<TeamsState>,
    epochDay: Long = LocalDate.now().toEpochDay(),
) : ViewModel() {
    private val _state = MutableStateFlow(
        HomeUiState(
            loading = false, regulation = data.regulation, rules = data.rules,
            meta = runCatching { sample.meta() }.getOrNull(),
            quiz = dailyQuiz(data, epochDay),
            update = updates.state.value,
            speciesById = data.speciesById,
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")

    init {
        teams.onEach { t ->
            val next = if (t.error) HomeTeams.Error else HomeTeams.Loaded(teamListItems(t.teams.take(HOME_TEAMS_SHOWN), data))
            _state.update { it.copy(teams = next) }
        }.catch { _state.update { it.copy(teams = HomeTeams.Error) } }.launchIn(viewModelScope)
        updates.state.onEach { s -> _state.update { it.copy(update = s) } }.launchIn(viewModelScope)
        queries.debounce(150)
            .mapLatest { q -> if (q.isBlank()) null else withContext(Dispatchers.Default) { search(q, data) } }
            .onEach { r -> _state.update { it.copy(results = r) } }
            .launchIn(viewModelScope)
    }

    fun onQuery(q: String) {
        queries.value = q
        _state.update { it.copy(query = q, results = if (q.isBlank()) null else it.results) }
    }

    fun onMetaSource(s: MetaSource) = _state.update { it.copy(metaSource = s) }
    fun onQuizAnswer(a: Double) = _state.update { if (it.quizAnswer == null) it.copy(quizAnswer = a) else it }
    fun onUpdate() = updates.startUpdate()
    fun onConfirmInstall() = updates.confirmInstall()
    fun onDismissUpdate() = updates.dismiss()
}
