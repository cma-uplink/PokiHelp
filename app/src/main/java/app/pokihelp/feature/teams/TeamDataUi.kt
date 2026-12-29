package app.pokihelp.feature.teams

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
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
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionRow
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.LabelGroup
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
import kotlinx.coroutines.launch
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.feature.backup.BACK_UP_DETAIL
import app.pokihelp.feature.backup.RESTORE_DETAIL
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.feature.backup.COPY_KEPT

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
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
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
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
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
    PixelButton("Start fresh", { asking = true }, style = PixelButtonStyle.Delete, icon = null, spokenText = "Start fresh: $what")
    if (failed) Text("That didn't work. Nothing was changed.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.error)
    if (asking) ConfirmDialog("Start fresh?", "Start fresh", { asking = false; scope.launch { failed = !onStartFresh() } }, { asking = false }, "This removes $removes from the app. $COPY_KEPT", delete = true)
}

/** The ways to share a team: copy (text or team code), text, picture, QR. */
internal fun shareActions(onCopy: () -> Unit, onCopyCode: () -> Unit, onShareText: () -> Unit, onShareImage: () -> Unit, onShowQr: () -> Unit): List<SheetAction> = listOf(
    SheetAction("Copy Showdown text", PixelIcons.copy, "Copy the team to paste into Showdown.", onCopy),
    SheetAction("Copy team code", PixelIcons.copy, "A friend taps Paste team in ${AppIdentity.APP_NAME} to get the team.", onCopyCode),
    SheetAction("Share as text", PixelIcons.news, "Send the Showdown text to another app.", onShareText),
    SheetAction("Share as image", ShareIcons.image, "Send a picture card of the team.", onShareImage),
    SheetAction("Show QR code", ShareIcons.qr, "A friend scans it in ${AppIdentity.APP_NAME} to get the team.", onShowQr),
)
