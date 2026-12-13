package app.pokihelp.feature.speed

import androidx.lifecycle.ViewModel
import app.pokihelp.core.data.GameData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface SpeedActions {
    fun onQuery(q: String) {}
    fun onToggleType(type: String) {}
    fun onKind(k: StatKind) {}
    fun onLowestFirst(on: Boolean) {}
    fun onTailwind(on: Boolean) {}
    fun onTrickRoom(on: Boolean) {}
    fun onPin(speciesId: String?) {}
    fun onPinSp(sp: Int) {}
    fun onPinNature(n: SpeedNature) {}
    fun onPinMods(mods: SpeedMods) {}
}

class SpeedViewModel(private val data: GameData) : ViewModel(), SpeedActions {
    private val roster = speedRoster(data)
    private val inputs = MutableStateFlow(SpeedInputs())
    private val _state = MutableStateFlow(buildSpeedState(data, inputs.value, roster))
    val state: StateFlow<SpeedUiState> = _state.asStateFlow()

    private fun edit(f: (SpeedInputs) -> SpeedInputs) {
        inputs.update(f)
        _state.value = buildSpeedState(data, inputs.value, roster)
    }
    private fun editPin(f: (PinConfig) -> PinConfig) = edit { i -> i.copy(pin = i.pin?.let(f)) }

    override fun onQuery(q: String) = edit { it.copy(query = q) }
    override fun onToggleType(type: String) = edit { it.copy(types = if (type in it.types) it.types - type else it.types + type) }
    override fun onKind(k: StatKind) = edit { it.copy(kind = k) }
    override fun onLowestFirst(on: Boolean) = edit { it.copy(lowestFirst = on) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    override fun onPin(speciesId: String?) = edit { it.copy(pin = speciesId?.let { id -> PinConfig(id) }) }
    override fun onPinSp(sp: Int) = editPin { it.copy(sp = sp.coerceIn(0, 32)) }
    override fun onPinNature(n: SpeedNature) = editPin { it.copy(nature = n) }
    override fun onPinMods(mods: SpeedMods) = editPin { it.copy(mods = mods) }
}
