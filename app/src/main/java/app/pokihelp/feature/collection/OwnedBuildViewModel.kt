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
import app.pokihelp.feature.teams.slotWithMovesReordered
import app.pokihelp.feature.teams.slotWithSpecies
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private const val NEW_BUILD_ID = "new_build_id"
private const val DRAFT = "build_draft"
private val json = Json { ignoreUnknownKeys = true }

sealed interface OwnedBuildState {
    data object Loading : OwnedBuildState
    /** The species or the build isn't there (deleted elsewhere, or not in this data). */
    data object Missing : OwnedBuildState
    data object Unreadable : OwnedBuildState
    /** [index]: the build's place under its Pokémon, for "Build 2". [changed]: it differs from what was opened, so leaving asks. */
    data class Ready(val build: OwnedBuild, val index: Int, val changed: Boolean = false) : OwnedBuildState
}

/**
 * One owned build (spec 6.6) as a draft: nothing is written until [save]. The draft is kept in [handle], so it is still there after
 * Android ends the app in the background, and when new game data arrives ([onData]). A new build ([buildId] null) gets its id once, so
 * saving twice never makes two.
 */
class OwnedBuildViewModel(
    private var data: GameData, private val store: CollectionStore, private val speciesId: String, private val buildId: String?, private val saveScope: CoroutineScope,
    private val handle: SavedStateHandle, clock: () -> Long = System::currentTimeMillis, private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(), BuildActions {
    private val writer = CollectionWriter(store, clock)
    private val edits get() = BuildEdits(data)
    private val key get() = data.speciesById[speciesId]?.let(::ownedKey)
    private val _state = MutableStateFlow<OwnedBuildState>(OwnedBuildState.Loading)
    val state: StateFlow<OwnedBuildState> = _state.asStateFlow()
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()
    private var opened: OwnedBuild? = null

    init { load() }

    /** New game data while the page is open: the draft stays, without what the new data no longer allows ([BuildEdits.fitted]). */
    fun onData(new: GameData) {
        if (new === data) return
        data = new
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val s = store.state.first()
            val base = key?.let(data.speciesById::get)
            val builds = s.entries.firstOrNull { it.speciesId == key }?.builds.orEmpty()
            val fresh = if (buildId == null) handle.get<String>(NEW_BUILD_ID) ?: newId().also { handle[NEW_BUILD_ID] = it } else null
            val draft = handle.get<String>(DRAFT)?.let { runCatching { json.decodeFromString(OwnedBuild.serializer(), it) }.getOrNull() }
            _state.value = when {
                s.error -> OwnedBuildState.Unreadable
                base == null -> OwnedBuildState.Missing
                fresh != null -> ready(OwnedBuild(fresh, slot = slotWithSpecies(TeamSlot(), base)), builds.size, draft)
                else -> builds.indexOfFirst { it.id == buildId }.let { i -> if (i < 0) OwnedBuildState.Missing else ready(builds[i], i, draft) }
            }
        }
    }

    private fun ready(from: OwnedBuild, index: Int, draft: OwnedBuild?): OwnedBuildState.Ready {
        opened = from
        val build = draft?.takeIf { it.id == from.id }?.let { it.copy(slot = edits.fitted(it.slot)) } ?: from
        return OwnedBuildState.Ready(build, index, build != from)
    }

    private fun change(f: (OwnedBuild) -> OwnedBuild) {
        val now = _state.value as? OwnedBuildState.Ready ?: return
        val next = f(now.build)
        if (next == now.build) return
        _state.value = now.copy(build = next, changed = next != opened)
        handle[DRAFT] = json.encodeToString(OwnedBuild.serializer(), next)
    }

    /** Writes the build under its Pokémon, then [onSaved], unless it was edited again meanwhile: that edit stays as a draft. Runs in the app's scope, so leaving never cuts a save. */
    fun save(onSaved: () -> Unit = {}) {
        val now = _state.value as? OwnedBuildState.Ready ?: return
        val build = now.build
        val under = key ?: return
        saveScope.launch {
            val ok = writer.write { upsertBuild(it, under, build, writer.now) }
            _saveFailed.value = !ok
            if (ok) withContext(Dispatchers.Main.immediate) { saved(build, onSaved) }
        }
    }

    private fun saved(build: OwnedBuild, onSaved: () -> Unit) {
        opened = build
        val current = _state.value as? OwnedBuildState.Ready
        val edited = current != null && current.build != build
        if (current != null) _state.value = current.copy(changed = edited)
        if (edited) return
        handle.remove<String>(DRAFT)
        onSaved()
    }

    private fun slot(f: (TeamSlot) -> TeamSlot) = change { it.copy(slot = f(it.slot)) }

    override fun onLabel(text: String) = change { it.copy(label = text.take(BUILD_LABEL_MAX)) }
    override fun onAbility(id: String) = slot { edits.ability(it, id) }
    override fun onItem(id: String?) = slot { edits.item(it, id) }
    override fun onNature(n: Nature) = slot { edits.nature(it, n) }
    override fun onSp(stat: Stat, value: Int) = slot { edits.sp(it, stat, value) }
    override fun onMove(index: Int, id: String?) = slot { edits.move(it, index, id) }
    /** Drag to reorder: the chosen move at place [from] goes where the one at place [to] is ([slotWithMovesReordered]). */
    override fun onMoveOrder(from: Int, to: Int) = slot { slotWithMovesReordered(it, from, to) }
}
