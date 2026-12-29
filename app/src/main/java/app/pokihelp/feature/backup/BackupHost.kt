package app.pokihelp.feature.backup

import android.content.ActivityNotFoundException
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarWindow
import app.pokihelp.core.designsystem.components.SheetLinkRow
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pokiType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import app.pokihelp.core.designsystem.components.TextLink

const val BACK_UP_DETAIL = "Saves teams, log and settings to a file"
const val RESTORE_DETAIL = "Adds the teams and matches from a file"
private const val SAVE_DAMAGED = "Save the damaged file"

/** The file pickers (Storage Access Framework: no storage permission), the sheets and the damaged-data pop-up of [flow]. Drawn once, by the shell. */
@Composable
internal fun BackupHost(flow: BackupFlow) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf<Backup?>(null) } // built before the picker opens
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val b = ready ?: flow.service.backupJson() // gone if Android closed the app while the picker was open
            ready = null
            b.problem?.let {
                withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } } // no empty file
                return@launch flow.say(it)
            }
            val ok = withContext(Dispatchers.IO) { writeText(context, uri, b.json) }
            if (!ok) flow.say("Couldn't write the backup file. Try another place.")
            else flow.say(backupMessage(b.unreadable, b.missing, b.versionsLeftOut), if (b.unreadable == 0 && b.missing.isEmpty()) ResultKind.Success else ResultKind.Neutral)
        }
    }
    val createDamaged = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val files = flow.damagedFiles()
            val ok = withContext(Dispatchers.IO) { writeTo(context, uri) { zipFiles(files, it) } }
            flow.say(if (ok) "Damaged file saved. It holds your own data." else "Couldn't write the file. Try another place.", if (ok) ResultKind.Success else ResultKind.Failure)
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            when (val r = withContext(Dispatchers.IO) { readCapped(context, uri) }) {
                null -> flow.sheet = BackupSheet.BadFile("This file could not be read")
                TOO_BIG -> flow.sheet = BackupSheet.BadFile("This file is too big to be a ${AppIdentity.APP_NAME} backup.")
                else -> flow.restore(r)
            }
        }
    }
    LaunchedEffect(flow) {
        for (ask in flow.asks) try {
            when (ask) {
                is FileAsk.Save -> { ready = ask.backup; create.launch(backupFileName(LocalDate.now())) }
                FileAsk.SaveDamaged -> createDamaged.launch(damagedFileName(LocalDate.now()))
                // Any type: file managers label .json files differently; the content is validated instead.
                FileAsk.Open -> open.launch(arrayOf("*/*"))
            }
        } catch (e: ActivityNotFoundException) { flow.say("This phone has no file picker.") }
    }
    LaunchedEffect(flow) { flow.checkDamage() }
    if (flow.restoring) LaunchedEffect(Unit) {
        delay(400)
        try { flow.snackbar.showResult("Restoring…", ResultKind.Neutral, duration = SnackbarDuration.Indefinite) } finally { flow.snackbar.currentSnackbarData?.dismiss() }
    }
    PixelSnackbarWindow(flow.snackbar)
    if (flow.damaged.isNotEmpty() && flow.sheet == null) DamagedDialog(flow.damaged, flow::chooseFile, flow::startFresh, flow::saveDamaged) { flow.damaged = emptyList() }
    val close = { flow.sheet = null }
    when (val s = flow.sheet) {
        null -> Unit
        BackupSheet.Choose -> BackupChoiceSheet(flow::backUp, flow::chooseFile, flow::saveDamaged.takeIf { flow.hasDamagedFiles }, close)
        is BackupSheet.Restored -> RestoredSheet(s.report, close)
        is BackupSheet.BadFile -> BadFileSheet(s.message, flow::chooseFile, close)
    }
}

/** Every backup sheet's room: 16dp at the sides and below, and it scrolls. */
@Composable
private fun SheetBody(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), content = content)

/** Settings › Backup (S4): Back up or Restore, each to or from a file the user picks. [onSaveDamaged]: null when no file is damaged. */
@Composable
internal fun BackupChoiceSheet(onBackup: () -> Unit, onRestore: () -> Unit, onSaveDamaged: (() -> Unit)?, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Backup") {
    SheetBody {
        SheetLinkRow("Back up", BACK_UP_DETAIL, { onDismiss(); onBackup() }) { PixelGlyph(Glyphs.raise, height = 16.dp) }
        SheetLinkRow("Restore", RESTORE_DETAIL, { onDismiss(); onRestore() }) { PixelGlyph(Glyphs.lower, height = 16.dp) }
        if (onSaveDamaged != null) SheetLinkRow(SAVE_DAMAGED, "The data the app could not read, as a zip file", { onDismiss(); onSaveDamaged() }) { PixelGlyph(Glyphs.problem, height = 14.dp, tint = MaterialTheme.colorScheme.onSurface) }
        Text(
            "A backup has everything you saved, opponent names and notes too. Restoring never removes anything.", Modifier.padding(top = 12.dp),
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** After a restore (S4a): the file's day, then every part that came back and every part that didn't. */
@Composable
internal fun RestoredSheet(report: RestoreReport, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Restored") {
    val t = MaterialTheme.pokiType
    SheetBody {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusMark(StatusTone.GOOD, size = 16.dp)
            Text(restoreTitle(report), Modifier.weight(1f), style = t.cardTitle)
        }
        PixelDivider()
        restoreRows(report).forEach { r ->
            Row(Modifier.fillMaxWidth().heightIn(min = 39.dp).padding(vertical = 4.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (r.problem) StatusMark(StatusTone.WARN, size = 12.dp)
                Text(r.label, Modifier.weight(1f), style = t.body)
                r.note?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                r.count?.let { Text("$it", Modifier.padding(start = 20.dp), style = t.cardTitle) }
                if (r.done) PixelGlyph(Glyphs.check, height = 7.dp, contentDescription = "Restored")
            }
            PixelDivider()
        }
        PixelButton("Done", onDismiss, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}

/** The picked file can't be used (S4b): why, and another try. */
@Composable
internal fun BadFileSheet(message: String, onAgain: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Restore") {
    val t = MaterialTheme.pokiType
    SheetBody {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelGlyph(Glyphs.problem, tint = MaterialTheme.colorScheme.error)
            Column(Modifier.weight(1f)) {
                Text(message, style = t.cardTitle)
                Text("Nothing was changed", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PixelButton("Choose another file", { onDismiss(); onAgain() }, Modifier.fillMaxWidth().padding(top = 8.dp), style = PixelButtonStyle.Secondary)
    }
}

/**
 * At the start, when some of the user's data can't be read (S4c): restore a backup, or start fresh, which asks once more. The damaged files
 * are kept either way, and [onSave] writes them to a file the user picks. Back or a tap outside puts the question off until the next start: nothing is lost by waiting.
 */
@Composable
internal fun DamagedDialog(parts: List<DamagedPart>, onRestore: () -> Unit, onStartFresh: () -> Unit, onSave: () -> Unit, onLater: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (asking) {
        ConfirmDialog(
            "Start fresh?", "Start fresh", { asking = false; onStartFresh() }, { asking = false },
            text = "This removes your ${startFreshWords(parts)} from the app. $COPY_KEPT", delete = true,
        )
        return
    }
    PixelDialog(onLater, Modifier.semantics { paneTitle = DAMAGED_TITLE }) { DamagedDialogBody(parts, onRestore, { asking = true }, onSave) }
}

private const val DAMAGED_TITLE = "Your data is damaged"

@Composable
internal fun ColumnScope.DamagedDialogBody(parts: List<DamagedPart>, onRestore: () -> Unit, onStartFresh: () -> Unit, onSave: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BittoImage(BittoPose.Error, Dense.emptyArt)
        Text(DAMAGED_TITLE, Modifier.weight(1f).semantics { heading() }, style = t.title)
    }
    Text(damageText(parts), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton("Restore a backup", onRestore, Modifier.fillMaxWidth())
        PixelButton("Start fresh", onStartFresh, Modifier.fillMaxWidth(), style = PixelButtonStyle.Delete, icon = null)
        TextLink(SAVE_DAMAGED, onSave, Modifier.align(Alignment.CenterHorizontally))
    }
}
