package app.pokihelp.feature.teams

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionRow
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.wider
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.teams.share.ShareIcons
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The team's own note (game plan, leads): a field that grows to half the window, then scrolls. Save keeps it, and closing the sheet
 * keeps it too, so typed text is never lost; Undo on the page takes it back. A tournament team's Standings link stays under the field.
 */
@Composable
internal fun TeamNotesSheet(note: String, onNote: (String) -> Unit, onDismiss: () -> Unit) {
    val (first, link) = remember { splitNote(note) }
    var text by rememberSaveable { mutableStateOf(first) }
    // Clearing the whole note clears its link too; any other edit keeps it.
    val whole = noteWithLink(text, link.takeIf { text.isNotEmpty() || first.isEmpty() })
    val done = { if (whole != note) onNote(whole); onDismiss() }
    val uri = LocalUriHandler.current
    val half = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height / 2).toDp() }
    PixelBottomSheet(done, title = "Notes") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            PixelTextField(text, { text = it }, "Team notes", "Game plan, leads, what to bring…", singleLine = false, labelShown = false, boxHeight = NOTE_FIELD..maxOf(NOTE_FIELD, half))
            if (whole.length > NOTE_MAX_CHARS - 100) Text("${whole.length} of $NOTE_MAX_CHARS characters", Modifier.padding(top = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (link != null) TextLink("Standings", { runCatching { uri.openUri(link) } }, spoken = "Open the tournament standings", atEnd = false)
            PixelButton("Save", done, Modifier.fillMaxWidth().padding(top = Spacing.md))
        }
    }
}

private val NOTE_FIELD = 160.dp

/** The Android share sheet with the team's Showdown text; an empty team says so instead. */
internal fun shareShowdownText(context: Context, team: Team, data: GameData, onMessage: (String) -> Unit) {
    val text = formatShowdownTeam(team, data)
    if (text.isBlank()) return onMessage("Add a Pokémon to share this team")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, team.name.ifBlank { "Pokémon team" })
    try { context.startActivity(Intent.createChooser(send, "Share team")) } catch (e: ActivityNotFoundException) { onMessage("No app can share text") }
}

/**
 * "Move to folder": the folder the team is in now first, on ink (a tap takes the team out), the others with how many teams they hold,
 * then "New folder". [onMove] gets the name, "" for no folder.
 */
@Composable
internal fun MoveToFolderSheet(current: String?, folders: Map<String, Int>, onMove: (String) -> Unit, onDismiss: () -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) { FolderNameDialog(null, onMove, onDismiss); return }
    PixelBottomSheet(onDismiss, title = "Move to folder") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            val rest = folders.filterKeys { it != current }
            if (current != null) CurrentFolderRow(current, folders[current] ?: 1) { onMove("") }
            rest.entries.forEachIndexed { i, (name, count) ->
                if (i > 0) PixelDivider()
                FolderRow(name, count, Modifier.pixelClickable(role = Role.Button) { onMove(name) }.semantics(mergeDescendants = true) { contentDescription = "$name, ${teamsWord(count)}" }, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (folders.isNotEmpty()) PixelDivider()
            ActionRow(SheetAction("New folder", PixelIcons.plus) {}) { naming = true }
        }
    }
}

private fun teamsWord(n: Int): String = if (n == 1) "1 team" else "$n teams"

/** The chosen folder on the selection ink, 8dp past the rows on both sides. */
@Composable
private fun CurrentFolderRow(name: String, count: Int, onTap: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.wider(Spacing.sm).semantics(mergeDescendants = true) { selected = true; contentDescription = "$name, ${teamsWord(count)}. Takes the team out" },
        shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, onClick = onTap,
    ) {
        SelectedNotch(pick.notch)
        FolderRow(name, count, Modifier.padding(start = Spacing.sm, end = Spacing.md), pick.content)
    }
}

@Composable
private fun FolderRow(name: String, count: Int, modifier: Modifier, countInk: Color) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { PixelGlyph(Glyphs.folder) }
    Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text("$count", style = MaterialTheme.pokiType.numberDense, color = countInk)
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
        SheetAction("Back up", PixelIcons.download, "Save your teams, versions, My Pokémon, matches (with opponent names and notes), seasons, saved calcs, favorites, Don't suggest list and settings to a file.", it)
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

/** The ways to share a team: copy (text or team code), text, picture, QR. */
internal fun shareActions(onCopy: () -> Unit, onCopyCode: () -> Unit, onShareText: () -> Unit, onShareImage: () -> Unit, onShowQr: () -> Unit): List<SheetAction> = listOf(
    SheetAction("Copy Showdown text", PixelIcons.copy, "Copy the team to paste into Showdown.", onCopy),
    SheetAction("Copy team code", PixelIcons.copy, "A friend taps Paste team in ${AppIdentity.APP_NAME} to get the team.", onCopyCode),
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
