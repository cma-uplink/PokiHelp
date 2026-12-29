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

/** What the backup sheets show. */
sealed interface BackupSheet {
    /** Back up or Restore. */
    data object Choose : BackupSheet
    data class Restored(val report: RestoreReport) : BackupSheet
    data class BadFile(val message: String) : BackupSheet
}

/** A file the user is asked to pick: where to write, or what to read ([fresh]: the damaged data is emptied first). */
internal sealed interface FileAsk {
    data class Save(val backup: Backup) : FileAsk
    data class Open(val fresh: Boolean) : FileAsk
}

/**
 * Backup and restore as the user sees them, one for the whole app: any screen calls [open], [backUp] or [chooseFile], and
 * [BackupHost], drawn once by the shell, shows the file pickers, the sheets and the damaged-data pop-up. The work runs in the
 * app's scope, so leaving a screen never cuts a restore short.
 */
class BackupFlow internal constructor(internal val service: BackupService, private val damage: DamageCheck, private val scope: CoroutineScope) {
    internal val snackbar = SnackbarHostState()
    internal val asks = Channel<FileAsk>(Channel.CONFLATED)
    internal var sheet by mutableStateOf<BackupSheet?>(null)
    internal var restoring by mutableStateOf(false)
        private set
    /** The parts that could not be read when the app started; the pop-up shows while there are any. */
    internal var damaged by mutableStateOf<List<DamagedPart>>(emptyList())

    fun open() { sheet = BackupSheet.Choose }

    fun backUp() {
        scope.launch {
            val b = service.backupJson()
            if (b.problem != null) say(b.problem) else asks.send(FileAsk.Save(b))
        }
    }

    /** Restore: picks a file. From the damaged-data pop-up the damaged parts are emptied, but only once the file proved good. */
    fun chooseFile() { asks.trySend(FileAsk.Open(fresh = damaged.isNotEmpty())) }

    /** Restores [text], the file's content. A second call while one runs is ignored. */
    fun restore(text: String, fresh: Boolean = false) {
        if (restoring) return
        restoring = true
        scope.launch {
            try {
                val r = service.restore(text) { if (fresh) damage.startFresh(damage.find()) }
                sheet = when (r) { is RestoreOutcome.Done -> BackupSheet.Restored(r.report); is RestoreOutcome.Bad -> BackupSheet.BadFile(r.message) }
                if (r is RestoreOutcome.Done) damaged = damaged.filter { it in damage.find() }
            } finally {
                restoring = false
            }
        }
    }

    /** Once per app start: whether some of the user's data can't be read. */
    fun checkDamage() { scope.launch { damaged = damage.find() } }

    /** Empties exactly the damaged parts. Each keeps a copy of its damaged file. */
    fun startFresh() {
        scope.launch {
            val ok = damage.startFresh(damaged)
            damaged = if (ok) emptyList() else damage.find()
            if (!ok) say("That didn't work. Nothing was changed.")
        }
    }

    internal fun say(message: String, kind: ResultKind = ResultKind.Failure) { scope.launch { snackbar.showResult(message, kind) } }
}
