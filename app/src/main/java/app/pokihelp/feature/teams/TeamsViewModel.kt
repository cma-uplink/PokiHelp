package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** A deleted team and where it was, so Undo puts it back in place. */
data class RemovedTeam(val team: Team, val index: Int)

/** An import that changed or dropped something: the saved team and what to tell the user. */
data class ImportedTeam(val id: String, val notes: List<String>)

const val SAVE_FAILED_MESSAGE = "Couldn't save your teams. Try again."

/** My Teams: the saved list and the actions on whole teams. Every write reports failure instead of crashing or going silent. */
class TeamsViewModel(private val data: GameData, private val store: TeamsStore, private val saver: TeamSaver) : ViewModel() {
    /** Null until the store has been read once. */
    val teams: StateFlow<TeamsState?> = store.teams.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    // Kept here, not in the screen, so the notes sheet survives rotation.
    private val _imported = MutableStateFlow<ImportedTeam?>(null)
    val imported: StateFlow<ImportedTeam?> = _imported.asStateFlow()
    fun dismissImported() { _imported.value = null }

    private var creating = false

    private fun newId() = UUID.randomUUID().toString()

    /**
     * The one place list writes happen: [onSaved] runs only after a successful save, otherwise the user hears about it.
     * Any failure but cancellation counts as "not saved"; [always] runs either way.
     */
    private fun write(onFailed: () -> Unit = {}, onSaved: () -> Unit = {}, always: () -> Unit = {}, change: (List<Team>) -> List<Team>) {
        viewModelScope.launch {
            try {
                val ok = try { store.update(change) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                if (ok) onSaved() else { onFailed(); _messages.trySend(SAVE_FAILED_MESSAGE) }
            } finally {
                always()
            }
        }
    }

    /** Adds an empty team at the top, then hands its id back so the screen can open it. A double tap makes one team. */
    fun create(onCreated: (String) -> Unit) {
        if (creating) return
        creating = true
        val id = newId()
        write(onSaved = { onCreated(id) }, always = { creating = false }) {
            listOf(Team(id, newTeamName(it.map(Team::name)))) + it
        }
    }

    fun rename(id: String, name: String) {
        val n = name.trim().ifEmpty { return }
        saver.rename(id, n)
        write { list -> list.map { if (it.id == id) it.copy(name = n) else it } }
    }

    fun duplicate(id: String) = write { list ->
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) list else list.toMutableList().apply { add(i + 1, duplicateTeam(list[i], newId(), list.map(Team::name))) }
    }

    /** Deletes the team; [onDeleted] gets the copy for Undo, taken from the list as it is at write time. */
    fun delete(id: String, onDeleted: (RemovedTeam) -> Unit) {
        var removed: RemovedTeam? = null
        write(onSaved = { removed?.let(onDeleted) }) { list ->
            val i = list.indexOfFirst { it.id == id }
            // Undo brings back the newest copy, including edits still waiting to be saved.
            if (i < 0) list else { removed = RemovedTeam(saver.pending.value[id] ?: list[i], i); list.filterIndexed { j, _ -> j != i } }
        }
    }

    /** [onFailed] lets the screen offer Undo again: the deleted team stays in memory until a restore succeeds. */
    fun restore(removed: RemovedTeam, onFailed: () -> Unit) = write(onFailed = onFailed) { list ->
        if (list.any { it.id == removed.team.id }) list
        else list.toMutableList().apply { add(removed.index.coerceAtMost(size), removed.team) }
    }

    /** Saves a pasted Showdown team as a new team. Null when the text holds no Pokémon we know. On a failed save the clipboard still has the paste. */
    fun import(text: String, onOpen: (String) -> Unit): ImportResult? = importText(text, onOpen, reviewed = false)

    /** [import] for a team whose notes the user already saw (scan preview): it opens straight away. */
    fun importReviewed(text: String, onOpen: (String) -> Unit): ImportResult? = importText(text, onOpen, reviewed = true)

    private fun importText(text: String, onOpen: (String) -> Unit, reviewed: Boolean): ImportResult? {
        val result = parseShowdownTeam(text, data).takeIf { it.slots.isNotEmpty() } ?: return null
        val id = newId()
        write(onSaved = { if (result.notes.isEmpty() || reviewed) onOpen(id) else _imported.value = ImportedTeam(id, result.notes) }) { list ->
            val names = list.map(Team::name)
            val name = result.name?.takeIf { it !in names } ?: result.name?.let { copyName(it, names) } ?: newTeamName(names)
            listOf(Team(id, name, result.slots + List(TEAM_SIZE - result.slots.size) { TeamSlot() })) + list
        }
        return result
    }
}
