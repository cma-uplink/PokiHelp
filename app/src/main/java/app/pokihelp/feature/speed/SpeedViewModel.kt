package app.pokihelp.feature.speed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface SpeedActions {
    fun onQuery(q: String) {}
    fun onTypes(types: Set<String>) {}
    fun onKind(k: StatKind) {}
    fun onLowestFirst(on: Boolean) {}
    fun onTailwind(on: Boolean) {}
    fun onTrickRoom(on: Boolean) {}
    fun onPin(speciesId: String?) {}
    fun onPinSp(sp: Int) {}
    fun onPinNature(n: SpeedNature) {}
    fun onPinMods(mods: SpeedMods) {}
    fun onTeamMode(on: Boolean) {}
    fun onTeam(id: String) {}
    fun onMyTailwind(on: Boolean) {}
    fun onWeather(w: Weather) {}
}

class SpeedViewModel(
    private val data: GameData, teams: Flow<TeamsState> = emptyFlow(),
    usage: Flow<UsageFile?> = emptyFlow(), format: Flow<BattleFormat> = emptyFlow(),
) : ViewModel(), SpeedActions {
    private val roster = speedRoster(data)
    private val inputs = MutableStateFlow(SpeedInputs())
    private var teamList: List<Team> = emptyList()
    private var usageFile: UsageFile? = null
    private var doubles = true
    private val _state = MutableStateFlow(buildSpeedState(data, inputs.value, roster))
    val state: StateFlow<SpeedUiState> = _state.asStateFlow()

    init {
        // TeamsStore.teams already turns a read failure into an empty error state, so this never throws on disk errors.
        viewModelScope.launch { teams.collect { teamList = it.teams; rebuild() } }
        viewModelScope.launch { usage.collect { usageFile = it; rebuild() } }
        viewModelScope.launch { format.collect { doubles = it == BattleFormat.DOUBLES; rebuild() } }
    }

    private fun rebuild() { _state.value = buildSpeedState(data, inputs.value, roster, teamList, usageFile, doubles) }

    private fun edit(f: (SpeedInputs) -> SpeedInputs) {
        inputs.update(f)
        rebuild()
    }
    private fun editPin(f: (PinConfig) -> PinConfig) = edit { i -> i.copy(pin = i.pin?.let(f)) }

    override fun onQuery(q: String) = edit { it.copy(query = q) }
    override fun onTypes(types: Set<String>) = edit { it.copy(types = types) }
    override fun onKind(k: StatKind) = edit { it.copy(kind = k) }
    override fun onLowestFirst(on: Boolean) = edit { it.copy(lowestFirst = on) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    /** A new pin keeps the old one's SP, nature and modifiers: they stay on screen as chips, so a reset would surprise. */
    override fun onPin(speciesId: String?) = edit { it.copy(pin = speciesId?.let { id -> it.pin?.copy(speciesId = id) ?: PinConfig(id) }) }
    override fun onPinSp(sp: Int) = editPin { it.copy(sp = sp.coerceIn(0, 32)) }
    override fun onPinNature(n: SpeedNature) = editPin { it.copy(nature = n) }
    override fun onPinMods(mods: SpeedMods) = editPin { it.copy(mods = mods) }

    /** My team mode is Speed only (spec ruling 15). */
    override fun onTeamMode(on: Boolean) = edit { it.copy(teamMode = on, kind = if (on) StatKind.SPE else it.kind) }
    override fun onTeam(id: String) = edit { it.copy(teamId = id) }
    override fun onMyTailwind(on: Boolean) = edit { it.copy(myTailwind = on) }
    override fun onWeather(w: Weather) = edit { it.copy(weather = w) }
}
