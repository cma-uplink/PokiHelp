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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.gradeView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** A deleted team and where it was, so Undo puts it back in place. */
data class RemovedTeam(val team: Team, val index: Int)

/** [list] without team [id], and the copy Undo brings back: the newest one, including edits still waiting to be saved. Null when it isn't there. */
fun removedFrom(list: List<Team>, id: String, pending: Team?): Pair<List<Team>, RemovedTeam>? {
    val i = list.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return null
    return list.filterIndexed { j, _ -> j != i } to RemovedTeam(pending?.copy(folder = list[i].folder) ?: list[i], i)
}

/** [removed] back where it was; nothing changes when it is already there. */
fun restoredTo(list: List<Team>, removed: RemovedTeam): List<Team> =
    if (list.any { it.id == removed.team.id }) list
    else list.toMutableList().apply { add(removed.index.coerceAtMost(size), removed.team) }

/**
 * UI wave B18: "edited 2 h ago" for a team last changed at [at] (epoch ms), seen at [now]: just now, minutes, hours, yesterday,
 * days, then the date ("edited 12 Nov", with the year when it is not this year's).
 */
fun editedAgo(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val mins = (now - at).coerceAtLeast(0) / 60_000
    val then = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return "edited " + when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "${mins / 60} h ago"
        then == today.minusDays(1) || mins < 48 * 60 -> "yesterday"
        mins < 7 * 24 * 60 -> "${mins / (24 * 60)} d ago"
        then.year == today.year -> then.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
        else -> then.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }
}

/**
 * A team card's line under the name, longest first so the card shows the first that fits: "Doubles · M-D · edited 2 h ago",
 * "Doubles · edited 2 h ago", "edited 2 h ago". [format] is the pill's text (the grade is for that format); no stamp shows the format alone.
 */
fun teamCardLines(format: String?, regulation: String?, editedAt: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<String> {
    val edited = editedAt?.let { editedAgo(it, now, zone) }
    val full = listOfNotNull(format, regulation).joinToString(" · ").ifEmpty { null }
    return listOfNotNull(
        listOfNotNull(full, edited).joinToString(" · ").ifEmpty { null },
        if (regulation != null && format != null) listOfNotNull(format, edited).joinToString(" · ") else null,
        edited,
    ).distinct()
}

/** What the list shows of a team's score: the [grade] tile and the one word on its worst open point. */
data class TeamGlance(val grade: GradeView, val warning: ListWarning? = null)

/** An import that changed or dropped something: the saved team and what to tell the user. */
data class ImportedTeam(val id: String, val notes: List<String>)

const val TOO_MUCH_SAVED = "There is too much saved for one backup file, so nothing was backed up."
const val NOTHING_YET = "Nothing to back up yet"
const val NOTHING_READ = "Nothing could be read, so nothing was backed up."
const val SAVE_FAILED_MESSAGE = "Couldn't save your teams. Try again."

/** My Teams: the saved list and the actions on whole teams. Every write reports failure instead of crashing or going silent. */
/** [collection]: My Pokémon (spec 6.1), and [extras]: everything else the user saves; both go in the backup file and come back from it. */
class TeamsViewModel(
    private val data: GameData, private val store: TeamsStore, private val saver: TeamSaver, private val collection: CollectionStore? = null,
    private val extras: BackupStores? = null,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** The team brain for the format in Settings; null (tests, previews) leaves the cards without a grade. */
    brains: Flow<TeamBrain>? = null,
) : ViewModel() {
    /** Null until the store has been read once. */
    val teams: StateFlow<TeamsState?> = store.teams.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** UI wave B18: when each team last changed, for "edited 2 h ago". */
    val edited: StateFlow<Map<String, Long>> = store.edited.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * Each team's grade tile and warning word, by id, worked out one team after the other off the main thread (as Home does); a team
     * whose six didn't change keeps its grade until the brain (the format) changes. Empty teams have none.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val glances: StateFlow<Map<String, TeamGlance>> = (brains?.let { b ->
        var cache: Pair<TeamBrain, MutableMap<List<TeamSlot>, TeamGlance?>>? = null
        combine(store.teams, b) { t, brain -> t.teams to brain }.transformLatest { (list, brain) ->
            val known = cache?.takeIf { it.first === brain }?.second ?: HashMap<List<TeamSlot>, TeamGlance?>().also { cache = brain to it }
            fun shown() = list.mapNotNull { t -> known[t.slots]?.let { t.id to it } }.toMap()
            emit(shown())
            list.filter { t -> t.slots.any { it.speciesId != null } && t.slots !in known }.forEach { t ->
                known[t.slots] = try { brain.score(t.slots).let { TeamGlance(gradeView(it), teamWarning(it, t.slots, data)) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                emit(shown())
            }
        }.flowOn(work).catch { }
    } ?: flowOf(emptyMap())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    // Kept here, not in the screen, so the notes sheet survives rotation.
    private val _imported = MutableStateFlow<ImportedTeam?>(null)
    val imported: StateFlow<ImportedTeam?> = _imported.asStateFlow()
    fun dismissImported() { _imported.value = null }

    private var creating = false
    private var importing = false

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
            removedFrom(list, id, saver.pending.value[id])?.let { (rest, gone) -> removed = gone; rest } ?: list
        }
    }

    /** [onFailed] lets the screen offer Undo again: the deleted team stays in memory until a restore succeeds. */
    fun restore(removed: RemovedTeam, onFailed: () -> Unit) = write(onFailed = onFailed) { restoredTo(it, removed) }

    /** Saves a pasted Showdown team as a new team. Null when the text holds no Pokémon we know. On a failed save the clipboard still has the paste. */
    fun import(text: String, onOpen: (String) -> Unit): ImportResult? {
        val result = readPastedTeam(text, data) ?: return null // Showdown text or a team code
        // A quick second tap while the first paste is saving would save the team twice; it still gets the result, so no "copy a team" message.
        if (importing) return result
        importing = true
        val id = newId()
        write(onSaved = { if (result.notes.isEmpty()) onOpen(id) else _imported.value = ImportedTeam(id, result.notes) }, always = { importing = false }) { list ->
            listOf(teamFromImport(result, id, list.map(Team::name))) + list
        }
        return result
    }

    /** Moves a team into [folder] (cleaned; blank is no folder). [onMoved] gets where it came from and where it is now, for Undo. */
    fun moveToFolder(id: String, folder: String, onMoved: (from: String?, to: String?) -> Unit = { _, _ -> }) {
        val to = cleanFolderName(folder)
        var from: String? = null
        write(onSaved = { if (from != to) onMoved(from, to) }) { list ->
            from = list.firstOrNull { it.id == id }?.folder
            list.map { teamMovedTo(it, id, to) }
        }
    }

    fun undoMove(id: String, from: String?, to: String?) = changeFolders { moveUndone(it, id, from, to) }

    fun renameFolder(from: String, to: String) {
        val name = cleanFolderName(to) ?: return
        changeFolders { folderRenamed(it, from, name) }
    }

    /** Its teams stay, without a folder. [onDeleted] gets the ids moved, for Undo. */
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

    /**
     * What a backup writes: the file's text, how many saved teams couldn't be read, the other parts not in it in full, and
     * whether team versions were left out for size. [problem]: why there is no backup; then nothing must be written.
     */
    data class Backup(
        val json: String, val unreadable: Int = 0, val missing: List<String> = emptyList(), val versionsLeftOut: Boolean = false, val problem: String? = null,
    )

    /**
     * Everything readable, teams with unsaved editor changes (the stored folder wins). A part that can't be read never blocks
     * the rest. [Backup.problem] says why there is nothing to write, including when there is nothing at all. [maxBytes]: team versions, the biggest part, are left out (unnamed ones first) when the file would be larger.
     */
    suspend fun backupJson(maxBytes: Int = BACKUP_MAX_BYTES): Backup = withContext(work) {
        val s = store.teams.first()
        val pending = saver.pending.value
        val teams = s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }
        val owned = collection?.state?.first()
        val missing = mutableListOf<String>()
        if (s.error) missing += "teams"
        if (owned != null && (owned.error || owned.unreadable > 0)) missing += "My Pokémon"
        val (more, notRead) = extras?.read(if (s.error) null else teams.map { it.id }) ?: (BackupExtras() to emptyList())
        missing += notRead
        val content = teams.isNotEmpty() || owned?.entries.orEmpty().isNotEmpty() || !more.isEmpty
        // Before the file picker opens, so no empty file is ever made.
        if (!content) return@withContext Backup("", problem = if (missing.isNotEmpty() || s.unreadable > 0) NOTHING_READ else NOTHING_YET)
        val named = more.history.mapValues { (_, v) -> v.filter { it.label != null } }.filterValues { it.isNotEmpty() }
        // Smaller each time: versions are by far the biggest part. Read back first: a file Restore would refuse is never written.
        for (history in listOf(more.history, named, emptyMap()).distinct()) {
            val text = encodeBackup(teams, owned?.entries.orEmpty(), more.copy(history = history))
            if (text.encodeToByteArray().size <= maxBytes && decodeBackup(text) is BackupRead.Ok) {
                return@withContext Backup(text, s.unreadable, missing, versionsLeftOut = history != more.history)
            }
        }
        Backup("", problem = TOO_MUCH_SAVED)
    }

    private val _restoring = MutableStateFlow(false)
    /** True while a backup is being restored. */
    val restoring: StateFlow<Boolean> = _restoring.asStateFlow()

    /**
     * Validates a backup file and adds what it has (see [mergeRestored]), off the main thread; the outcome is a snackbar
     * message. Once the file is read it runs to the end, so leaving the screen never restores half of it. Restoring again
     * adds nothing twice.
     */
    fun restoreBackup(text: String) {
        if (!_restoring.compareAndSet(false, true)) return
        viewModelScope.launch {
            val message = try {
                withContext(work) {
                    when (val r = decodeBackup(text)) {
                        is BackupRead.Bad -> r.message
                        is BackupRead.Ok -> withContext(NonCancellable) { restore(r) }
                    }
                }
            } finally {
                _restoring.value = false
            }
            _messages.trySend(message)
        }
    }

    /** Each part on its own: one that can't be saved is named in the message and never stops the others (the file still has it). */
    private suspend fun restore(r: BackupRead.Ok): String {
        var owned: OwnedAdded? = null
        var ownedFailed = false
        if (r.owned.isNotEmpty() && collection != null) {
            val ok = try { collection.update { mergeOwned(it, r.owned, ::newId).also { m -> owned = m }.entries } } catch (e: Exception) { false }
            if (!ok) { owned = null; ownedFailed = true }
        }
        var merged: MergeResult? = null
        val ok = try { store.update { list -> mergeRestored(list, r.teams, ::newId).also { merged = it }.teams } } catch (e: Exception) { false }
        val teams = merged?.takeIf { ok }
        val more = extras?.restore(r.extras, teams?.teams?.mapTo(HashSet()) { it.id }, teams?.ids.orEmpty()) ?: ExtrasRestored()
        // Versions kept for teams lost to a Start fresh go once a restore brings no team back for them.
        if (teams != null) store.teams.first().takeIf { !it.error && it.unreadable == 0 }?.let { now -> extras?.dropLostVersions(now.teams.mapTo(HashSet()) { it.id }) }
        // A backup without teams has none to fail.
        return restoreMessage(teams ?: MergeResult(emptyList(), 0, 0, 0).takeIf { r.teams.isEmpty() }, r.skipped, owned, ownedFailed, more)
    }

    /** For teams that can't be read, at the user's word only (see StoreFile). */
    suspend fun startFresh(): Boolean = store.startFresh()

    fun say(message: String) { _messages.trySend(message) }
}
