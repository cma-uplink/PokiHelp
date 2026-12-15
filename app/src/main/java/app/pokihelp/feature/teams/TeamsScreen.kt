package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY

import app.pokihelp.core.designsystem.components.SectionHeader

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.TeamCard
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** What a TeamCard needs: empty slots show as silhouettes. */
data class TeamListItem(val id: String, val name: String, val members: List<TeamMember>, val folder: String? = null)

fun teamListItems(teams: List<Team>, data: GameData): List<TeamListItem> = teams.map { t ->
    TeamListItem(t.id, t.name.ifBlank { "Untitled team" }, t.slots.map { s ->
        s.speciesId?.let(data.speciesById::get)?.let { TeamMember(it.spriteId, it.types.first(), it.name) } ?: TeamMember(null, "normal", "Empty slot")
    }, t.folder)
}

@Composable
fun TeamsScreen(
    data: GameData, snackbar: SnackbarHostState, onOpenTeam: (String) -> Unit, modifier: Modifier = Modifier,
    onOpenCollection: () -> Unit = {}, onOpenBestSix: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: TeamsViewModel = viewModel(
        key = "teams-${data.dataVersion}",
        factory = viewModelFactory { initializer { TeamsViewModel(data, container.teams, container.teamSaver, container.collection, container.backupStores) } },
    )
    val state by vm.teams.collectAsStateWithLifecycle()
    val imported by vm.imported.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var renamingFolder by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // One Undo at a time: a new snackbar replaces the old one instead of queueing behind its 10 seconds.
    fun showUndo(message: String, removed: RemovedTeam) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) {
                vm.restore(removed) { showUndo("Couldn't restore ${removed.team.name.ifBlank { "the team" }}", removed) }
            }
        }
    }
    val s = state ?: return
    if (s.error) {
        EmptyState(
            BittoPose.Error, "Teams couldn't be read",
            "Your saved teams are kept and were not changed. Close and reopen PokiHelp, or update it, then try again.", modifier,
        )
        return
    }
    val list = s.teams
    val backup = rememberTeamBackup(vm)
    TeamsContent(
        items = remember(list, data) { teamListItems(list, data) },
        unreadable = s.unreadable,
        onNew = { vm.create(onOpenTeam) },
        onImport = {
            scope.launch {
                val clip = clipboard.getClipEntry()?.clipData
                val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (vm.import(text, onOpenTeam) == null) snackbar.showSnackbar("Copy a Showdown team first, then tap Paste team")
            }
        },
        // A scan lands in the app-wide incoming flow: the same preview as a shared team (IncomingTeamHost).
        onScan = { activity?.let { startTeamScan(it, container.incoming) { m -> scope.launch { snackbar.showSnackbar(m) } } } },
        onOpen = onOpenTeam,
        onRename = { renaming = it },
        onDuplicate = vm::duplicate,
        onDelete = { id -> vm.delete(id) { showUndo("Deleted ${it.team.name.ifBlank { "team" }}", it) } },
        modifier = modifier,
        onMove = { moving = it },
        onRenameFolder = { renamingFolder = it },
        onDeleteFolder = { f ->
            vm.deleteFolder(f) { ids ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showSnackbar("Deleted folder $f. Its teams are in No folder.", actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.undoDeleteFolder(f, ids)
                }
            }
        },
        onBackup = backup.backup,
        onRestore = backup.restore,
        onOpenCollection = onOpenCollection.takeIf { COLLECTION_READY },
        onOpenBestSix = onOpenBestSix.takeIf { EDITOR_BRAIN_READY },
    )
    moving?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        MoveToFolderSheet(team.name.ifBlank { "team" }, team.folder, folderNames(list), { vm.moveToFolder(team.id, it); moving = null }, { moving = null })
    }
    renamingFolder?.let { f -> FolderNameSheet(f, { vm.renameFolder(f, it); renamingFolder = null }, { renamingFolder = null }) }
    renaming?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        RenameSheet(team.name, { vm.rename(team.id, it); renaming = null }, { renaming = null })
    }
    imported?.let { i -> ImportNotesSheet(i.notes, { vm.dismissImported(); onOpenTeam(i.id) }, vm::dismissImported) }
}

/** Copies [text] as plain text; shared by the editor's export. */
internal suspend fun copyText(clipboard: androidx.compose.ui.platform.Clipboard, label: String, text: String) =
    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))

@Composable
fun TeamsContent(
    items: List<TeamListItem>,
    unreadable: Int,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onOpen: (String) -> Unit,
    onRename: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    onMove: (String) -> Unit = {},
    onRenameFolder: (String) -> Unit = {},
    onDeleteFolder: (String) -> Unit = {},
    onBackup: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onScan: () -> Unit = {},
    onOpenCollection: (() -> Unit)? = null,
    onOpenBestSix: (() -> Unit)? = null,
) {
    var teamOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var folderOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }
    val actions: @Composable () -> Unit = {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("New team", onNew, icon = PixelIcons.plus)
            PixelButton("Paste team", onImport, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy)
            PixelButton("Scan QR", onScan, style = PixelButtonStyle.Secondary, icon = ShareIcons.qr)
            onOpenCollection?.let { PixelButton("My Pokémon", it, style = PixelButtonStyle.Secondary, icon = PixelIcons.dex) }
            onOpenBestSix?.let { PixelButton("Best 6", it, style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle) }
            // The less-used file actions sit behind one button so the row stays short.
            if (onBackup != null || onRestore != null) PixelButton("More", { more = true }, style = PixelButtonStyle.Secondary, icon = ShareIcons.more, spokenText = "More: back up and restore")
        }
    }
    // Sheets are hosted here, outside the list, so an open one adds nothing to the grid.
    if (more) ActionSheet("Back up and restore", listOfNotNull(
        onBackup?.let { SheetAction("Back up", PixelIcons.download, "Save your teams, versions, My Pokémon, matches, seasons, saved calcs, favorites and settings to a file.", it) },
        onRestore?.let { SheetAction("Restore", PixelIcons.refresh, "Bring them back from a backup file. Nothing on this phone is removed.", it) },
    )) { more = false }
    teamOptions?.let { id -> items.firstOrNull { it.id == id } }?.let { t ->
        ActionSheet(t.name, listOf(
            SheetAction("Rename", ShareIcons.rename) { onRename(t.id) },
            SheetAction("Duplicate", PixelIcons.copy) { onDuplicate(t.id) },
            SheetAction("Move to folder", ShareIcons.folder) { onMove(t.id) },
            SheetAction("Delete", PixelIcons.cross, "You can undo it right after.") { onDelete(t.id) },
        )) { teamOptions = null }
    }
    folderOptions?.let { f ->
        ActionSheet("Folder $f", listOf(
            SheetAction("Rename folder", ShareIcons.rename) { onRenameFolder(f) },
            SheetAction("Delete folder", PixelIcons.cross, "Its teams move to No folder. You can undo it right after.") { onDeleteFolder(f) },
        )) { folderOptions = null }
    }
    // Icon + words: some saved teams were written by another app version; they stay on disk untouched.
    val unreadableNote: @Composable () -> Unit = {
        if (unreadable > 0) NoteRow("$unreadable saved ${if (unreadable == 1) "team" else "teams"} couldn't be read. They are kept and not changed.")
    }
    if (items.isEmpty()) {
        Column(modifier.fillMaxSize().padding(screenPadding())) {
            unreadableNote()
            EmptyState(BittoPose.NoTeams, "No teams yet", "Build a team of six, or paste one from Showdown, and see its weak spots.", action = actions)
        }
        return
    }
    LazyVerticalGrid(
        GridCells.Fixed(if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1), modifier.fillMaxSize(), contentPadding = PaddingValues(screenPadding()),
        verticalArrangement = Arrangement.spacedBy(Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (unreadable > 0) item(span = { GridItemSpan(maxLineSpan) }) { unreadableNote() }
        item(span = { GridItemSpan(maxLineSpan) }) { actions() }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("My teams", icon = VoxelIcons.teams) }
        // Folder headings only once a folder exists; until then the list looks as it always did.
        val groups = groupByFolder(items) { it.folder }.takeIf { g -> g.any { it.folder != null } } ?: listOf(TeamGroup(null, items))
        groups.forEach { g -> if (groups.size > 1 || g.folder != null) item(span = { GridItemSpan(maxLineSpan) }, key = g.folder?.let { "folder:$it" } ?: "no-folder") {
            FolderHeader(g.folder, g.items.size) { folderOptions = it }
        }
        items(g.items, key = { it.id }) { t ->
            TeamCard(t.name, null, t.members, onClick = { onOpen(t.id) }) {
                PixelIconButton(ShareIcons.more, "Options for ${t.name}", { teamOptions = t.id })
            }
        } }
    }
}

@Composable
private fun TeamsPreview(dark: Boolean, empty: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface { TeamsContent(if (empty) emptyList() else teamListItems(previewTeams, previewTeamData), if (empty) 0 else 1, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 720) @Composable private fun TeamsLight() = TeamsPreview(dark = false, empty = false)
@Preview(showBackground = true, heightDp = 720, backgroundColor = 0xFF121430) @Composable private fun TeamsDark() = TeamsPreview(dark = true, empty = false)
@Preview(showBackground = true, heightDp = 520) @Composable private fun TeamsEmptyLight() = TeamsPreview(dark = false, empty = true)
@Preview(showBackground = true, heightDp = 520, backgroundColor = 0xFF121430) @Composable private fun TeamsEmptyDark() = TeamsPreview(dark = true, empty = true)
