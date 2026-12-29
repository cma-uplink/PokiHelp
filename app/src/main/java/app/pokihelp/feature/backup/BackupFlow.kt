package app.pokihelp.feature.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.showResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** What the backup sheets show. */
sealed interface BackupSheet {
    /** Back up or Restore. */
    data object Choose : BackupSheet
    data class Restored(val report: RestoreReport) : BackupSheet
    data class BadFile(val message: String) : BackupSheet
}

/** A file the user is asked to pick: where to write a backup or the damaged files, or what to read. */
internal sealed interface FileAsk {
    data class Save(val backup: Backup) : FileAsk
    data object SaveDamaged : FileAsk
    data object Open : FileAsk
}

/**
 * Backup and restore as the user sees them, one for the whole app: any screen calls [open], [backUp] or [chooseFile], and
 * [BackupHost], drawn once by the shell, shows the file pickers, the sheets and the damaged-data pop-up. The work runs in the
 * app's scope, so leaving a screen never cuts a restore short.
 */
class BackupFlow internal constructor(
    internal val service: BackupService, private val damage: DamageCheck, private val files: DamagedFiles, private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    internal val snackbar = SnackbarHostState()
    internal val asks = Channel<FileAsk>(Channel.CONFLATED)
    internal var sheet by mutableStateOf<BackupSheet?>(null)
    internal var restoring by mutableStateOf(false)
        private set
    /** The parts that could not be read when the app started; the pop-up shows while there are any. */
    internal var damaged by mutableStateOf<List<DamagedPart>>(emptyList())
    private var checked = false
    /** Whether there is a damaged file to save: one that can't be read now, or a copy kept aside. */
    internal var hasDamagedFiles by mutableStateOf(false)
        private set

    fun open() {
        sheet = BackupSheet.Choose
        scope.launch { hasDamagedFiles = damagedFiles().isNotEmpty() }
    }

    fun backUp() {
        scope.launch {
            val b = service.backupJson()
            if (b.problem != null) say(b.problem) else asks.send(FileAsk.Save(b))
        }
    }

    fun chooseFile() { asks.trySend(FileAsk.Open) }

    fun saveDamaged() { asks.trySend(FileAsk.SaveDamaged) }

    internal suspend fun damagedFiles(): List<File> = damage.find().let { parts -> withContext(io) { files.find(parts) } }

    /**
     * Restores [text], the file's content. Damaged data can't take anything in, so what is damaged and in the file is emptied first,
     * once the file proved good; damaged parts the file does not have stay as they are, and the question about them comes back. A
     * second call while one runs is ignored.
     */
    fun restore(text: String) {
        if (restoring) return
        restoring = true
        scope.launch {
            try {
                var failed = emptyList<DamagedPart>()
                val r = service.restore(text) { file -> failed = damage.startFresh(damage.find().filter { it in file.parts() }, refill = true) }
                sheet = when (r) { is RestoreOutcome.Done -> BackupSheet.Restored(r.report); is RestoreOutcome.Bad -> BackupSheet.BadFile(r.message) }
                if (r is RestoreOutcome.Done) damaged = damage.find()
                if (failed.isNotEmpty()) say(notEmptiedText(failed))
            } finally {
                restoring = false
            }
        }
    }

    /** Whether some of the user's data can't be read. Asked once per app start: a rotation or a new theme draws the host again. */
    fun checkDamage() {
        if (checked) return
        checked = true
        scope.launch { damaged = damage.find() }
    }

    /** Empties exactly the damaged parts. Each keeps a copy of its damaged file. */
    fun startFresh() {
        scope.launch {
            val failed = damage.startFresh(damaged)
            damaged = damage.find()
            if (failed.isNotEmpty()) say(notEmptiedText(failed))
        }
    }

    internal fun say(message: String, kind: ResultKind = ResultKind.Failure) { scope.launch { snackbar.showResult(message, kind) } }
}
