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
 * Android ends the app in the background. A new build ([buildId] null) gets its id once, so saving twice never makes two.
 */
class OwnedBuildViewModel(
    private val data: GameData, private val store: CollectionStore, speciesId: String, buildId: String?, private val saveScope: CoroutineScope,
    private val handle: SavedStateHandle, clock: () -> Long = System::currentTimeMillis, newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(), BuildActions {
    private val writer = CollectionWriter(store, clock)
    private val edits = BuildEdits(data)
    private val species = data.speciesById[speciesId]
    private val key = species?.let(::ownedKey)
    private val _state = MutableStateFlow<OwnedBuildState>(OwnedBuildState.Loading)
    val state: StateFlow<OwnedBuildState> = _state.asStateFlow()
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()
    private var opened: OwnedBuild? = null

    init {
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
        val build = draft?.takeIf { it.id == from.id } ?: from
        return OwnedBuildState.Ready(build, index, build != from)
    }

    private fun change(f: (OwnedBuild) -> OwnedBuild) {
        val now = _state.value as? OwnedBuildState.Ready ?: return
        val next = f(now.build)
        if (next == now.build) return
        _state.value = now.copy(build = next, changed = next != opened)
        handle[DRAFT] = json.encodeToString(OwnedBuild.serializer(), next)
    }

    /** Writes the build under its Pokémon, an empty name filled in ([namedBuild]), then [onSaved]. Runs in the app's scope, so leaving never cuts a save. */
    fun save(onSaved: () -> Unit = {}) {
        val now = _state.value as? OwnedBuildState.Ready ?: return
        val build = namedBuild(now.build, data)
        saveScope.launch {
            val ok = writer.write { upsertBuild(it, key!!, build, writer.now) }
            _saveFailed.value = !ok
            if (!ok) return@launch
            opened = build
            handle.remove<String>(DRAFT)
            _state.value = now.copy(build = build, changed = false)
            withContext(Dispatchers.Main.immediate) { onSaved() }
        }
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
