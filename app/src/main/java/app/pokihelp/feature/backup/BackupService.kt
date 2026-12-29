package app.pokihelp.feature.backup

import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.feature.collection.OwnedAdded
import app.pokihelp.feature.collection.mergeOwned
import app.pokihelp.feature.teams.BACKUP_MAX_BYTES
import app.pokihelp.feature.teams.BackupExtras
import app.pokihelp.feature.teams.BackupRead
import app.pokihelp.feature.teams.BackupStores
import app.pokihelp.feature.teams.ExtrasRestored
import app.pokihelp.feature.teams.MergeResult
import app.pokihelp.feature.teams.decodeBackup
import app.pokihelp.feature.teams.encodeBackup
import app.pokihelp.feature.teams.mergeRestored
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

const val TOO_MUCH_SAVED = "There is too much saved for one backup file, so nothing was backed up."
const val NOTHING_YET = "Nothing to back up yet"
const val NOTHING_READ = "Nothing could be read, so nothing was backed up."

/**
 * What a backup writes: the file's text, how many saved teams couldn't be read, the other parts not in it in full, and
 * whether team versions were left out for size. [problem]: why there is no backup; then nothing must be written.
 */
data class Backup(
    val json: String, val unreadable: Int = 0, val missing: List<String> = emptyList(), val versionsLeftOut: Boolean = false, val problem: String? = null,
)

/**
 * What a restore did. [teams]: null when the teams couldn't be saved. [skipped]: entries of the file that couldn't be read.
 * [owned]: what My Pokémon gained; null when the file had none or it couldn't be saved ([ownedFailed]). [savedAt]: the day the file was made, null in older files.
 */
data class RestoreReport(
    val teams: MergeResult?, val skipped: Int = 0, val owned: OwnedAdded? = null, val ownedFailed: Boolean = false,
    val extras: ExtrasRestored = ExtrasRestored(), val savedAt: LocalDate? = null,
)

sealed interface RestoreOutcome {
    data class Done(val report: RestoreReport) : RestoreOutcome
    /** Not a file we can read; nothing was changed. */
    data class Bad(val message: String) : RestoreOutcome
}

/** Backup and restore of everything the user saves, for Settings, the Teams menu and the damaged-data dialog. Restoring only adds. */
class BackupService(
    private val teams: TeamsStore, private val saver: TeamSaver, private val collection: CollectionStore? = null, private val extras: BackupStores? = null,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: CoroutineDispatcher = Dispatchers.Default,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private fun newId() = UUID.randomUUID().toString()

    /**
     * Everything readable, teams with unsaved editor changes (the stored folder wins). A part that can't be read never blocks
     * the rest. [Backup.problem] says why there is nothing to write, including when there is nothing at all. [maxBytes]: team
     * versions, the biggest part, are left out (unnamed ones first) when the file would be larger.
     */
    suspend fun backupJson(maxBytes: Int = BACKUP_MAX_BYTES): Backup = withContext(work) {
        val s = teams.teams.first()
        val pending = saver.pending.value
        val saved = s.teams.map { pending[it.id]?.copy(folder = it.folder) ?: it }
        val owned = collection?.state?.first()
        val missing = mutableListOf<String>()
        if (s.error) missing += "teams"
        if (owned != null && (owned.error || owned.unreadable > 0)) missing += "My Pokémon"
        val (more, notRead) = extras?.read(if (s.error) null else saved.map { it.id }) ?: (BackupExtras() to emptyList())
        missing += notRead
        val content = saved.isNotEmpty() || owned?.entries.orEmpty().isNotEmpty() || !more.isEmpty
        // Before the file picker opens, so no empty file is ever made.
        if (!content) return@withContext Backup("", problem = if (missing.isNotEmpty() || s.unreadable > 0) NOTHING_READ else NOTHING_YET)
        val named = more.history.mapValues { (_, v) -> v.filter { it.label != null } }.filterValues { it.isNotEmpty() }
        // Smaller each time: versions are by far the biggest part. Read back first: a file Restore would refuse is never written.
        for (history in listOf(more.history, named, emptyMap()).distinct()) {
            val text = encodeBackup(saved, owned?.entries.orEmpty(), more.copy(history = history), today())
            if (text.encodeToByteArray().size <= maxBytes && decodeBackup(text) is BackupRead.Ok) {
                return@withContext Backup(text, s.unreadable, missing, versionsLeftOut = history != more.history)
            }
        }
        Backup("", problem = TOO_MUCH_SAVED)
    }

    /**
     * Validates a backup file and adds what it has (see [mergeRestored]), off the main thread. Once the file is read it runs to
     * the end, so leaving never restores half of it. Restoring again adds nothing twice. [first] runs between the two: only
     * after the file turned out to be good, and with what it holds (Start fresh, when the data on the phone is damaged).
     */
    suspend fun restore(text: String, first: suspend (BackupRead.Ok) -> Unit = {}): RestoreOutcome = withContext(work) {
        when (val r = decodeBackup(text)) {
            is BackupRead.Bad -> RestoreOutcome.Bad(r.message)
            is BackupRead.Ok -> withContext(NonCancellable) { first(r); RestoreOutcome.Done(restore(r)) }
        }
    }

    /** Each part on its own: one that can't be saved is named in the report and never stops the others (the file still has it). */
    private suspend fun restore(r: BackupRead.Ok): RestoreReport {
        var owned: OwnedAdded? = null
        var ownedFailed = false
        if (r.owned.isNotEmpty() && collection != null) {
            val ok = try { collection.update { mergeOwned(it, r.owned, ::newId).also { m -> owned = m }.entries } } catch (e: Exception) { false }
            if (!ok) { owned = null; ownedFailed = true }
        }
        var merged: MergeResult? = null
        val ok = try { teams.update { list -> mergeRestored(list, r.teams, ::newId).also { merged = it }.teams } } catch (e: Exception) { false }
        val here = merged?.takeIf { ok }
        val more = extras?.restore(r.extras, here?.teams?.mapTo(HashSet()) { it.id }, here?.ids.orEmpty()) ?: ExtrasRestored()
        // Versions kept for teams lost to a Start fresh go once a restore brings no team back for them.
        if (here != null) teams.teams.first().takeIf { !it.error && it.unreadable == 0 }?.let { now -> extras?.dropLostVersions(now.teams.mapTo(HashSet()) { it.id }) }
        // A backup without teams has none to fail.
        return RestoreReport(here ?: MergeResult(emptyList(), 0, 0, 0).takeIf { r.teams.isEmpty() }, r.skipped, owned, ownedFailed, more, r.savedAt)
    }
}
