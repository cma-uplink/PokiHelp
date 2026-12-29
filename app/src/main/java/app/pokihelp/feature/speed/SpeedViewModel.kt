package app.pokihelp.feature.speed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.withStat
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.LatestWins
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.feature.calc.onceWhileOpen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

interface SpeedActions {
    fun onQuery(q: String) {}
    fun onTypes(types: Set<String>) {}
    fun onKind(k: StatKind) {}
    fun onLowestFirst(on: Boolean) {}
    fun onTailwind(on: Boolean) {}
    fun onTrickRoom(on: Boolean) {}
    fun onPin(speciesId: String?) {}
    fun onPinSp(sp: Int) {}
    fun onPinNature(n: Nature) {}
    fun onPinAs(pin: PinConfig) {}
    fun onPinMods(mods: SpeedMods) {}
    fun onTeamMode(on: Boolean) {}
    fun onTeam(id: String) {}
    fun onMyTailwind(on: Boolean) {}
    fun onWeather(w: Weather) {}
    fun onElectric(on: Boolean) {}
    fun onEveryone(mods: SpeedMods) {}
    fun onClearModifiers() {}
    fun onVersus32(on: Boolean) {}
}

class SpeedViewModel(
    private var data: GameData, teams: Flow<TeamsState> = emptyFlow(),
    usage: Flow<BestUsagePair?> = emptyFlow(), format: Flow<BattleFormat> = emptyFlow(),
    private val saved: SavedStateHandle = SavedStateHandle(),
    /** MetaRepository.loadLiveSets for the top 50, asked once per format while the tool is open ([onScreen]). */
    private val loadSets: suspend (doubles: Boolean) -> Unit = {},
    /** Where the list is worked out after an edit; tests pass Dispatchers.Unconfined so it happens in the call. */
    work: CoroutineDispatcher = Dispatchers.Default,
    /** The game data in use: a newer one keeps everything the player set and works the table out again. */
    games: Flow<GameData> = emptyFlow(),
) : ViewModel(), SpeedActions {
    private var roster = Rosters.of(data).calc // speedRoster is the calc roster: worked out once per game data
    // The whole roster's tiers are rebuilt on [work]; a newer edit replaces one still working (spec item 8).
    private val builds = LatestWins<SpeedUiState>(viewModelScope, work)
    // Pin, chips, filters and search survive process death; a bad or old saved value just starts fresh.
    private val inputs = MutableStateFlow(saved.get<String>(KEY)?.let { runCatching { Json.decodeFromString<SpeedInputs>(it) }.getOrNull() } ?: SpeedInputs())
    private var searchJob: Job? = null
    private var teamList: List<Team> = emptyList()
    private var best: BestUsagePair? = null
    private val setsAsked = java.util.concurrent.ConcurrentHashMap.newKeySet<Boolean>()
    private val screenOpen = MutableStateFlow(true) // its screen makes it, so it starts open
    private var doubles = true
    private val _state = MutableStateFlow(buildSpeedState(data, inputs.value, roster))
    val state: StateFlow<SpeedUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            games.collect { d ->
                if (d === data) return@collect
                data = d
                roster = withContext(work) { Rosters.of(d).calc }
                // A pinned Pokémon the new data no longer has is let go.
                edit { i -> i.copy(pin = i.pin?.takeIf { it.speciesId in d.speciesById }) }
            }
        }
        // TeamsStore.teams already turns a read failure into an empty error state, so this never throws on disk errors.
        viewModelScope.launch { teams.collect { teamList = it.teams; rebuild() } }
        viewModelScope.launch { usage.collect { best = it; rebuild() } }
        viewModelScope.launch {
            format.collect {
                doubles = it == BattleFormat.DOUBLES
                val d = doubles // the field moves on with the format; the load is for this one
                if (setsAsked.add(d)) launch { onceWhileOpen(screenOpen) { loadSets(d) } }
                rebuild()
            }
        }
    }

    /** The Speed screen is shown (true) or left (false): the live-set load waits only while it is shown. */
    fun onScreen(open: Boolean) { screenOpen.value = open }

    private fun rebuild() {
        // Read here, on the main thread, where they change.
        val i = inputs.value
        val teams = teamList
        val usage = best
        val d = doubles
        val data = data
        val roster = roster
        // Lands with the inputs as they are now: a key typed while this worked must stay in the field (the next build catches up).
        builds.run({ buildSpeedState(data, i, roster, teams, usage, d) }, { _state.value = it.copy(inputs = inputs.value) })
    }

    /** The chips, the SP slider and the pin show the new inputs at once; the list behind them follows when [rebuild] lands. */
    private fun edit(f: (SpeedInputs) -> SpeedInputs) {
        searchJob?.cancel()
        inputs.update(f)
        saved[KEY] = Json.encodeToString(SpeedInputs.serializer(), inputs.value)
        _state.update { it.copy(inputs = inputs.value) }
        rebuild()
    }
    private fun editPin(f: (PinConfig) -> PinConfig) = edit { i -> i.copy(pin = i.pin?.let(f)) }

    /** The field shows each key at once; the list (whole roster plus the meta share) rebuilds once typing pauses. */
    override fun onQuery(q: String) {
        searchJob?.cancel()
        inputs.update { it.copy(query = q) }
        saved[KEY] = Json.encodeToString(SpeedInputs.serializer(), inputs.value)
        _state.update { it.copy(inputs = inputs.value) }
        searchJob = viewModelScope.launch { delay(SEARCH_DEBOUNCE_MS); rebuild() }
    }
    override fun onTypes(types: Set<String>) = edit { it.copy(types = types) }
    /** My team is Speed only, so another stat leaves it, as switching My team off does (the tabs stay, so nobody is stuck on Speed). */
    override fun onKind(k: StatKind) = edit { (if (k == StatKind.SPE) it else withTeamMode(it, false)).copy(kind = k) }
    override fun onLowestFirst(on: Boolean) = edit { it.copy(lowestFirst = on) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    /** A new pin starts at 32 SP with the best nature and none of the last one's own modifiers. */
    override fun onPin(speciesId: String?) = edit { it.copy(pin = speciesId?.let { id -> PinConfig(id) }) }
    /** A team member brings its own Stat Points, nature and Scarf. */
    override fun onPinAs(pin: PinConfig) = edit { it.copy(pin = pin) }
    override fun onPinSp(sp: Int) = edit { i ->
        val n = sp.coerceIn(0, MAX_SP)
        i.copy(pin = i.pin?.let { p -> p.copy(sp = n, spread = i.kind.stat?.let { st -> p.spread?.withStat(st, n) }) })
    }
    override fun onPinNature(n: Nature) = editPin { it.copy(natureOf = n) }
    override fun onPinMods(mods: SpeedMods) = editPin { it.copy(mods = mods) }

    /** My team mode is Speed only (spec ruling 15). */
    override fun onTeamMode(on: Boolean) = edit { withTeamMode(it, on).copy(kind = if (on) StatKind.SPE else it.kind) }
    override fun onTeam(id: String) = edit { it.copy(teamId = id) }
    override fun onMyTailwind(on: Boolean) = edit { it.copy(myTailwind = on) }
    override fun onWeather(w: Weather) = edit { it.copy(weather = w) }
    override fun onElectric(on: Boolean) = edit { it.copy(electric = on) }
    override fun onEveryone(mods: SpeedMods) = edit { it.copy(everyone = mods) }
    override fun onVersus32(on: Boolean) = edit { it.copy(versus32 = on) }
    /** What the Modifiers sheet shows; the pin's own stay (they stand under Adjust). */
    override fun onClearModifiers() = edit {
        it.copy(weather = Weather.NONE, electric = false, tailwind = false, myTailwind = false, trickRoom = false, everyone = SpeedMods())
    }

    private companion object {
        const val KEY = "speed-inputs"
        const val SEARCH_DEBOUNCE_MS = 150L
    }
}
