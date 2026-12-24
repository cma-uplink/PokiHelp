package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalUriHandler
import app.pokihelp.core.designsystem.Rhythm
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.feature.calc.FitText
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.share.ShareIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction

/** The app's stepped text box: [label] is what TalkBack hears, [placeholder] shows while empty. */
@Composable
internal fun PixelTextBox(
    value: String, onValueChange: (String) -> Unit, label: String, placeholder: String,
    modifier: Modifier = Modifier, singleLine: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    val c = MaterialTheme.colorScheme
    val style = MaterialTheme.pokiType.body
    BasicTextField(
        value, onValueChange,
        modifier.fillMaxWidth().heightIn(min = if (singleLine) Dense.searchHeight else 96.dp).semantics { contentDescription = label }
            .pixelSurface(shape = PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill),
        textStyle = style.copy(color = c.onSurface), singleLine = singleLine, cursorBrush = SolidColor(c.onSurface), keyboardOptions = keyboardOptions,
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty()) Text(placeholder, style = style, color = c.onSurfaceVariant)
                inner()
            }
        },
    )
}

/** The team's own note (game plan, leads), saved as typed. */
@Composable
internal fun TeamNoteCard(note: String, onNote: (String) -> Unit) = PixelCard {
    PixelText("Notes")
    val (text, link) = splitNote(note)
    val uri = LocalUriHandler.current
    // Clearing the whole note clears its link too; any other edit keeps it.
    PixelTextBox(text, { onNote(noteWithLink(it, link.takeIf { _ -> it.isNotEmpty() })) }, "Team notes", "Game plan, leads, what to bring…", singleLine = false)
    if (link != null) Box(
        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(role = Role.Button) { runCatching { uri.openUri(link) } }
            .semantics(mergeDescendants = true) { contentDescription = "Open the tournament standings" },
        contentAlignment = Alignment.CenterStart,
    ) { Text("Standings", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline) }
    if (note.length > NOTE_MAX_CHARS - 100) {
        Text("${note.length} of $NOTE_MAX_CHARS characters", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The Android share sheet with the team's Showdown text; an empty team says so instead. */
internal fun shareShowdownText(context: Context, team: Team, data: GameData, onMessage: (String) -> Unit) {
    val text = formatShowdownTeam(team, data)
    if (text.isBlank()) return onMessage("Add a Pokémon to share this team")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, team.name.ifBlank { "Pokémon team" })
    try { context.startActivity(Intent.createChooser(send, "Share team")) } catch (e: ActivityNotFoundException) { onMessage("No app can share text") }
}

/** A folder's heading in My teams: name and team count, then (named folders only) one options button. */
@Composable
internal fun FolderHeader(folder: String?, count: Int, onOptions: (String) -> Unit) =
    // The options button's 48dp target carries 6dp of air of its own.
    TeamsGroupHeader(
        folder ?: "No folder", count, folder?.let { { onOptions(it) } }, folder?.let { "Options for folder $it" },
        Modifier.padding(top = if (folder == null) Rhythm.section else Rhythm.section - 6.dp),
    )

/**
 * A group heading in My teams (frame 30, M14): the title in Inter on one line (it shrinks, then ends in "…"), the team count,
 * and an unboxed options button whose 48dp target reaches into the screen padding. Min 40dp, 36dp for "No folder".
 */
@Composable
internal fun TeamsGroupHeader(title: String, count: Int?, onOptions: (() -> Unit)?, optionsLabel: String?, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = if (count != null && onOptions == null) 36.dp else 40.dp)
            .padding(bottom = if (onOptions != null) 4.dp else Rhythm.header),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        FitText(title, t.body, Modifier.weight(1f).semantics { heading() }, fontWeight = FontWeight.SemiBold)
        if (count != null) Text(if (count == 1) "1 team" else "$count teams", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        if (onOptions != null) PixelIconButton(ShareIcons.more, optionsLabel ?: "Options for $title", onOptions, Modifier.offset(x = 12.dp), boxed = false)
    }
}

/** Pick a folder (or No folder) for [teamName], or type a new one. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun MoveToFolderSheet(teamName: String, current: String?, folders: List<String>, onMove: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Text("Move $teamName", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                LabelGroup(listOf("No folder") + folders) {
                    PixelFilterChip("No folder", current == null, { onMove("") })
                    folders.forEach { f -> PixelFilterChip(f, current == f, { onMove(f) }) }
                }
            }
            PixelText("New folder")
            PixelTextBox(name, { name = it.take(FOLDER_NAME_MAX_CHARS) }, "New folder name", "Folder name")
            PixelButton("Move", { onMove(name) }, Modifier.fillMaxWidth(), icon = PixelIcons.check, enabled = cleanFolderName(name) != null, spokenText = "Move to new folder")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderNameSheet(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Text("Rename folder", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            PixelTextBox(name, { name = it.take(FOLDER_NAME_MAX_CHARS) }, "Folder name", "Folder name")
            PixelButton("Save", { onSave(name) }, Modifier.fillMaxWidth(), icon = PixelIcons.check, enabled = cleanFolderName(name) != null)
        }
    }
}

class TeamBackupActions(val backup: () -> Unit, val restore: () -> Unit)

/** Back up to and restore from a file the user picks (Storage Access Framework: no storage permission). */
@Composable
internal fun rememberTeamBackup(vm: TeamsViewModel): TeamBackupActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf<TeamsViewModel.Backup?>(null) } // built before the picker opens
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val b = ready ?: vm.backupJson() // gone if Android closed the app while the picker was open
            ready = null
            b.problem?.let {
                withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } } // no empty file
                return@launch vm.say(it)
            }
            val ok = withContext(Dispatchers.IO) { writeText(context, uri, b.json) }
            vm.say(if (ok) backupMessage(b.unreadable, b.missing, b.versionsLeftOut) else "Couldn't write the backup file. Try another place.")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            when (val r = withContext(Dispatchers.IO) { readCapped(context, uri) }) {
                null -> vm.say("Couldn't read that file.")
                TOO_BIG -> vm.say("This file is too big to be a ${AppIdentity.APP_NAME} backup.")
                else -> vm.restoreBackup(r)
            }
        }
    }
    fun launch(block: () -> Unit) = try { block() } catch (e: ActivityNotFoundException) { vm.say("This phone has no file picker.") }
    return TeamBackupActions(
        backup = {
            scope.launch {
                val b = vm.backupJson()
                if (b.problem != null) vm.say(b.problem) else { ready = b; launch { create.launch("${AppIdentity.BACKUP_FILE_PREFIX}-${LocalDate.now()}.json") } }
            }
        },
        // Any type: file managers label .json files differently; the content is validated instead.
        restore = { launch { open.launch(arrayOf("*/*")) } },
    )
}

/** [missing]: other parts that couldn't be read in full ("matches"). [versionsLeftOut]: the file would have been too big. */
internal fun backupMessage(unreadable: Int, missing: List<String> = emptyList(), versionsLeftOut: Boolean = false): String {
    val left = listOfNotNull(when (unreadable) { 0 -> null; 1 -> "1 team"; else -> "$unreadable teams" }) + missing.map { if (it == "teams") "your teams" else "some $it" } // a damaged teams file: none are in it
    return listOfNotNull(
        if (left.isEmpty()) "Backup saved." else "Backup saved, but ${inWords(left)} couldn't be read and aren't in it.",
        "Some team versions were left out: the file would be too big to restore.".takeIf { versionsLeftOut },
    ).joinToString(" ")
}

/** The two backup actions, for any sheet that offers them. */
internal fun backupSheetActions(onBackup: (() -> Unit)?, onRestore: (() -> Unit)?): List<SheetAction> = listOfNotNull(
    onBackup?.let {
        SheetAction("Back up", PixelIcons.download, "Save your teams, versions, My Pokémon, matches (with opponent names and notes), seasons, saved calcs, favorites and settings to a file.", it)
    },
    onRestore?.let { SheetAction("Restore", IconMeaning.Restore, "Bring them back from a backup file. What you saved on this phone stays.", it) },
)

/** Under "Teams couldn't be read": everything else can still be backed up and restored, and the teams can start over. */
@Composable
internal fun DamagedTeamsActions(backup: TeamBackupActions, onStartFresh: suspend () -> Boolean) {
    var more by rememberSaveable { mutableStateOf(false) }
    PixelButton("Backup", { more = true }, style = PixelButtonStyle.Secondary, icon = PixelIcons.download, spokenText = "Back up or restore")
    StartFreshButton("teams", "your saved teams", onStartFresh)
    if (more) ActionSheet("Back up and restore", backupSheetActions(backup.backup, backup.restore)) { more = false }
}

/**
 * For a store that can't be read: asks in plain words, then keeps the damaged file aside and starts empty. [what]: "teams";
 * [removes]: exactly what goes, "your saved teams".
 */
@Composable
internal fun StartFreshButton(what: String, removes: String, onStartFresh: suspend () -> Boolean) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    PixelButton("Start fresh", { asking = true }, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = "Start fresh: $what")
    if (failed) Text("That didn't work. Nothing was changed.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.error)
    if (asking) ActionSheet("Start fresh: $what?", listOf(
        SheetAction("Yes, start fresh", PixelIcons.cross, "This removes $removes from the app. A copy of the damaged file is kept in the app's storage. If you have a backup, restore it after this.", null, destructive = true) {
            scope.launch { failed = !onStartFresh() }
        },
        SheetAction("No, leave it", PixelIcons.check, "Nothing changes.") {},
    )) { asking = false }
}

/** The ways to share a team: copy, text, picture, QR. */
internal fun shareActions(onCopy: () -> Unit, onShareText: () -> Unit, onShareImage: () -> Unit, onShowQr: () -> Unit): List<SheetAction> = listOf(
    SheetAction("Copy Showdown text", PixelIcons.copy, "Copy the team to paste into Showdown.", onCopy),
    SheetAction("Share as text", PixelIcons.news, "Send the Showdown text to another app.", onShareText),
    SheetAction("Share as image", ShareIcons.image, "Send a picture card of the team.", onShareImage),
    SheetAction("Show QR code", ShareIcons.qr, "A friend scans it in ${AppIdentity.APP_NAME} to get the team.", onShowQr),
)

private const val TOO_BIG = "\u0000too big"

private fun writeText(context: Context, uri: Uri, text: String): Boolean = runCatching {
    // "wt" truncates; some providers only know "w" (the file was just created, so nothing to truncate).
    val out = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull() ?: context.contentResolver.openOutputStream(uri, "w")
    out!!.use { it.write(text.toByteArray()) }
}.isSuccess

/** The file's text, [TOO_BIG] past [BACKUP_MAX_BYTES], or null when it can't be read. */
private fun readCapped(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            out.write(chunk, 0, n)
            if (out.size() > BACKUP_MAX_BYTES) return@use TOO_BIG
        }
        out.toString(Charsets.UTF_8.name())
    }
}.getOrNull()
