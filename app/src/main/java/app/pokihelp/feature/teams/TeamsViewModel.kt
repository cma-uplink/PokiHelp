package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.feature.collection.OwnedAdded
import app.pokihelp.feature.collection.mergeOwned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** A deleted team and where it was, so Undo puts it back in place. */
data class RemovedTeam(val team: Team, val index: Int)

/** An import that changed or dropped something: the saved team and what to tell the user. */
data class ImportedTeam(val id: String, val notes: List<String>)

const val SAVE_FAILED_MESSAGE = "Couldn't save your teams. Try again."

/** My Teams: the saved list and the actions on whole teams. Every write reports failure instead of crashing or going silent. */
/** [collection]: My Pokémon, saved in and restored from the backup file (spec 6.1). */
class TeamsViewModel(
    private val data: GameData, private val store: TeamsStore, private val saver: TeamSaver, private val collection: CollectionStore? = null,
) : ViewModel() {
    /** Whether My Pokémon has entries: a collection alone can be backed up (no teams needed). */
    val hasOwned: StateFlow<Boolean> = (collection?.state?.map { it.entries.isNotEmpty() } ?: flowOf(false))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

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
            if (i < 0) list else { removed = RemovedTeam(saver.pending.value[id]?.copy(folder = list[i].folder) ?: list[i], i); list.filterIndexed { j, _ -> j != i } }
        }
    }

    /** [onFailed] lets the screen offer Undo again: the deleted team stays in memory until a restore succeeds. */
    fun restore(removed: RemovedTeam, onFailed: () -> Unit) = write(onFailed = onFailed) { list ->
        if (list.any { it.id == removed.team.id }) list
        else list.toMutableList().apply { add(removed.index.coerceAtMost(size), removed.team) }
    }

    /** Saves a pasted Showdown team as a new team. Null when the text holds no Pokémon we know. On a failed save the clipboard still has the paste. */
    fun import(text: String, onOpen: (String) -> Unit): ImportResult? {
        val result = parseShowdownTeam(text, data).takeIf { it.slots.isNotEmpty() } ?: return null
        val id = newId()
        write(onSaved = { if (result.notes.isEmpty()) onOpen(id) else _imported.value = ImportedTeam(id, result.notes) }) { list ->
            listOf(teamFromImport(result, id, list.map(Team::name))) + list
        }
        return result
    }

    /** Moves a team into [folder] (cleaned; blank is No folder). */
    fun moveToFolder(id: String, folder: String) = changeFolders { teamMovedTo(it, id, cleanFolderName(folder)) }

    fun renameFolder(from: String, to: String) {
        val name = cleanFolderName(to) ?: return
        changeFolders { folderRenamed(it, from, name) }
    }

    /** Its teams move to No folder; no team is deleted. [onDeleted] gets the ids moved, for Undo. */
    fun deleteFolder(name: String, onDeleted: (List<String>) -> Unit = {}) {
        var moved = emptyList<String>()
        write(onSaved = { onDeleted(moved) }) { list ->
            moved = list.filter { it.folder == name }.map(Team::id)
            list.map { folderRenamed(it, name, null) }
        }
    }

    /** Undo for [deleteFolder]: puts those teams back, unless they were moved somewhere else meanwhile. */
    fun undoDeleteFolder(name: String, ids: List<String>) =
        changeFolders { if (it.id in ids && it.folder == null) it.copy(folder = name) else it }

    private fun changeFolders(onSaved: () -> Unit = {}, change: (Team) -> Team) {
        write(onSaved = onSaved) { list -> list.map(change) }
    }

    /** What a backup writes: the file's text, and how many saved teams couldn't be read and so are not in it. */
    data class Backup(val json: String, val unreadable: Int)

    /** Every readable team with unsaved editor changes (the stored folder wins). Null when the store can't be read. */
    suspend fun backupJson(): Backup? {
        val s = store.teams.first()
        if (s.error) return null
        val pending = saver.pending.value
        // My Pokémon go along when readable; a collection that can't be read never blocks the teams backup.
        val owned = collection?.state?.first()?.takeUnless { it.error }?.entries.orEmpty()
        return Backup(withContext(Dispatchers.Default) { encodeBackup(s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }, owned) }, s.unreadable)
    }

    /** Validates a backup file and adds its teams (see [mergeRestored]); the outcome is a snackbar message. */
    fun restoreBackup(text: String) {
        viewModelScope.launch {
            when (val r = withContext(Dispatchers.Default) { decodeBackup(text) }) {
                is BackupRead.Bad -> _messages.trySend(r.message)
                is BackupRead.Ok -> {
                    // My Pokémon first (spec 6.1 merge); a failed save is said in the message (the file still has them).
                    var owned: OwnedAdded? = null
                    var ownedFailed = false
                    if (r.owned.isNotEmpty() && collection != null) {
                        val ok = try { collection.update { mergeOwned(it, r.owned, ::newId).also { m -> owned = m }.entries } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                        if (!ok) { owned = null; ownedFailed = true }
                    }
                    var merged: MergeResult? = null
                    write(onSaved = { merged?.let { _messages.trySend(restoreMessage(it, r.skipped, owned, ownedFailed)) } }) { list ->
                        mergeRestored(list, r.teams, ::newId).also { merged = it }.teams
                    }
                }
            }
        }
    }

    fun say(message: String) { _messages.trySend(message) }
}
