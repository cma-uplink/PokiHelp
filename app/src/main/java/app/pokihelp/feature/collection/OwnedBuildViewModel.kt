package app.pokihelp.feature.collection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.slotWithMovesReordered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private const val NEW_BUILD_ID = "new_build_id"

sealed interface OwnedBuildState {
    data object Loading : OwnedBuildState
    /** The species or the build isn't there (deleted elsewhere, or not in this data). */
    data object Missing : OwnedBuildState
    data object Unreadable : OwnedBuildState
    /** [index]: the build's place under its Pokémon, for "Build 2". */
    data class Ready(val build: OwnedBuild, val index: Int) : OwnedBuildState
}

/**
 * One owned build (spec 6.6), saved on every change. A new build ([buildId] null) is written on its first change, so opening
 * and leaving adds nothing. Saves run in [saveScope] (the app scope), so the last change survives leaving the screen.
 * A new build's id is kept in [handle], so after process death the page reopens that build instead of a blank second one.
 */
class OwnedBuildViewModel(
    data: GameData, private val store: CollectionStore, speciesId: String, buildId: String?, private val saveScope: CoroutineScope,
    handle: SavedStateHandle, clock: () -> Long = System::currentTimeMillis, newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val writer = CollectionWriter(store, clock)
    private val edits = BuildEdits(data)
    private val species = data.speciesById[speciesId]
    private val key = species?.let(::ownedKey)
    private val _state = MutableStateFlow<OwnedBuildState>(OwnedBuildState.Loading)
    val state: StateFlow<OwnedBuildState> = _state.asStateFlow()
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()
    private val saving = Mutex()
    private var saved: OwnedBuild? = null

    init {
        viewModelScope.launch {
            val s = store.state.first()
            val base = key?.let(data.speciesById::get)
            val builds = s.entries.firstOrNull { it.speciesId == key }?.builds.orEmpty()
            val fresh = if (buildId == null) handle.get<String>(NEW_BUILD_ID) ?: newId().also { handle[NEW_BUILD_ID] = it } else null
            val written = fresh?.let { id -> builds.indexOfFirst { it.id == id } } ?: -1 // written before the process went
            _state.value = when {
                s.error -> OwnedBuildState.Unreadable
                base == null -> OwnedBuildState.Missing
                written >= 0 -> OwnedBuildState.Ready(builds[written], written).also { saved = builds[written] }
                fresh != null -> OwnedBuildState.Ready(OwnedBuild(fresh, slot = slotWithSpecies(TeamSlot(), base)), builds.size)
                else -> builds.indexOfFirst { it.id == buildId }.let { i ->
                    if (i < 0) OwnedBuildState.Missing else OwnedBuildState.Ready(builds[i], i).also { saved = builds[i] }
                }
            }
        }
    }

    private fun change(f: (OwnedBuild) -> OwnedBuild) {
        val now = _state.value as? OwnedBuildState.Ready ?: return
        val next = f(now.build)
        if (next == now.build) return
        _state.value = now.copy(build = next)
        saveScope.launch {
            saving.withLock {
                // Only the newest copy is written; queued older saves find nothing left to do.
                val latest = (_state.value as? OwnedBuildState.Ready)?.build ?: return@withLock
                if (latest == saved) return@withLock
                val ok = writer.write { upsertBuild(it, key!!, latest, writer.now) }
                if (ok) saved = latest
                _saveFailed.value = !ok
            }
        }
    }

    private fun slot(f: (TeamSlot) -> TeamSlot) = change { it.copy(slot = f(it.slot)) }

    fun onLabel(text: String) = change { it.copy(label = text.take(BUILD_LABEL_MAX)) }
    fun onAbility(id: String) = slot { edits.ability(it, id) }
    fun onItem(id: String?) = slot { edits.item(it, id) }
    fun onNature(n: Nature) = slot { edits.nature(it, n) }
    fun onSp(stat: Stat, value: Int) = slot { edits.sp(it, stat, value) }
    fun onMove(index: Int, id: String?) = slot { edits.move(it, index, id) }
    /** Drag to reorder: the chosen move at place [from] goes where the one at place [to] is ([slotWithMovesReordered]). */
    fun onMoveOrder(from: Int, to: Int) = slot { slotWithMovesReordered(it, from, to) }
}
