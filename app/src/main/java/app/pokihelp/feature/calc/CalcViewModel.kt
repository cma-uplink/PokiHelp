package app.pokihelp.feature.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import java.io.IOException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CalcSide { ATTACKER, DEFENDER }

/** Everything the calc screen can ask for. Default bodies let previews pass `object : CalcActions {}`. */
interface CalcActions {
    fun onSpecies(side: CalcSide, id: String) {}
    fun onMove(id: String) {}
    fun onBoost(delta: Int) {}
    fun onHits(delta: Int) {}
    fun onNature(side: CalcSide, nature: Nature) {}
    fun onSp(side: CalcSide, stat: Stat, value: Int) {}
    fun onItem(side: CalcSide, id: String?) {}
    fun onBurned(side: CalcSide, burned: Boolean) {}
    fun onIntimidate(on: Boolean) {}
    fun onField(field: Field) {}
    fun onTailwind(on: Boolean) {}
    fun onSwap() {}
    fun onPreset(p: FieldPreset) {}
    fun onClearField() {}
    fun onTrickRoom(on: Boolean) {}
    fun onCompare() {}
    fun onSwapCompare() {}
    fun onCloseCompare() {}
}

private const val SAVE_DEBOUNCE_MS = 500L

@OptIn(FlowPreview::class)
class CalcViewModel(
    private val data: GameData,
    format: Flow<BattleFormat>,
    savedCalc: Flow<String?> = flowOf(null),
    private val saveCalc: suspend (String) -> Unit = {},
) : ViewModel(), CalcActions {
    private val roster = calcRoster(data)
    private val attackers = attackerRoster(data, roster)
    private val _state = MutableStateFlow<CalcUiState?>(null)

    /** Null until the saved format is read, so a Singles user never sees a Doubles result first. */
    val state: StateFlow<CalcUiState?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Read once, before the first state, so a restored calc never flashes the defaults first.
            val restored = decodeLastCalc(savedCalc.catch { emit(null) }.firstOrNull(), data)
            // Doubles/Singles is app-wide (top bar); it decides spread damage and Reflect's strength. The first value seeds the state.
            format.collect { f ->
                val doubles = f == BattleFormat.DOUBLES
                _state.update { s ->
                    val i = s?.inputs ?: restored ?: defaultInputs(data)
                    build(i.copy(field = i.field.copy(doubles = doubles)))
                }
            }
        }
        // The opening state (restored or default) is not an edit, so it is skipped; Home then shows "Start a damage calc".
        _state.filterNotNull().map { it.inputs }.distinctUntilChanged().drop(1).debounce(SAVE_DEBOUNCE_MS)
            .onEach { i ->
                try { saveCalc(encodeLastCalc(i)) } catch (e: IOException) { /* only Home's shortcut is lost */ }
            }
            .launchIn(viewModelScope)
    }

    private fun build(inputs: CalcInputs) = buildState(inputs, data, roster, attackers)
    private fun edit(change: (CalcInputs) -> CalcInputs) = _state.update { s -> s?.let { build(change(it.inputs)) } }
    private fun editSide(side: CalcSide, change: (Side) -> Side) = edit {
        if (side == CalcSide.ATTACKER) it.copy(attacker = change(it.attacker)) else it.copy(defender = change(it.defender))
    }

    override fun onSpecies(side: CalcSide, id: String) {
        val species = data.speciesById[id] ?: return
        if (side == CalcSide.ATTACKER && species !in attackers) return
        editSide(side) { withSpecies(it, species, data) }
    }

    /** A whole build from Teams; ignored unless the species can attack in the calc. */
    fun onAttackerSide(side: Side) {
        if (data.speciesById[side.speciesId] in attackers) editSide(CalcSide.ATTACKER) { side }
    }

    override fun onMove(id: String) {
        if (_state.value?.moves?.none { it.move.id == id && it.supported } != false) return
        editSide(CalcSide.ATTACKER) { it.copy(moveId = id, hits = null) }
    }

    override fun onHits(delta: Int) {
        val range = _state.value?.hitRange ?: return
        editSide(CalcSide.ATTACKER) { it.copy(hits = ((it.hits ?: range.default) + delta).coerceIn(range.min, range.max)) }
    }

    override fun onBoost(delta: Int) = editSide(CalcSide.ATTACKER) { it.copy(boost = (it.boost + delta).coerceIn(-6, 6)) }
    override fun onNature(side: CalcSide, nature: Nature) = editSide(side) { it.copy(nature = nature) }
    override fun onSp(side: CalcSide, stat: Stat, value: Int) =
        editSide(side) { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onItem(side: CalcSide, id: String?) {
        if (id !in CALC_ITEMS) return
        editSide(side) { s -> if (data.speciesById[s.speciesId]?.isMega == true) s else s.copy(item = id) }
    }

    // A burn only changes damage when its owner attacks, so the defender's burn is ignored.
    override fun onBurned(side: CalcSide, burned: Boolean) {
        if (side == CalcSide.ATTACKER) editSide(side) { it.copy(burned = burned) }
    }
    override fun onIntimidate(on: Boolean) = editSide(CalcSide.DEFENDER) { it.copy(intimidate = on) }
    override fun onField(field: Field) = edit { it.copy(field = field.copy(doubles = it.field.doubles)) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onSwap() = edit(::swapSides)
    override fun onPreset(p: FieldPreset) = edit { togglePreset(it, p) }
    override fun onClearField() = edit(::clearField)
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    override fun onCompare() = edit { it.copy(compare = it.attacker) }
    override fun onSwapCompare() = edit { i -> i.compare?.let { i.copy(attacker = it, compare = i.attacker) } ?: i }
    override fun onCloseCompare() = edit { it.copy(compare = null) }
}
