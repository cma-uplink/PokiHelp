package app.pokihelp.feature.collection

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.teams.teamRoster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** Bulk add (spec 6.5): the ticks live here until Save, so they survive rotation. Upcoming species are never listed. */
class BulkAddViewModel(
    private var data: GameData, store: CollectionStore, private val handle: SavedStateHandle, clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val writer = CollectionWriter(store, clock)
    var roster by mutableStateOf(bulkRoster(data))
        private set

    val state: StateFlow<CollectionState?> = store.state.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _ticked = MutableStateFlow<Set<String>?>(null)
    /** Null until the collection is read; then the owned ids as ticked now, or the ticks saved before Android killed the app. */
    val ticked: StateFlow<Set<String>?> = _ticked.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    init {
        // Ticks are kept in the saved state too, so ticks made before Android kills the app in the background come back with it.
        val saved = handle.get<ArrayList<String>>(TICKED_KEY)?.toSet()
        viewModelScope.launch { store.state.first().takeUnless { it.error }?.let { s -> _ticked.update { it ?: saved?.let { t -> known(t, s.ids) } ?: s.ids } } }
    }

    /** New game data while the page is open: the ticks stay, but for a Pokémon that is gone from it. An owned one keeps its tick, so nothing is removed unasked. */
    fun onData(new: GameData) {
        if (new === data) return
        data = new
        roster = bulkRoster(new)
        tick { known(it, owned()) }
    }

    private fun known(ticks: Set<String>, owned: Set<String>): Set<String> = roster.mapTo(HashSet()) { it.id }.let { ids -> ticks.filterTo(LinkedHashSet()) { it in ids || it in owned } }

    fun toggle(id: String) = tick { if (id in it) it - id else it + id }
    fun tickAll(ids: List<String>) = tick { it + ids }
    fun clearAll(ids: List<String>) = tick { it - ids.toSet() }

    private fun tick(change: (Set<String>) -> Set<String>) {
        val t = _ticked.updateAndGet { it?.let(change) } ?: return
        handle[TICKED_KEY] = ArrayList(t)
    }

    /** Owned now, as last read. */
    fun owned(): Set<String> = state.value?.ids.orEmpty()

    fun save(onSaved: () -> Unit) {
        val t = _ticked.value ?: return
        viewModelScope.launch {
            if (writer.write { applyTicks(it, t, writer.now) }) onSaved() else _saveFailed.value = true
        }
    }
}

private fun bulkRoster(data: GameData) = teamRoster(data).filter { !it.isUpcoming }

private const val TICKED_KEY = "bulk-add-ticked"
