package app.pokihelp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.teamListItems
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.dailyQuiz
import app.pokihelp.core.domain.search
import app.pokihelp.feature.search.SearchTool
import app.pokihelp.feature.search.matchTeams
import app.pokihelp.feature.search.matchTools
import app.pokihelp.feature.search.searchTools
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.decodeLastCalc
import app.pokihelp.feature.calc.formatRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The "My teams" row: [Loading] until the store answers; [Error] when it can't be read (never sample data). */
sealed interface HomeTeams {
    data object Loading : HomeTeams
    data class Loaded(val teams: List<TeamListItem>) : HomeTeams
    data object Error : HomeTeams
}

/** The "Continue last calc" card's data: [Loading] until the first read, so a saved calc never flashes the start card. */
sealed interface HomeLastCalc {
    data object Loading : HomeLastCalc
    data object None : HomeLastCalc
    data class Some(val summary: LastCalcSummary) : HomeLastCalc
}

data class HomeUiState(
    val loading: Boolean = true,
    val query: String = "",
    val results: SearchResults? = null,
    val foundTools: List<SearchTool> = emptyList(), // with results: same debounce, so every group shows the same query
    val foundTeams: List<TeamListItem> = emptyList(),
    val regulation: String = "",
    val rules: Rules = Rules(50, 32, 66),
    val quiz: QuizQuestion? = null,
    val quizAnswer: Double? = null,
    val teams: HomeTeams = HomeTeams.Loading,
    val update: UpdateState = UpdateState.Idle,
    val recent: List<Species> = emptyList(),
    val favorites: List<Species> = emptyList(),
    val lastCalc: HomeLastCalc = HomeLastCalc.Loading,
)

/** The "Continue last calc" card. [range] reads like the Calc screen; [badge] and [kind] feed KoVerdictBadge. */
data class LastCalcSummary(
    val attacker: Species,
    val move: String,
    val defender: Species,
    val range: String,
    val badge: String,
    val kind: VerdictKind,
)

/** Same damage path as the Calc screen, so the card and the restored calc always agree. */
fun lastCalcSummary(inputs: CalcInputs, data: GameData): LastCalcSummary {
    val s = buildState(inputs, data)
    return LastCalcSummary(
        s.attacker.species, s.move.name, s.defender.species,
        formatRange(s.result.minPercent, s.result.maxPercent), badgeText(s.ko), s.verdict.kind,
    )
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val data: GameData,
    private val updates: UpdateController,
    teams: Flow<TeamsState>,
    recent: Flow<List<String>> = emptyFlow(),
    favorites: Flow<Set<String>> = emptyFlow(),
    lastCalc: Flow<String?> = emptyFlow(),
    format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
    epochDay: Long = LocalDate.now().toEpochDay(),
) : ViewModel() {
    private val _state = MutableStateFlow(
        HomeUiState(
            loading = false, regulation = data.regulation, rules = data.rules,
            quiz = dailyQuiz(data, epochDay),
            update = updates.state.value,
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")
    private val tools by lazy { searchTools() }

    init {
        teams.onEach { t ->
            val next = if (t.error) HomeTeams.Error else HomeTeams.Loaded(teamListItems(t.teams, data))
            _state.update { it.copy(teams = next) }
        }.catch { _state.update { it.copy(teams = HomeTeams.Error) } }.launchIn(viewModelScope)
        // A failed read leaves that row or card in its empty state; none of these is worth an error screen.
        recent.onEach { ids -> _state.update { it.copy(recent = ids.mapNotNull(data.speciesById::get)) } }
            .catch { }.launchIn(viewModelScope)
        favorites.onEach { ids ->
            // A DataStore string set has no order; dex order keeps the row stable.
            val list = ids.mapNotNull(data.speciesById::get).sortedWith(compareBy({ s -> s.num }, { s -> s.name }))
            _state.update { it.copy(favorites = list) }
        }.catch { }.launchIn(viewModelScope)
        // Calc applies the current battle format when it restores a saved calc, so the card scores it the same way.
        combine(lastCalc, format) { json, f -> json to f }.onEach { (json, f) ->
            val summary = runCatching<HomeLastCalc> {
                decodeLastCalc(json, data)?.let { i ->
                    HomeLastCalc.Some(lastCalcSummary(i.copy(field = i.field.copy(doubles = f == BattleFormat.DOUBLES)), data))
                } ?: HomeLastCalc.None
            }.getOrDefault(HomeLastCalc.None)
            _state.update { it.copy(lastCalc = summary) }
        }.catch { }.launchIn(viewModelScope)
        updates.state.onEach { s -> _state.update { it.copy(update = s) } }.launchIn(viewModelScope)
        queries.debounce(150)
            .mapLatest { q ->
                if (q.isBlank()) null else withContext(Dispatchers.Default) {
                    val teams = (_state.value.teams as? HomeTeams.Loaded)?.teams.orEmpty()
                    Triple(search(q, data), matchTools(q, tools), matchTeams(q, teams))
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

    fun onQuizAnswer(a: Double) = _state.update { if (it.quizAnswer == null) it.copy(quizAnswer = a) else it }
    fun onUpdate() = updates.startUpdate()
    fun onConfirmInstall() = updates.confirmInstall()
    fun onDismissUpdate() = updates.dismiss()
}
