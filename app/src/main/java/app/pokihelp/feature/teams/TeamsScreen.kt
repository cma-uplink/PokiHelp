package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import android.content.ClipData
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.EMPTY_SLOT_NAME
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.designsystem.components.MoreInTopBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonTeamCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.designsystem.components.cardSlots
import app.pokihelp.core.designsystem.components.drawnSize
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.components.rowMetrics
import app.pokihelp.core.designsystem.components.shortenKeepingTail
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.statusName
import app.pokihelp.core.designsystem.components.wider
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.share.COPIED
import app.pokihelp.feature.teams.share.NEEDS_A_POKEMON
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.feature.teams.share.teamCodeToCopy
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.Routes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch



/**
 * What a team's row needs: [grade] for the tile (null: not worked out, or no Pokémon), [warning] the word at the end of the name, and
 * [lines] the format and the last change, longest wording first ([teamCardLines]); the row speaks them and its menu shows them.
 */
data class TeamListItem(
    val id: String, val name: String, val members: List<TeamMember>, val folder: String? = null,
    val grade: GradeView? = null, val lines: List<String> = emptyList(), val warning: ListWarning? = null,
)

fun teamListItems(
    teams: List<Team>, data: GameData, grades: Map<String, GradeView> = emptyMap(), warnings: Map<String, ListWarning> = emptyMap(), lines: (Team) -> List<String> = { emptyList() },
): List<TeamListItem> = teams.map { t ->
    TeamListItem(t.id, t.name.ifBlank { "Untitled team" }, t.slots.map { s ->
        s.speciesId?.let(data.speciesById::get)?.let { TeamMember(it.spriteId, it.types.first(), it.name, s.shiny) } ?: TeamMember(null, "normal", EMPTY_SLOT_NAME)
    }, t.folder, grades[t.id], lines(t), warnings[t.id])
}

@Composable
fun TeamsScreen(
    data: GameData, snackbar: SnackbarHostState, onOpenTeam: (String) -> Unit, modifier: Modifier = Modifier,
    onOpenCollection: () -> Unit = {}, onBuild: () -> Unit = {},
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Teams tab tapped again
    onOpenRoute: ((String) -> Unit)? = null, // wave 2: the long press's battle tools (Battle plan, Meta check, Compare teams)
) {
    val container = LocalAppContainer.current
    val listState = rememberLazyListState()
    ScrollToTopOn(scrollToTop, listState)
    val vm: TeamsViewModel = viewModel(
        key = "teams-${data.dataVersion}",
        factory = viewModelFactory {
            initializer { TeamsViewModel(data, container.teams, container.teamSaver, brains = container.brainHub.brains(data), saved = container.savedResults.scores, format = container.preferences.format) }
        },
    )
    val state by vm.teams.collectAsStateWithLifecycle()
    val glances by vm.glances.collectAsStateWithLifecycle()
    val edited by vm.edited.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // "edited 2 h ago" moves on by itself: the clock is read again each minute while the list shows.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000) } }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var renamingFolder by rememberSaveable { mutableStateOf<String?>(null) }
    val folderChoice = rememberSaveable { mutableStateOf<String?>(null) }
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
    val s = state ?: return Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { repeat(3) { SkeletonTeamCard() } }
    if (s.error) {
        EmptyState(
            BittoPose.Error, "Teams couldn't be read",
            "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, or update it, then try again.", modifier,
        ) { DamagedTeamsActions(container.backup::open, vm::startFresh) }
        return
    }
    val list = s.teams
    val formatWord = format?.let { if (it == BattleFormat.DOUBLES) "Doubles" else "Singles" }
    val regulation = data.regulation.removePrefix("Reg ").ifBlank { null }
    TeamsContent(
        items = remember(list, data, glances, edited, formatWord, now) {
            teamListItems(list, data, glances.mapValues { it.value.grade }, glances.mapNotNull { (id, g) -> g.warning?.let { id to it } }.toMap()) { t -> teamCardLines(formatWord, regulation, edited[t.id], now) }
        },
        unreadable = s.unreadable,
        onNew = { vm.create(onOpenTeam) },
        // Paste and a scan land in the app-wide incoming flow: the same preview as a shared team (IncomingTeamHost), which also says when it is no team.
        onImport = { scope.launch { container.incoming.value = clipboardText(clipboard, context) } },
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
                    val r = snackbar.showResult("Deleted folder $f. Its teams stay.", ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.undoDeleteFolder(f, ids)
                }
            }
        },
        onBackup = container.backup::backUp,
        onRestore = container.backup::chooseFile,
        onOpenCollection = onOpenCollection.takeIf { COLLECTION_READY },
        onBuild = onBuild.takeIf { EDITOR_BRAIN_READY },
        listState = listState,
        battleActions = { id ->
            onOpenRoute?.let { open -> app.pokihelp.feature.teams.page.battleActions(id, { open(Routes.planner(id)) }, { open(Routes.metaCheck(id)) }, open) }.orEmpty()
        },
        folderChoice = folderChoice,
    )
    moving?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        MoveToFolderSheet(team.folder, folderCounts(list.map { it.folder }), { folder ->
            moving = null
            vm.moveToFolder(team.id, folder) { from, to ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showResult(movedWords(team.name.ifBlank { "the team" }, from, to), ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.undoMove(team.id, from, to)
                }
            }
        }, { moving = null })
    }
    renamingFolder?.let { f -> FolderNameDialog(f, { vm.renameFolder(f, it) { name -> if (folderChoice.value == f) folderChoice.value = name }; renamingFolder = null }, { renamingFolder = null }) }
    renaming?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        RenameDialog(team.name, { vm.rename(team.id, it); renaming = null }, { renaming = null })
    }
    // The owner (2026-12-26): Share from the long press, the same choices as the team page's Share.
    sharing?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        val say: (String) -> Unit = { m -> scope.launch { snackbar.showSnackbar(m) } }
        TeamEditorWithShare(team, data, say) { onShareImage, onShowQr ->
            if (pictureNow) LaunchedEffect(team.id) { pictureNow = false; onShareImage() }
            if (shareMenu) ActionSheet("Share", shareActions(
                onCopy = {
                    scope.launch {
                        val text = formatShowdownTeam(team, data)
                        if (text.isBlank()) say(NEEDS_A_POKEMON) else { copyText(clipboard, team.name, text); say(COPIED) }
                    }
                },
                onCopyCode = {
                    scope.launch {
                        val code = teamCodeToCopy(team, data) ?: return@launch say(NEEDS_A_POKEMON)
                        copyText(clipboard, team.name, code)
                        say(COPIED)
                    }
                },
                onShareText = { shareShowdownText(context, team, data, say) }, onShareImage = onShareImage, onShowQr = onShowQr,
            ), divided = true) { shareMenu = false }
        }
    }
}

/** The copied text, "" when there is none. */
internal suspend fun clipboardText(clipboard: androidx.compose.ui.platform.Clipboard, context: android.content.Context): String =
    clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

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
    onBuild: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    onShare: (String) -> Unit = {},
    onSharePicture: (String) -> Unit = {},
    battleActions: (teamId: String) -> List<SheetAction> = { emptyList() }, // Battle plan, Meta check and Compare teams
    folderChoice: MutableState<String?> = rememberSaveable { mutableStateOf(null) }, // the folder the list shows; the caller moves it along with a new name
) {
    var teamOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var folderOptions by rememberSaveable { mutableStateOf<String?>(null) }
    var chosen by folderChoice
    var more by rememberSaveable { mutableStateOf(false) }
    var backup by rememberSaveable { mutableStateOf(false) }
    val folders = remember(items) { folderCounts(items.map { it.folder }) }
    val folder = chosen?.takeIf { it in folders } // a folder that emptied lets go of the list
    val backupActions = backupSheetActions(onBackup, onRestore)
    // The chosen folder's own actions are in the bar's menu too; a hold on its chip opens them alone.
    val barActions = folder?.let { folderActions("Rename folder", it, folders[it] ?: 0, onRenameFolder, onDeleteFolder) }.orEmpty().let { own -> own.take(1) + backupActions + own.drop(1) }
    // Sheets are hosted here, outside the list, so an open one adds nothing to it.
    if (barActions.isNotEmpty()) MoreInTopBar(MoreAction("More: " + barActions.joinToString { it.label }) { backup = true }) // the bar's "⋯"
    if (backup) ActionSheet(if (folder == null) "Back up and restore" else "More", barActions) { backup = false }
    if (more) ActionSheet("More", moreTeamsMenu(onScan, onOpenCollection)) { more = false }
    teamOptions?.let { id -> items.firstOrNull { it.id == id } }?.let { t ->
        ActionSheet(t.name, teamRowMenu(t.id, onSharePicture, onShare, onRename, onDuplicate, onMove, battleActions(t.id), onDelete), about = t.lines.firstOrNull()) { teamOptions = null }
    }
    folderOptions?.let { f ->
        ActionSheet(f, folderActions("Rename", f, folders[f] ?: 0, onRenameFolder, onDeleteFolder)) { folderOptions = null }
    }
    val actions: @Composable () -> Unit = { TeamsActions(onNew, onImport, onBuild) { more = true } }
    val unreadableNote: @Composable () -> Unit = {
        if (unreadable > 0) Row(
            Modifier.fillMaxWidth().padding(top = Spacing.xs).heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelGlyph(Glyphs.watch, tint = statusInk(StatusTone.WARN))
            Text(unreadableWords(unreadable), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        }
    }
    val side = screenPadding()
    if (items.isEmpty()) {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = side, end = side, top = Spacing.xs, bottom = Spacing.lg)) {
            EmptyState(BittoPose.NoTeams, null, "Build a team of six, or paste one from Showdown, and see its weak spots.", Modifier.padding(top = Spacing.sm, bottom = Spacing.lg))
            actions()
            unreadableNote()
        }
        return
    }
    val shown = remember(items, folder) { if (folder == null) items else items.filter { it.folder == folder } }
    // Item 13: a deleted, restored or moved team steps into its new place instead of jumping.
    val motion = rememberItemMotion()
    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = side, end = side, top = Spacing.xs, bottom = Spacing.lg)) {
        item(key = "actions") {
            actions()
            unreadableNote()
            if (folders.isNotEmpty()) CompactFilterRow(
                null, folders.map { (name, count) ->
                    FilterOption("$name $count", name == folder, { chosen = name.takeIf { it != folder } }, spoken = "$name, ${if (count == 1) "1 team" else "$count teams"}", holdLabel = "Folder options") { folderOptions = name }
                }, Modifier.padding(top = if (unreadable > 0) 0.dp else Spacing.xs), single = true, title = "Folders",
            )
        }
        itemsIndexed(shown, key = { _, t -> t.id }) { i, t ->
            Column(Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut)) {
                if (i > 0) PixelDivider()
                TeamRow(t, { onOpen(t.id) }) { teamOptions = t.id }
            }
        }
    }
}

/**
 * New team, Paste, Build and the menu on one line. Large text gives New team its own line over the other three. New team is plain
 * while a team is open beside the list: that page has the screen's one gold button.
 */
@Composable
private fun TeamsActions(onNew: () -> Unit, onPaste: () -> Unit, onBuild: (() -> Unit)?, onMore: () -> Unit) {
    val style = if (LocalOpenBeside.current != null) PixelButtonStyle.Secondary else PixelButtonStyle.Primary
    val tall = isLargeText()
    @Composable
    fun Others(m: Modifier) {
        PixelButton("Paste", onPaste, m, PixelButtonStyle.Secondary, spokenText = "Paste team", pad = 10.dp)
        if (onBuild != null) PixelButton("Build", onBuild, m.tourSpot(TourSpot.BuildButton), PixelButtonStyle.Secondary, spokenText = "Build a team", pad = 10.dp)
        PixelButton("More", onMore, m, PixelButtonStyle.Secondary, spokenText = "More ways to add a team", pad = 10.dp, opensList = true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (tall) PixelButton("New team", onNew, Modifier.fillMaxWidth().tourSpot(TourSpot.NewTeam), style, PixelIcons.plus, pad = 8.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (!tall) PixelButton("New team", onNew, Modifier.weight(1f).tourSpot(TourSpot.NewTeam), style, PixelIcons.plus, shorter = listOf("New"), pad = 8.dp)
            Others(if (tall) Modifier.weight(1f) else Modifier)
        }
    }
}

/** One team: the grade (or how many are chosen), the name with its warning word, the six, and "⋯". Holding the row opens the same menu. */
@Composable
private fun TeamRow(t: TeamListItem, onOpen: () -> Unit, onOptions: () -> Unit) {
    val open = LocalOpenBeside.current == t.id
    val filled = t.members.count { it.spriteId != null || it.name != EMPTY_SLOT_NAME }
    val spoken = listOfNotNull(
        t.name, t.grade?.spoken ?: "$filled of $TEAM_SIZE chosen".takeIf { filled < TEAM_SIZE }, t.warning?.let { "${statusName(it.tone)}: ${it.text}" },
        t.lines.firstOrNull(), t.members.filter { it.name != EMPTY_SLOT_NAME }.joinToString { it.name }.ifEmpty { null },
    ).joinToString(", ")
    val row = Modifier.longPressAction("Options", onOptions).pixelClickable(role = Role.Button, onClick = onOpen)
        .semantics(mergeDescendants = true) { contentDescription = spoken; if (open) selected = true }
    Row(
        if (open) Modifier.wider(Spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer).then(row).padding(horizontal = Spacing.sm) else row,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).padding(top = 9.dp, bottom = 10.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            GradeTile(t.grade?.square ?: if (filled == 0) "0/$TEAM_SIZE" else "$filled/$TEAM_SIZE", t.grade?.tone ?: StatusTone.NEUTRAL, GradeSize.Small)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    TeamName(t.name, Modifier.weight(1f))
                    t.warning?.let { StatusText(it.text, it.tone) }
                }
                Row(Modifier.widthIn(max = SIX_WIDTH).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    cardSlots(t.members).forEach { m ->
                        if (m != null) SpriteSlot(m.spriteId, m.primaryType, Sprites.inline, shiny = m.shiny, contentDescription = null, peekable = false)
                        else EmptySlot(Sprites.inline, plus = false, quiet = true)
                    }
                }
            }
        }
        // The 48dp target reaches into the page's edge and the gap before it.
        PixelIconButton(PixelIcons.more, "Options for ${t.name}", onOptions, Modifier.drawnSize(24.dp, 48.dp), boxed = false)
    }
}

/** The name on one line. Too long, the words before a tournament placing ("· 1st") give way, never the placing. */
@Composable
private fun TeamName(name: String, modifier: Modifier) = BoxWithConstraints(modifier) {
    val style = MaterialTheme.pokiType.cardTitle
    val measurer = rowMetrics().measurer ?: rememberTextMeasurer()
    val w = constraints.maxWidth
    val shown = remember(name, style, w, measurer) { shortenKeepingTail(name) { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width <= w } }
    Text(shown, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Six 32dp sprites with 4dp between them; on a narrower row the gaps give way. */
private val SIX_WIDTH = Sprites.inline * 6 + Spacing.xs * 5

/** The list's note when saved teams couldn't be read (they stay on disk untouched); the count and the pronoun agree. */
internal fun unreadableWords(n: Int): String =
    if (n == 1) "1 team couldn't be read. It's kept as is." else "$n teams couldn't be read. They're kept as is."

/** What can be done with the folder [name] of [teams] teams; deleting it keeps them. */
internal fun folderActions(rename: String, name: String, teams: Int, onRename: (String) -> Unit, onDelete: (String) -> Unit): List<SheetAction> = listOf(
    SheetAction(rename, Glyphs.pencil.icon) { onRename(name) },
    SheetAction("Delete folder", Glyphs.trash.icon, if (teams == 1) "Its team stays" else "Its $teams teams stay", null, destructive = true) { onDelete(name) },
)

/** The other ways to a team, and the Pokémon the player owns. */
internal fun moreTeamsMenu(onScan: () -> Unit, onOpenCollection: (() -> Unit)?): List<SheetAction> = listOfNotNull(
    SheetAction("Scan QR", ShareIcons.qr, onClick = onScan),
    onOpenCollection?.let { SheetAction("My Pokémon", IconMeaning.Collection, onClick = it) },
)

/** A team's menu in the list, for a hold or "⋯". */
internal fun teamRowMenu(
    id: String, onSharePicture: (String) -> Unit, onShare: (String) -> Unit, onRename: (String) -> Unit, onDuplicate: (String) -> Unit, onMove: (String) -> Unit,
    battle: List<SheetAction>, onDelete: (String) -> Unit,
): List<SheetAction> = listOf(
    SheetAction("Share picture", Glyphs.picture.icon) { onSharePicture(id) },
    SheetAction("Share", Glyphs.external.icon) { onShare(id) },
    SheetAction("Rename", Glyphs.pencil.icon) { onRename(id) },
    SheetAction("Duplicate", Glyphs.copy.icon) { onDuplicate(id) },
    SheetAction("Move to folder", Glyphs.folder.icon) { onMove(id) },
) + battle + SheetAction("Delete", Glyphs.trash.icon, null, null, destructive = true) { onDelete(id) }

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
