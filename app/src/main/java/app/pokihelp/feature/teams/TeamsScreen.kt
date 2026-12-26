package app.pokihelp.feature.teams

import app.pokihelp.ui.openBesideMark
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import app.pokihelp.core.designsystem.components.EMPTY_SLOT_NAME
import app.pokihelp.core.designsystem.components.appIconVector
import androidx.compose.runtime.CompositionLocalProvider
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY


import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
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
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import androidx.compose.runtime.mutableLongStateOf
import app.pokihelp.feature.teams.brainui.GradeSquare
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.designsystem.components.MoreInTopBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.TeamCard
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.feature.teams.share.NEEDS_A_POKEMON
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.feature.teams.share.teamCodeToCopy
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction

/**
 * What a TeamCard needs: empty slots show as "+" tiles. UI wave B18: [grade] for the tile (null: not worked out, or no Pokémon),
 * [lines] the line under the name, longest wording first ([teamCardLines]).
 */
data class TeamListItem(
    val id: String, val name: String, val members: List<TeamMember>, val folder: String? = null,
    val grade: GradeView? = null, val lines: List<String> = emptyList(),
)

fun teamListItems(
    teams: List<Team>, data: GameData, grades: Map<String, GradeView> = emptyMap(), lines: (Team) -> List<String> = { emptyList() },
): List<TeamListItem> = teams.map { t ->
    TeamListItem(t.id, t.name.ifBlank { "Untitled team" }, t.slots.map { s ->
        s.speciesId?.let(data.speciesById::get)?.let { TeamMember(it.spriteId, it.types.first(), it.name, s.shiny) } ?: TeamMember(null, "normal", EMPTY_SLOT_NAME)
    }, t.folder, grades[t.id], lines(t))
}

/** The top button's words (UI wave B18): "Best 6" was also the name of the team it saves, so the button says what it does. */
const val AUTO_BUILD = "Auto-build (Best 6)"

@Composable
fun TeamsScreen(
    data: GameData, snackbar: SnackbarHostState, onOpenTeam: (String) -> Unit, modifier: Modifier = Modifier,
    onOpenCollection: () -> Unit = {}, onOpenBestSix: () -> Unit = {},
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Teams tab tapped again
    onOpenRoute: ((String) -> Unit)? = null, // wave 2: the long press's battle tools (Battle plan, Meta check, Compare teams)
) {
    val container = LocalAppContainer.current
    val grid = rememberLazyGridState()
    ScrollToTopOn(scrollToTop, grid)
    val vm: TeamsViewModel = viewModel(
        key = "teams-${data.dataVersion}",
        factory = viewModelFactory {
            initializer { TeamsViewModel(data, container.teams, container.teamSaver, container.collection, container.backupStores, brains = container.brainHub.brains(data)) }
        },
    )
    val state by vm.teams.collectAsStateWithLifecycle()
    val grades by vm.grades.collectAsStateWithLifecycle()
    val edited by vm.edited.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // "edited 2 h ago" moves on by itself: the clock is read again each minute while the list shows.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000) } }
    val imported by vm.imported.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var renamingFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var sharing by rememberSaveable { mutableStateOf<String?>(null) } // the team whose Share sheet (and picture or QR) is open
    var shareMenu by rememberSaveable { mutableStateOf(false) }
    var pictureNow by rememberSaveable { mutableStateOf(false) } // "Share picture": straight to the team card
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // One Undo at a time: a new snackbar replaces the old one instead of queueing behind its 10 seconds.
    fun showUndo(message: String, removed: RemovedTeam, kind: ResultKind = ResultKind.Neutral) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showResult(message, kind, actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) {
                vm.restore(removed) { showUndo("Couldn't restore ${removed.team.name.ifBlank { "the team" }}", removed, ResultKind.Failure) }
            }
        }
    }
    val restoring by vm.restoring.collectAsStateWithLifecycle()
    if (restoring) LaunchedEffect(Unit) { delay(400); snackbar.showResult("Restoring…", ResultKind.Neutral, duration = SnackbarDuration.Indefinite) } // goes when it ends
    val s = state ?: return
    val backup = rememberTeamBackup(vm)
    if (s.error) {
        EmptyState(
            BittoPose.Error, "Teams couldn't be read",
            "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, or update it, then try again.", modifier,
        ) { DamagedTeamsActions(backup, vm::startFresh) }
        return
    }
    val list = s.teams
    val formatWord = format?.let { if (it == BattleFormat.DOUBLES) "Doubles" else "Singles" }
    val regulation = data.regulation.removePrefix("Reg ").ifBlank { null }
    TeamsContent(
        items = remember(list, data, grades, edited, formatWord, now) {
            teamListItems(list, data, grades) { t -> teamCardLines(formatWord, regulation, edited[t.id], now) }
        },
        unreadable = s.unreadable,
        onNew = { vm.create(onOpenTeam) },
        onImport = {
            scope.launch {
                if (vm.import(clipboardText(clipboard, context), onOpenTeam) == null) snackbar.showResult("Copy a Showdown team first, or a team code, then tap Paste team", ResultKind.Failure)
            }
        },
        // A scan lands in the app-wide incoming flow: the same preview as a shared team (IncomingTeamHost).
        onScan = { activity?.let { startTeamScan(it, container.incoming) { m -> scope.launch { snackbar.showSnackbar(m) } } } },
        onOpen = onOpenTeam,
        onRename = { renaming = it },
        onDuplicate = vm::duplicate,
        // The team page's own Share sheet (copy text or code, share text, picture or QR), offered on the card's long press too.
        onShare = { id -> sharing = id; shareMenu = true },
        onSharePicture = { id -> sharing = id; pictureNow = true },
        onDelete = { id -> vm.delete(id) { showUndo("Deleted ${it.team.name.ifBlank { "team" }}", it) } },
        modifier = modifier,
        onMove = { moving = it },
        onRenameFolder = { renamingFolder = it },
        onDeleteFolder = { f ->
            vm.deleteFolder(f) { ids ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showResult("Deleted folder $f. Its teams are in No folder.", ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.undoDeleteFolder(f, ids)
                }
            }
        },
        onBackup = backup.backup,
        onRestore = backup.restore,
        onOpenCollection = onOpenCollection.takeIf { COLLECTION_READY },
        onOpenBestSix = onOpenBestSix.takeIf { EDITOR_BRAIN_READY },
        grid = grid,
        battleActions = { id ->
            onOpenRoute?.let { open -> app.pokihelp.feature.teams.page.battleActions(id, { open(Routes.planner(id)) }, { open(Routes.metaCheck(id)) }, open) }.orEmpty()
        },
    )
    moving?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        MoveToFolderSheet(team.name.ifBlank { "team" }, team.folder, folderNames(list), { vm.moveToFolder(team.id, it); moving = null }, { moving = null })
    }
    renamingFolder?.let { f -> FolderNameSheet(f, { vm.renameFolder(f, it); renamingFolder = null }, { renamingFolder = null }) }
    renaming?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        RenameSheet(team.name, { vm.rename(team.id, it); renaming = null }, { renaming = null })
    }
    // The owner (2026-12-26): Share from the long press, the same choices as the team page's Share.
    sharing?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        val say: (String) -> Unit = { m -> scope.launch { snackbar.showSnackbar(m) } }
        TeamEditorWithShare(team, data, say) { onShareImage, onShowQr ->
            if (pictureNow) LaunchedEffect(team.id) { pictureNow = false; onShareImage() }
            if (shareMenu) ActionSheet("Share ${team.name.ifBlank { "team" }}", shareActions(
                onCopy = {
                    scope.launch {
                        val text = formatShowdownTeam(team, data)
                        if (text.isBlank()) say(NEEDS_A_POKEMON) else { copyText(clipboard, team.name, text); say("Team copied as Showdown text") }
                    }
                },
                onCopyCode = {
                    scope.launch {
                        val code = teamCodeToCopy(team, data) ?: return@launch say(NEEDS_A_POKEMON)
                        copyText(clipboard, team.name, code)
                        say("Team code copied")
                    }
                },
                onShareText = { shareShowdownText(context, team, data, say) }, onShareImage = onShareImage, onShowQr = onShowQr,
            )) { shareMenu = false }
        }
    }
    imported?.let { i -> ImportNotesSheet(i.notes, { vm.dismissImported(); onOpenTeam(i.id) }, vm::dismissImported) }
}

/** Copies [text] as plain text; shared by the editor's export. */
/** The copied text, "" when there is none. */
internal suspend fun clipboardText(clipboard: androidx.compose.ui.platform.Clipboard, context: android.content.Context): String =
    clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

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
    grid: LazyGridState = rememberLazyGridState(),
    onShare: (String) -> Unit = {},
    onSharePicture: (String) -> Unit = {},
    battleActions: (teamId: String) -> List<SheetAction> = { emptyList() }, // wave 2: after Share on the long press
) {
    var teamOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var folderOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }
    // One row at every size: the primary action, one more, and the rest behind one menu. With no team yet that one is Paste
    // (the empty state talks about it) and Best 6 leads the menu; after that it is Best 6.
    val none = items.isEmpty()
    val menu = teamsMenu(onOpenBestSix.takeIf { none }, onImport.takeUnless { none }, onScan, onOpenCollection, onBackup, onRestore)
    val actions: @Composable () -> Unit = {
        // Equal halves with one explicit minimum height: no intrinsic measuring (PixelButton holds a BoxWithConstraints).
        Row(Modifier.widthIn(max = ACTIONS_MAX).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelButton("New team", onNew, Modifier.weight(1f).heightIn(min = 48.dp), icon = PixelIcons.plus, shorter = listOf("New"))
            // Wave 3 item 14: the empty state talks about pasting, so Paste is always beside New team there.
            if (none) PixelButton("Paste", onImport, Modifier.weight(1f).heightIn(min = 48.dp), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, spokenText = "Paste team")
            else onOpenBestSix?.let { best ->
                PixelButton(
                    AUTO_BUILD, best, Modifier.weight(1f).heightIn(min = 48.dp), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.BestSix),
                    shorter = listOf("Auto-build", "Best 6"), spokenText = "Auto-build the best 6",
                )
            }
        }
    }
    // Sheets are hosted here, outside the list, so an open one adds nothing to the grid.
    MoreInTopBar(MoreAction("More: " + menu.joinToString { it.label }) { more = true }) // the header's More; the same sheet opens
    if (more) ActionSheet("More", menu) { more = false }
    teamOptions?.let { id -> items.firstOrNull { it.id == id } }?.let { t ->
        // UI wave B18: Duplicate, Share and Delete (with Undo) lead the long press; Rename and Move stay (Share replaced Export, 2026-12-26).
        ActionSheet(t.name, listOf(
            SheetAction("Duplicate", PixelIcons.copy) { onDuplicate(t.id) },
            SheetAction("Share picture", ShareIcons.image, "The team card in ${AppIdentity.APP_NAME}'s style") { onSharePicture(t.id) },
            SheetAction("Share", ShareIcons.share, "Text, team code or QR code") { onShare(t.id) },
        ) + battleActions(t.id) + listOf(
            SheetAction("Rename", ShareIcons.rename) { onRename(t.id) },
            SheetAction("Move to folder", ShareIcons.folder) { onMove(t.id) },
            SheetAction("Delete", PixelIcons.cross, "You can undo it right after.", null, destructive = true) { onDelete(t.id) },
        )) { teamOptions = null }
    }
    folderOptions?.let { f ->
        ActionSheet("Folder $f", listOf(
            SheetAction("Rename folder", ShareIcons.rename) { onRenameFolder(f) },
            SheetAction("Delete folder", PixelIcons.cross, "Its teams move to No folder. You can undo it right after.", null, destructive = true) { onDeleteFolder(f) },
        )) { folderOptions = null }
    }
    // Icon + words: some saved teams were written by another app version; they stay on disk untouched.
    val unreadableNote: @Composable () -> Unit = {
        if (unreadable > 0) NoteRow(unreadableWords(unreadable), tone = StatusTone.WARN)
    }
    if (items.isEmpty()) {
        Column(modifier.fillMaxSize().padding(screenPadding())) {
            unreadableNote()
            EmptyState(BittoPose.NoTeams, "No teams yet", "Build a team of six, or paste one from Showdown, and see its weak spots.", action = actions)
        }
        return
    }
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    // Item 13: a deleted, restored or moved team (and its folder heading) steps into its new place instead of jumping.
    val motion = rememberItemMotion()
    LazyVerticalGrid(
        GridCells.Fixed(perRow), modifier.fillMaxSize(), state = grid, contentPadding = PaddingValues(screenPadding()),
        horizontalArrangement = Arrangement.spacedBy(Rhythm.block), // each item brings its own space above it
    ) {
        if (unreadable > 0) item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(bottom = Rhythm.block)) { unreadableNote() } }
        item(span = { GridItemSpan(maxLineSpan) }) { actions() }
        // Once a folder exists its heading names each group, so "My teams" never stands over nothing.
        val groups = groupByFolder(items) { it.folder }
        val foldered = groups.any { it.folder != null }
        groups.forEach { g -> item(span = { GridItemSpan(maxLineSpan) }, key = g.folder?.let { "folder:$it" } ?: "no-folder") { Box(Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut)) {
            if (foldered) FolderHeader(g.folder, g.items.size) { folderOptions = it }
            else TeamsGroupHeader("My teams", null, null, null, Modifier.padding(top = Spacing.sm)) // no 24dp band under New team (owner rule)
        } }
        itemsIndexed(g.items, key = { _, t -> t.id }) { i, t ->
            // Item 38: a long press opens the same options as the "…" button (TalkBack lists it as an action).
            TeamCard(
                t.name, null, t.members, Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut).padding(top = if (i < perRow) 0.dp else Rhythm.block).openBesideMark(t.id), onClick = { onOpen(t.id) },
                onLongClick = { teamOptions = t.id }, onLongClickLabel = "Options",
                leading = t.grade?.let { g -> { GradeSquare(g) } }, subtitle = t.lines, leadingSpoken = t.grade?.spoken,
            ) {
                // Unboxed, its 48dp target reaching into the card padding; the title row is as tall as the button.
                PixelIconButton(ShareIcons.more, "Options for ${t.name}", { teamOptions = t.id }, Modifier.offset(x = 12.dp), boxed = false)
            }
        } }
    }
}

/** The action row's widest: past this the primary button would be a banner on tablets. */
private val ACTIONS_MAX = 420.dp

/** What the Teams tab keeps behind its More button, most used first; null leaves an action out. */
/** The list's note when saved teams couldn't be read (they stay on disk untouched); the count and the pronoun agree. */
internal fun unreadableWords(n: Int): String =
    if (n == 1) "1 team couldn't be read. It's kept as is." else "$n teams couldn't be read. They're kept as is."

internal fun teamsMenu(
    onBestSix: (() -> Unit)?, onImport: (() -> Unit)?, onScan: () -> Unit, onOpenCollection: (() -> Unit)?, onBackup: (() -> Unit)?, onRestore: (() -> Unit)?,
): List<SheetAction> = listOfNotNull(
    onBestSix?.let { SheetAction(AUTO_BUILD, IconMeaning.BestSix, "The strongest six for you", it) },
    onImport?.let { SheetAction("Paste team", PixelIcons.copy, "From copied Showdown text or a team code", it) },
    SheetAction("Scan QR", ShareIcons.qr, "From a friend's phone", onScan),
    onOpenCollection?.let { SheetAction("My Pokémon", IconMeaning.Collection, "The Pokémon you own", it) },
) + backupSheetActions(onBackup, onRestore)

@Composable
private fun TeamsPreview(dark: Boolean, empty: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface { TeamsContent(if (empty) emptyList() else teamListItems(previewTeams, previewTeamData), if (empty) 0 else 1, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 720) @Composable private fun TeamsLight() = TeamsPreview(dark = false, empty = false)
@Preview(showBackground = true, heightDp = 720, backgroundColor = 0xFF121430) @Composable private fun TeamsDark() = TeamsPreview(dark = true, empty = false)
@Preview(showBackground = true, heightDp = 520) @Composable private fun TeamsEmptyLight() = TeamsPreview(dark = false, empty = true)
@Preview(showBackground = true, heightDp = 520, backgroundColor = 0xFF121430) @Composable private fun TeamsEmptyDark() = TeamsPreview(dark = true, empty = true)
@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.3f) @Composable private fun TeamsSmall() =
    CompositionLocalProvider(LocalNarrowWindow provides true) { TeamsPreview(dark = false, empty = false) }
@Preview(showBackground = true, widthDp = 360, heightDp = 640) @Composable private fun TeamsMedium() = TeamsPreview(dark = false, empty = false)
@Preview(showBackground = true, widthDp = 411, heightDp = 720) @Composable private fun TeamsLarge() = TeamsPreview(dark = false, empty = false)
