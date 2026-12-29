package app.pokihelp.feature.teams

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.share.ShareIcons
import kotlinx.coroutines.launch
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.feature.backup.BACK_UP_DETAIL
import app.pokihelp.feature.backup.RESTORE_DETAIL

/** The team's own note (game plan, leads), saved as typed. */
@Composable
internal fun TeamNoteCard(note: String, onNote: (String) -> Unit) = PixelCard {
    PixelText("Notes")
    val (text, link) = splitNote(note)
    val uri = LocalUriHandler.current
    // Clearing the whole note clears its link too; any other edit keeps it.
    PixelTextField(text, { onNote(noteWithLink(it, link.takeIf { _ -> it.isNotEmpty() })) }, "Team notes", "Game plan, leads, what to bring…", singleLine = false)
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
 * A group heading in My teams (item 21): a [SectionLabel] (the eyebrow in caps, one line, ending in "…") whose trailing holds the
 * team count and an unboxed options button whose 48dp target reaches into the screen padding. Min 40dp, 36dp for "No folder".
 */
@Composable
internal fun TeamsGroupHeader(title: String, count: Int?, onOptions: (() -> Unit)?, optionsLabel: String?, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    SectionLabel(
        title,
        modifier.heightIn(min = if (count != null && onOptions == null) 36.dp else 40.dp).padding(bottom = if (onOptions != null) 4.dp else Rhythm.header),
    ) {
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
            PixelTextField(name, { name = it.take(FOLDER_NAME_MAX_CHARS) }, "New folder name")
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
            PixelTextField(name, { name = it.take(FOLDER_NAME_MAX_CHARS) }, "Folder name")
            PixelButton("Save", { onSave(name) }, Modifier.fillMaxWidth(), icon = PixelIcons.check, enabled = cleanFolderName(name) != null)
        }
    }
}

/** The two backup actions, for any sheet that offers them. */
internal fun backupSheetActions(onBackup: (() -> Unit)?, onRestore: (() -> Unit)?): List<SheetAction> = listOfNotNull(
    onBackup?.let { SheetAction("Back up", Glyphs.raise.icon, BACK_UP_DETAIL, it) },
    onRestore?.let { SheetAction("Restore", Glyphs.lower.icon, RESTORE_DETAIL, it) },
)

/** Under "Teams couldn't be read": everything else can still be backed up and restored, and the teams can start over. */
@Composable
internal fun DamagedTeamsActions(onBackup: () -> Unit, onStartFresh: suspend () -> Boolean) {
    PixelButton("Backup", onBackup, style = PixelButtonStyle.Secondary, icon = PixelIcons.download, spokenText = "Back up or restore")
    StartFreshButton("teams", "your saved teams", onStartFresh)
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
