package app.pokihelp.feature.teams.page

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.MoveToFolderSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.RenameSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.TeamFolderState
import app.pokihelp.feature.teams.TeamNoteCard
import app.pokihelp.feature.teams.brainui.Fixes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.HistoryIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.ui.Routes
import kotlinx.coroutines.delay

/** Where the page leads. Every default does nothing, for previews. */
class TeamPageNav(
    val onBack: () -> Unit = {},
    val onOpenInCalc: (TeamSlot) -> Unit = {},
    val onOpenMatchup: (CalcInputs) -> Unit = {}, // the calc with both sides filled in
    val onOpenCounters: (threat: String?) -> Unit = {},
    val onOpenWeakness: (type: String) -> Unit = {},
    val onOpenPlanner: () -> Unit = {},
    val onOpenMetaCheck: () -> Unit = {},
    val onOpenHistory: () -> Unit = {},
    val onOpenCollection: () -> Unit = {},
    val onOpenTool: (route: String) -> Unit = {},
    val onOpenPokemon: (speciesId: String) -> Unit = {}, // its Pokémon page, from the slot editor's picture (the form shown)
)

/** The bar menu's actions that need more than the team: sharing, folders and delete. */
class TeamPageMenu(
    val shareActions: List<SheetAction> = emptyList(),
    val folders: TeamFolderState = TeamFolderState(null, emptyList()),
    val onMoveToFolder: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
)

private enum class PageSheet { POKEMON, PICK, MENU, TOOLS, SHARE, NOTES, RENAME, FOLDER, IMPROVE, AROUND, CORES }

/**
 * The team page (spec 1): bar, the six, the tabs and the open tab. [analysis] is null until its first part is ready. Each tab,
 * the Pokémon sheet and the picker is its own file with plain inputs; this file only places them and opens sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamPage(
    state: TeamEditorUiState, actions: TeamEditorActions, analysis: TeamAnalysis?, tab: TeamTab, onTab: (TeamTab) -> Unit,
    modifier: Modifier = Modifier,
    data: GameData? = null, // null in previews: what needs the app container is left out
    canUndo: Boolean = false, canRedo: Boolean = false, saveFailed: Boolean = false,
    owned: Set<String> = emptySet(), // My Pokémon species ids, badged in the picker
    mostUsed: (TeamSlot) -> Pair<MostUsed, String>? = { null },
    picker: PickerSources = PickerSources(), // what others play, for the picker's orders
    nav: TeamPageNav = TeamPageNav(), menu: TeamPageMenu = TeamPageMenu(),
    pair: DamagePair = DamagePair(), // what Damage was asked to show; the view model owns it
    damage: DamageActions = DamageActions(), choices: FoeChoices = FoeChoices(),
    onRemoved: (message: String, undo: () -> String?) -> Unit = { _, _ -> }, // undo gives what to say when it can't put it back
    onJump: (TeamTab) -> Unit = onTab, // a link on a tab (a Threats row, a Summary headline) opens another tab
    jumpedFrom: TeamTab? = null, // the tab that link came from: system Back returns there before it leaves the page
    onJumpBack: () -> Unit = {},
) {
    BackHandler(enabled = jumpedFrom != null, onBack = onJumpBack)
    var sheet by rememberSaveable { mutableStateOf<PageSheet?>(null) }
    var slot by rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    val reduced = rememberReducedMotion()
    val density = LocalDensity.current
    var compact by remember { mutableStateOf(false) }
    // The header's two heights, measured as each is shown, so the shrink knows how much room it gives back.
    var fullHeight by remember { mutableIntStateOf(0) }
    var compactHeight by remember { mutableIntStateOf(0) }
    val startPx = with(density) { 24.dp.roundToPx() }
    val estimatePx = with(density) { COMPACT_HEADER_ESTIMATE.roundToPx() }
    LaunchedEffect(scroll, startPx, estimatePx) {
        snapshotFlow { compactHeader(scroll.value, scroll.maxValue, compact, startPx, savedHeight(fullHeight, compactHeight, estimatePx)) }
            .collect { compact = it }
    }
    // Item 37: each tab comes back where it was left (a tab not visited yet starts at its top, header and all). The place is
    // kept per tab as the page scrolls; on a switch the new tab's place is restored once it has been laid out.
    val tabScroll = rememberSaveable { IntArray(TeamTab.entries.size) }
    LaunchedEffect(tab) {
        val target = tabScroll[tab.ordinal]
        if (scroll.value != target) {
            withFrameNanos {} // the new tab's content is measured first, so a far place isn't cut short
            scroll.scrollTo(target)
        }
        snapshotFlow { scroll.value }.collect { tabScroll[tab.ordinal] = it }
    }
    var speedSwitches by rememberSaveable { mutableStateOf(SpeedSwitches()) } // above the fade, so another tab's visit keeps them
    var field by rememberSaveable { mutableStateOf<SheetField?>(null) }
    var foeSet by remember { mutableStateOf<Foe?>(null) } // the Damage tab's foe set, open as a full page
    val edit: (Int, SheetField?) -> Unit = { i, part -> slot = i; field = part; sheet = if (state.slots[i].species == null) PageSheet.PICK else PageSheet.POKEMON }
    val slotAsked by TeamSlotRequest.asked.collectAsStateWithLifecycle()
    LaunchedEffect(state.team.id, slotAsked) { TeamSlotRequest.take(state.team.id)?.takeIf { it in state.slots.indices }?.let { edit(it, null) } } // "Open" on "Added … to …"
    // A9: an empty team has nothing to analyse, so it shows no tabs, only the ways to start.
    val empty = teamIsEmpty(state.slots.map { it.species?.id })

    // The slot editor is a page in the team page's place (B27): the page itself steps aside while it is open.
    if ((sheet != PageSheet.POKEMON || state.slots[slot].species == null) && foeSet == null) Column(modifier.fillMaxSize()) {
        TeamBar(state.team.name, nav.onBack, {}) { // owner 2026-12-26: no second full-name line (no wasted space)
            // A6: while the header is shrunk, Undo sits at the end of the mini strip instead.
            if (!compact) TeamUndo(canUndo, actions::onUndo)
            PixelIconButton(ShareIcons.more, "Team menu", { sheet = PageSheet.MENU }, Modifier.padding(end = screenPadding() - 10.dp), boxed = false)
        }
        // The bar's title ends in an ellipsis when long; the whole name goes right under it, as plain text (the bar already speaks it).
        // Icon + words until a save succeeds; the edits stay on screen and keep retrying.
        if (saveFailed) NoteRow("Couldn't save. Retrying… Keep ${AppIdentity.APP_NAME} open, or your latest changes may be lost.", Modifier.padding(horizontal = screenPadding(), vertical = Spacing.sm))
        // The pinned header: the six, then the tabs; it shrinks when the page scrolls and grows back at the top.
        Column(
            Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else tween(Motion.glideMs))
                .onSizeChanged { if (compact) compactHeight = it.height else fullHeight = it.height },
        ) {
            TeamStrip(
                state.slots, state.rules, state.megaTypes, compact, { edit(it, null) }, actions::onSwap,
                trailing = if (compact) { { TeamUndo(canUndo, actions::onUndo) } } else null,
            )
            if (!empty) TeamTabs(tab, onTab)
        }
        val tabMotion = rememberTabMotion(tab.ordinal)
        Column(
            Modifier.weight(1f).fillMaxWidth().swipeTabs(TeamTab.entries.size, tab.ordinal, { onTab(TeamTab.entries[it]) }, motion = tabMotion)
                .verticalScroll(scroll).padding(bottom = Spacing.xl),
        ) {
            CompositionLocalProvider(LocalSlotShiny provides { i -> i != null && state.team.slots.getOrNull(i)?.shiny == true }) {
                // The shared tab-content wrapper (item 11) replaced the cross-fade: the new tab steps in from the side it was swiped from.
                Column(
                    Modifier.tabContent(tabMotion).padding(horizontal = screenPadding()).padding(top = Rhythm.block),
                    verticalArrangement = Arrangement.spacedBy(Rhythm.block),
                ) {
                    if (empty) EmptyTeam(
                        onAdd = { edit(0, null) },
                        onAround = if (data != null) { { sheet = PageSheet.AROUND } } else null,
                        onBestSix = { nav.onOpenTool(Routes.bestSix()) },
                        onCore = if (data != null) { { sheet = PageSheet.CORES } } else null,
                    )
                    else OpenTab(tab, analysis, pair, state, actions, data, nav, edit, onJump, damage, choices, mostUsed, speedSwitches, { foeSet = it }) { speedSwitches = it }
                }
            }
        }
    }

    // The foe's set from the Damage tab: a page in the team page's place, like the slot editor (the owner, 2026-12-26).
    foeSet?.let { f -> if (data != null) FoeSetPage(f, data, state, mostUsed, nav, damage.onFoeSet) { foeSet = null } }
    val close = { sheet = null }
    val brain = analysis?.input?.brain
    when (sheet) {
        // An empty slot has no sheet. Right after a pick the new team can arrive a frame later; after an Undo it stays empty, so it closes.
        PageSheet.POKEMON -> if (state.slots[slot].species == null) LaunchedEffect(Unit) { delay(500); close() }
        else SlotEditorPage(
            state, slot, actions, data, remember(state.slots[slot].slot.speciesId, state.slots[slot].slot.item, mostUsed) { mostUsed(state.slots[slot].slot) }, nav,
            onChange = { sheet = PageSheet.PICK },
            onRemove = {
                val at = slot
                val removed = state.slots[at]
                close()
                actions.onClearSlot(at)
                onRemoved("Removed ${removed.species?.let(::displayName)}") { actions.onPutBack(at, removed.slot) }
            },
            onDismiss = close, field = field, canUndo = canUndo, doubles = picker.doubles, brain = brain, mostUsedOf = mostUsed,
        )
        // Picking goes on to the new Pokémon's own sheet, where its build starts.
        PageSheet.PICK -> if (data != null) PokemonPicker(
            state.roster, owned, data, state.team.slots, slot, brain, picker, { actions.onSpecies(slot, it); field = null; sheet = PageSheet.POKEMON }, close,
        )
        PageSheet.MENU -> ActionSheet(
            teamTitle(state.team.name),
            teamMenu(canRedo, state.team.note, menu.folders.current, canImprove = brain != null && data != null && state.team.slots.any { it.speciesId != null }) { pick ->
                when (pick) {
                    TeamMenuPick.REDO -> actions.onRedo()
                    TeamMenuPick.IMPROVE -> sheet = PageSheet.IMPROVE
                    TeamMenuPick.RENAME -> sheet = PageSheet.RENAME
                    TeamMenuPick.SHARE -> sheet = PageSheet.SHARE
                    TeamMenuPick.NOTES -> sheet = PageSheet.NOTES
                    TeamMenuPick.HISTORY -> nav.onOpenHistory()
                    TeamMenuPick.TOOLS -> sheet = PageSheet.TOOLS
                    TeamMenuPick.FOLDER -> sheet = PageSheet.FOLDER
                    TeamMenuPick.PRINT -> nav.onOpenTool(Routes.teamSheet(state.team.id))
                    TeamMenuPick.DELETE -> menu.onDelete()
                }
            },
            close,
        )
        PageSheet.TOOLS -> ActionSheet("Tools", toolsMenu(state.team.id, nav.onOpenPlanner, nav.onOpenMetaCheck, nav.onOpenTool), close)
        PageSheet.SHARE -> ActionSheet("Share team", menu.shareActions, close)
        PageSheet.NOTES -> PixelBottomSheet(close) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) { TeamNoteCard(state.team.note, actions::onNote) }
        }
        PageSheet.RENAME -> RenameSheet(state.team.name, { actions.onRename(it); close() }, close)
        PageSheet.FOLDER -> MoveToFolderSheet(teamTitle(state.team.name), menu.folders.current, menu.folders.all, { menu.onMoveToFolder(it); close() }, close)
        // The whole team in one edit, so one Undo takes every applied change back.
        PageSheet.IMPROVE -> if (brain == null || data == null) LaunchedEffect(Unit) { close() }
        else ImproveSheet(brain, data, state.team.slots, state.team.name, { slots -> actions.onReplaceTeam(state.team.copy(slots = slots)); close() }, close)
        // "Build around a Pokémon" from the empty team: the usual picker, then Best 6 built around the pick.
        PageSheet.AROUND -> if (data == null) LaunchedEffect(Unit) { close() }
        else PokemonPicker(state.roster, owned, data, state.team.slots, 0, brain, picker, { id -> close(); nav.onOpenTool(Routes.bestSix(id)) }, close)
        // Coach item 5: a core from the top tournament teams of one style, with its usual sets; one Undo takes it back.
        PageSheet.CORES -> if (data == null) LaunchedEffect(Unit) { close() }
        else ProvenCoresDialog(data, close) { slots -> actions.onReplaceTeam(state.team.copy(slots = slots)); close() }
        null -> {}
    }
}

private fun teamTitle(name: String) = name.trim().ifEmpty { "Untitled team" }

/** No Pokémon in any slot: the page shows the ways to start instead of the tabs (A9). */
internal fun teamIsEmpty(species: List<String?>): Boolean = species.all { it == null }

internal const val EMPTY_TEAM_TITLE = "Start your team"
internal const val EMPTY_TEAM_ADD = "Add first Pokémon"
internal const val EMPTY_TEAM_AROUND = "Build around a Pokémon"
internal const val EMPTY_TEAM_BEST_SIX = "Let Best 6 pick"

/**
 * The empty team (A9): the mascot, "Start your team", the one gold "Add first Pokémon" (the picker for slot 1), then the outlined
 * ways to start: Build around a Pokémon ([onAround]: pick one, then Best 6 builds around it; null without the game data), Let
 * Best 6 pick, and Start from a proven core ([onCore], coach item 5; null without the game data). The tabs come back with the first
 * member.
 */
@Composable
private fun EmptyTeam(onAdd: () -> Unit, onAround: (() -> Unit)?, onBestSix: () -> Unit, onCore: (() -> Unit)? = null) =
    EmptyState(BittoPose.Wave, EMPTY_TEAM_TITLE, "Pick one Pokémon and the checks start, or let the app build a team.") {
        Column(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton(EMPTY_TEAM_ADD, onAdd, Modifier.fillMaxWidth(), style = PixelButtonStyle.Primary, icon = PixelIcons.plus)
            if (onAround != null) PixelButton(EMPTY_TEAM_AROUND, onAround, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.star)
            PixelButton(EMPTY_TEAM_BEST_SIX, onBestSix, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle)
            if (onCore != null) PixelButton(EMPTY_TEAM_CORE, onCore, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.trophy)
        }
    }

/**
 * Undo as a bare 48dp icon (A7): the art at full strength when there is something to undo, else a faint outline at 38% with no box,
 * so it reads as unavailable rather than broken.
 */
@Composable
internal fun TeamUndo(canUndo: Boolean, onUndo: () -> Unit) = Box(
    Modifier.size(48.dp).pixelClickable(enabled = canUndo, role = Role.Button, onClick = onUndo)
        .semantics { contentDescription = if (canUndo) "Undo" else "Undo, unavailable" },
    contentAlignment = Alignment.Center,
) {
    Image(rememberVectorPainter(HistoryIcons.undo), null, Modifier.size(Dense.glyphButton).alpha(undoAlpha(canUndo)))
}

/** Undo's art alpha: full when it can undo, 38% when it can't (A7). */
internal fun undoAlpha(canUndo: Boolean): Float = if (canUndo) 1f else 0.38f

/** The whole name, shown under the bar only when the bar had to cut it. */

/** Back, the team's name and [actions]; also the bar of the page's loading and error states. */
@Composable
internal fun TeamBar(name: String, onBack: () -> Unit, onTitleCut: (Boolean) -> Unit = {}, actions: @Composable RowScope.() -> Unit = {}) = PixelTopAppBar(
    teamTitle(name), navigationIcon = if (app.pokihelp.ui.LocalPageBeside.current) null else ({ PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 10.dp), boxed = false) }), onTitleCut = onTitleCut, actions = actions, // no arrow beside the list (wave 3 item 3)
)

/**
 * The open tab's part, its skeleton while the first answer is on its way, or a sentence when it failed. A part that waits for a newer
 * answer stays, with "updating"; Damage for another [pair] than it was worked out for keeps its rows and waits below them.
 */
@Composable
private fun OpenTab(
    tab: TeamTab, analysis: TeamAnalysis?, pair: DamagePair, state: TeamEditorUiState, actions: TeamEditorActions, data: GameData?, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit, damage: DamageActions, choices: FoeChoices, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?,
    speedSwitches: SpeedSwitches, onOpenFoeSet: (Foe) -> Unit, onSpeedSwitches: (SpeedSwitches) -> Unit,
) {
    val updating = analysis != null && tab in analysis.pending
    // The foes the rows are about: Threats and Speed place the "vs Top 20" chip in their own card (B22); Damage opens the same
    // sheets from its foe picker (B23). Each tab puts the source line at its end.
    val foes = if (analysis == null) null else when (tab) {
        TeamTab.THREATS -> analysis.threats?.foes
        TeamTab.SPEED -> analysis.speed?.foes
        TeamTab.DAMAGE -> analysis.damage?.foes
        else -> null
    }
    val tournament = analysis?.input?.brain?.context?.metaTeams.orEmpty()
    val against: @Composable () -> Unit = { if (data != null && foes != null) FoesChip(data, foes, tournament, choices) }
    val againstSheet: @Composable (Boolean, () -> Unit) -> Unit = { open, onClose -> if (data != null && foes != null) FoesSheets(data, foes, tournament, choices, open, onClose) }
    when {
        analysis != null && tab in analysis.failed -> PixelCard { NoteRow("${tab.label} can't be worked out for this team right now. Your team is saved and not affected.") }
        // Damage for another pair keeps its two rows (the new pick already shows) and waits with skeletons below them.
        analysis == null || !analysis.has(tab) -> repeat(2) { SkeletonCard(lines = 3) }
        else -> when (tab) {
            TeamTab.SUMMARY -> SummaryTab(analysis, data, state, actions, nav, onEdit, onTab, choices)
            TeamTab.DEFENSE -> DefenseTab(analysis.defense!!, updating, nav.onOpenWeakness)
            TeamTab.OFFENSE -> {
                val brain = analysis.input.brain
                OffenseTab(
                    analysis.offense!!, updating,
                    if (brain == null || data == null) null else { open, onClose -> Fixes(CheckKind.COVERAGE.takeIf { open }, brain, data, state, actions, nav, onClose) },
                )
            }
            TeamTab.THREATS -> {
                val part = analysis.threats!!
                val brain = analysis.input.brain as? DefaultTeamBrain
                var fixing by rememberSaveable { mutableStateOf<String?>(null) }
                // The brain judges its own Top N by their most used sets: no fix for a team's foes or a set the player changed.
                val known by produceState(emptySet<String>(), brain) { value = withContext(Dispatchers.Default) { brain?.threats.orEmpty().mapTo(HashSet()) { it.form.id } } }
                val top = part.foes as? Foes.Top
                ThreatsTab(
                    part, updating, against, fixable = { r -> top != null && r.foe !in top.edits && r.species.id in known },
                    onFix = if (brain == null || data == null) null else { r -> fixing = r.species.id },
                ) { damage.onConditions(Conditions(trickRoom = it.best.trickRoom)); damage.onMine(it.best.slot); damage.onFoe(it.foe); onTab(TeamTab.DAMAGE) } // the row's verdict, not older conditions
                val foe = fixing
                if (foe != null && brain != null && data != null) {
                    val slots = state.team.slots
                    val anchor = remember(data, state.team.name, slots) { anchorFromName(data, state.team.name, slots) }
                    MatchupFixSheet(brain, slots, anchor, foe, displayName(data, foe), { next -> actions.onReplaceTeam(state.team.copy(slots = next)); fixing = null }) { fixing = null }
                }
            }
            TeamTab.SPEED -> SpeedTab(analysis.speed!!, updating, state.rules.level, state.rules.maxSpTotal, speedSwitches, onSpeedSwitches, against,
                // The points alone, on the slot as it is now: an edit made since the answer stays.
                onOrder = { f -> actions.onReplaceTeam(state.team.copy(slots = state.team.slots.mapIndexed { i, s -> if (i == f.slot && s.speciesId == f.next.speciesId) s.copy(sp = f.next.sp) else s })) },
            ) { onEdit(it, null) }
            TeamTab.DAMAGE -> DamageTab(analysis.damage!!, updating, state, data, mostUsed, nav, damage, againstSheet, onOpenFoeSet, pair)
        }
    }
}

/** "Updating…" beside a tab's title, only when the newer answer takes longer than a blink, so quick edits don't make it flicker. */
@Composable
internal fun UpdatingText(updating: Boolean) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(updating) { slow = false; if (updating) { delay(300); slow = true } }
    if (updating && slow) Text("Updating…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PagePreview(dark: Boolean, tab: TeamTab) = PokiHelpTheme(darkTheme = dark) {
    val input = AnalysisInput(previewTeamData, setOf("garchomp", "incineroar"), previewTeam.slots, true, null, Foes.Top(listOf("garchomp", "incineroar")))
    val analysis = TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }
    Surface { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true, saveFailed = dark) }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 900) @Composable private fun PageSummary() = PagePreview(false, TeamTab.SUMMARY)
@Preview(showBackground = true, widthDp = 411, heightDp = 900, backgroundColor = 0xFF121430) @Composable private fun PageDefenseDark() = PagePreview(true, TeamTab.DEFENSE)
@Preview(showBackground = true, widthDp = 360, heightDp = 900) @Composable private fun PageThreatsMedium() = PagePreview(false, TeamTab.THREATS)
@Preview(showBackground = true, widthDp = 320, heightDp = 900, fontScale = 1.3f) @Composable private fun PageSpeedSmall() = PagePreview(false, TeamTab.SPEED)
@Preview(showBackground = true, widthDp = 320, heightDp = 900, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun PageDamageSmallDark() = PagePreview(true, TeamTab.DAMAGE)
@Preview(showBackground = true, widthDp = 320, heightDp = 1900, fontScale = 1.3f) @Composable private fun SheetSmall() = PokiHelpTheme(darkTheme = false) {
    Surface {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            PokemonSheetContent(previewEditorState, 0, object : TeamEditorActions {}, null, null, TeamPageNav(), {}, {}, {})
        }
    }
}
