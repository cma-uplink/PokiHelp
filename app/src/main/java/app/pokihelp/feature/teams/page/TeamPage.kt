package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionRow
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SavedDataLine
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.soundFlags
import app.pokihelp.core.domain.brain.teamSetCheck
import app.pokihelp.feature.builder.speciesName
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.teams.MoveToFolderSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.RenameDialog
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.TeamFolderState
import app.pokihelp.feature.teams.TeamNotesSheet
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.Routes
import app.pokihelp.ui.mayShowPageBeside
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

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
    val folders: TeamFolderState = TeamFolderState(null),
    val onMoveToFolder: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
)

private enum class PageSheet { POKEMON, PICK, MENU, SHARE, NOTES, RENAME, FOLDER, CORES }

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
    canUndo: Boolean = false, canRedo: Boolean = false, saveFailed: Boolean = false, onRetrySave: () -> Unit = {},
    owned: Set<String> = emptySet(), // My Pokémon species ids, badged in the picker
    mostUsed: (TeamSlot) -> Pair<MostUsed, String>? = { null },
    picker: PickerSources = PickerSources(), // what others play, for the picker's orders
    nav: TeamPageNav = TeamPageNav(), menu: TeamPageMenu = TeamPageMenu(),
    pair: DamagePair = DamagePair(), // what Damage was asked to show; the view model owns it
    damage: DamageActions = DamageActions(), choices: FoeChoices = FoeChoices(),
    onRemoved: (message: String, undo: () -> String?) -> Unit = { _, _ -> }, // a removal or an applied fix; undo gives what to say when it can't put it back
    onJump: (TeamTab) -> Unit = onTab, // a link on a tab (a Threats row, a Summary headline) opens another tab
    jumpedFrom: TeamTab? = null, // the tab that link came from: system Back returns there before it leaves the page
    onJumpBack: () -> Unit = {},
    cores: Boolean = true, // real tournament teams to take a proven core from
    builder: TeamBuilderSource? = null, // null in previews: the builder's buttons are off
    example: Boolean = false, // the guide's team: the builder's buttons show, with nothing behind them
) {
    BackHandler(enabled = jumpedFrom != null, onBack = onJumpBack)
    var sheet by rememberSaveable { mutableStateOf<PageSheet?>(null) }
    var slot by rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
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
    val reduced = rememberReducedMotion()
    val wide = LocalWidthClass.current == WidthClass.Expanded && !LocalPageBeside.current
    val panes = wide && mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current) // a phone held sideways is too low for two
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
    val team by rememberUpdatedState(state.team)
    // One slot changed from a tab: the message's Undo puts back that slot alone, and only while nobody changed it again.
    val onSlot: SlotChange = { i, message, change ->
        val was = team.slots[i]
        val now = change(was)
        if (now != was) {
            fun put(slot: TeamSlot) = actions.onReplaceTeam(team.copy(slots = team.slots.mapIndexed { n, s -> if (n == i) slot else s }))
            put(now)
            onRemoved(message) { undoSlot(team.slots[i], was, now, ::put) }
        }
    }
    // The slots with something in the set check, for the "!" on their sprites; the old answer stays until the next one is there.
    val coach = analysis?.input?.brain as? DefaultTeamBrain
    val flagged by produceState(emptySet<Int>(), coach, state.team.slots) {
        value = if (coach == null) emptySet() else withContext(Dispatchers.Default) { runCatching { soundFlags(coach, state.team.slots, teamSetCheck(coach, state.team.slots)) { ensureActive() }.mapTo(HashSet()) { it.first.slot } }.getOrDefault(emptySet()) }
    }
    // Several slots changed by an engine: only what it changed goes onto the team as it is now, and Undo takes back only that.
    val onSlots: SlotsApply = apply@{ message, from, to ->
        val d = data ?: return@apply false
        val change = slotsChange(from, to)
        val next = applySlots(d, team.slots, change) ?: return@apply false
        actions.onReplaceTeam(team.copy(slots = next))
        onRemoved(message) {
            if (change.was.all { (i, s) -> team.slots.getOrNull(i) == s }) null // the bar's Undo was quicker
            else undoSlots(d, team.slots, change)?.let { actions.onReplaceTeam(team.copy(slots = it)); null } ?: SLOTS_CHANGED_SINCE
        }
        true
    }
    val (asked, buildPage) = rememberTeamBuilder(builder, data, state.team, actions, onSlots) { nav.onOpenTool(Routes.build()) }
    val build = if (example) remember { TeamBuilderHost({}, { _, _ -> }, { team }, open = false) } else asked
    var details by rememberSaveable { mutableStateOf(false) } // the score details, a page of their own (B13)
    val detail = analysis?.summary?.takeIf { details && sheet == null && it.score != null }
    var speedLine by rememberSaveable { mutableStateOf(false) } // the Speed line on a page of its own (T8b)
    val fullLine = analysis?.speed?.takeIf { speedLine && it.members.isNotEmpty() }
    // The Damage tab's foe set, open as a full page: the foe's key is kept over a rotation, the foe itself comes back with Damage.
    var foeSetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var foeSetLast by remember { mutableStateOf<Foe?>(null) }
    val foeSet = foeSetKey?.let { k -> analysis?.damage?.foe?.takeIf { it.key == k } ?: foeSetLast?.takeIf { it.key == k } }
    var incoming by rememberSaveable { mutableStateOf<String?>(null) } // a move the Offense tab suggests, on its way into the slot
    // The picker opened for a weakness: the attack to stop, and one type when that was tapped.
    var against by rememberSaveable { mutableStateOf<Pair<String, String?>?>(null) }
    val edit: (Int, SheetField?) -> Unit = { i, part -> slot = i; field = part; incoming = null; against = null; sheet = if (state.slots[i].species == null) PageSheet.PICK else PageSheet.POKEMON }
    val fixer = if (data == null || analysis == null || example) null else remember(coach, state.team.slots, state.team.main, state.roster, data) {
        val slots = state.team.slots
        WeaknessHost(
            slots.indexOfFirst { it.speciesId == null }.takeIf { it >= 0 }, state.roster, data,
            coach?.let { c -> { type, cancel -> mends(c, slots, state.team.main, type, cancel) } },
            { i, attack, type -> slot = i; against = attack to type; sheet = PageSheet.PICK }, mustStay(data, slots, state.team.main),
        ) { m -> onSlots(mendMessage(m), slots, applyChanges(slots, listOf(m.fix.change))) }
    }
    // The same for Threats, Offense and Speed: each opens a problem with its own way into the builder.
    val fixHost: ((BuilderProblem?) -> FixHost)? = if (data == null || coach == null || example) null else remember(coach, state.team.slots, state.team.main, data, build) {
        val slots = state.team.slots
        val find: (TeamProblem, () -> Unit) -> Mends? = { p, cancel -> fixes(coach, slots, state.team.main, p, cancel) } // one for all: a new one would start the search again
        { problem: BuilderProblem? ->
            FixHost(
                slots.all { it.speciesId != null }, data, { i -> battleSpecies(data, slots[i]) }, find,
                build?.let { b -> { b.open(BuilderTask.FIX, problem) } },
            ) { m -> onSlots(mendMessage(m), slots, applyChanges(slots, listOf(m.fix.change))) }
        }
    }
    val putMove: (Int, String) -> Unit = { i, id -> edit(i, null); incoming = id }
    val slotAsked by TeamSlotRequest.asked.collectAsStateWithLifecycle()
    LaunchedEffect(state.team.id, slotAsked) { TeamSlotRequest.take(state.team.id)?.takeIf { it in state.slots.indices }?.let { edit(it, null) } } // "Open" on "Added … to …"
    // A9: an empty team has nothing to analyse, so it shows no tabs, only the ways to start.
    val empty = teamIsEmpty(state.slots.map { it.species?.id })

    // The best letter this team had while its page is open, kept over the builder: a better one after a change makes the mascot cheer once.
    val graded = analysis?.summary?.score?.takeIf { it.grade != null }
    var best by remember(state.team.id) { mutableStateOf<Pair<Grade, List<TeamSlot>>?>(null) }
    var cheer by remember(state.team.id) { mutableStateOf(false) }
    LaunchedEffect(state.team.id, graded) {
        val slots = analysis?.input?.slots ?: return@LaunchedEffect
        if (gradeRose(best?.first, graded) && best?.second != slots) cheer = true
        graded?.grade?.let { g -> if (best.let { it == null || g < it.first }) best = g to slots }
    }

    // The builder's answer stands in the page's place; what was open under it (the slot editor) is there again after it.
    if (build?.open == true) { InPlace(buildPage); return }

    // The slot editor is a page in the team page's place (B27): the page itself steps aside while it is open.
    if ((sheet != PageSheet.POKEMON || state.slots[slot].species == null) && foeSet == null && fullLine == null && detail == null) Column(modifier.fillMaxSize()) {
        // A page of its own on a wide window has the six in its bar; scrolled away, the six take the name's place at 32dp (T2a).
        val strip: @Composable (StripPlace, Modifier) -> Unit = { place, m -> TeamStrip(state.slots, state.rules, state.megaTypes, place, { edit(it, null) }, actions::onSwap, m.tourSpot(TourSpot.TeamSix), flagged) }
        val inBar = compact && !wide
        val toTop = rememberCoroutineScope()
        TeamBar(
            state.team.name.takeUnless { inBar }, nav.onBack, onRename = { sheet = PageSheet.RENAME },
            strip = if (inBar) ({ MiniStrip(state.slots) { toTop.launch { if (reduced) scroll.scrollTo(0) else scroll.animateScrollTo(0) } } }) else null,
        ) {
            if (wide) strip(StripPlace.WIDE_BAR, Modifier.padding(end = Spacing.md).width(StripPlace.WIDE_BAR.width))
            PixelIconButton(Glyphs.undo.icon, if (canUndo) "Undo" else "Undo, nothing to undo", actions::onUndo, enabled = canUndo, boxed = false, iconSize = AppIconSize.bar)
            PixelIconButton(PixelIcons.more, "Team menu", { sheet = PageSheet.MENU }, Modifier.padding(end = screenPadding() - 12.dp), boxed = false)
        }
        // The pinned header: the six, then the tabs. The strip leaves when the page scrolls and comes back at the top.
        Column(Modifier.fillMaxWidth().zIndex(1f).onSizeChanged { if (compact) compactHeight = it.height else fullHeight = it.height }) {
            if (!wide) AnimatedVisibility(
                !compact, enter = if (reduced) EnterTransition.None else expandVertically(tween(Motion.glideMs), clip = false), exit = if (reduced) ExitTransition.None else shrinkVertically(tween(Motion.glideMs), clip = false),
            ) { strip(StripPlace.ROW, Modifier.fillMaxWidth().padding(start = screenPadding(), end = screenPadding(), top = 2.dp, bottom = Spacing.sm)) }
            if (!empty) TeamTabs(tab, onTab, wide, Modifier.tourSpot(TourSpot.TeamTabs))
            if (!empty) SavedDataLine(Modifier.padding(horizontal = screenPadding()))
            if (saveFailed) SaveFailedLine(onRetrySave)
        }
        val tabMotion = rememberTabMotion(tab.ordinal)
        val swipe = Modifier.weight(1f).fillMaxWidth().swipeTabs(TeamTab.entries.size, tab.ordinal, { onTab(TeamTab.entries[it]) }, motion = tabMotion)
        val open: @Composable () -> Unit = {
            OpenTab(tab, analysis, pair, state, actions, data, nav, edit, putMove, onJump, damage, choices, mostUsed, speedSwitches, { foeSetKey = it.key; foeSetLast = it }, panes, build, onSlot, onSlots, { details = true }, { speedLine = true }, cheer, { cheer = false }, fixer, fixHost) { speedSwitches = it }
        }
        CompositionLocalProvider(LocalSlotShiny provides { i -> i != null && state.team.slots.getOrNull(i)?.shiny == true }, LocalSlotSet provides { i -> i?.let(state.team.slots::getOrNull) }) {
            // Summary and Threats stand in two panes on a wide page, each with its own scroll.
            if (!empty && panes && tab in WIDE_TABS && analysis?.has(tab) == true) Box(swipe.tabContent(tabMotion)) { open() }
            // The shared tab-content wrapper (item 11): the new tab steps in from the side it was swiped from.
            else Column(swipe.verticalScroll(scroll).tabContent(tabMotion).padding(horizontal = if (wide) WIDE_PAGE_PAD else screenPadding()).padding(bottom = Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                if (empty) EmptyTeam(
                    onAdd = { edit(0, null) },
                    onBuild = { if (build != null) build.open() else nav.onOpenTool(Routes.build()) },
                    onCore = if (data != null) { { sheet = PageSheet.CORES } } else null,
                )
                else open()
            } }
        }
    }

    if (fullLine != null && sheet != PageSheet.POKEMON) CompositionLocalProvider(LocalSlotShiny provides { i -> i != null && state.team.slots.getOrNull(i)?.shiny == true }, LocalSlotSet provides { i -> i?.let(state.team.slots::getOrNull) }) {
        InPlace { SpeedLinePage(fullLine, speedSwitches, { speedSwitches = it }, { edit(it, null) }) { speedLine = false } }
    }
    val judge = analysis?.input?.brain
    if (detail != null) InPlace { ScoreDetailsPage(
        detail.score!!, detail.threats, detail.todo.size, analysis?.let { metaTeamNames(it, data) }.orEmpty(),
        onBuild = build?.let { b -> { details = false; b.open() } },
        onTab = { details = false; if (it != tab) onJump(it) }, onBack = { details = false }, sources = summarySources(analysis?.threats?.foes, detail.threats),
    ) {
        val foes = analysis?.threats?.foes ?: analysis?.input?.foes
        if (data != null && foes != null) FoesChip(data, foes, judge?.context?.metaTeams.orEmpty(), choices)
    } }
    // The foe's set from the Damage tab: a page in the team page's place, like the slot editor (the owner, 2026-12-26).
    foeSet?.let { f -> if (data != null) InPlace { FoeSetPage(f, data, state, mostUsed, damage.onFoeSet) { foeSetKey = null; foeSetLast = null } } }
    val close = { sheet = null }
    val brain = analysis?.input?.brain
    when (sheet) {
        // An empty slot has no sheet. Right after a pick the new team can arrive a frame later; after an Undo it stays empty, so it closes.
        PageSheet.POKEMON -> if (state.slots[slot].species == null) LaunchedEffect(Unit) { delay(500); close() }
        else if (data != null) SlotEditorPage(
            state, slot, actions, data, remember(state.slots[slot].slot.speciesId, state.slots[slot].slot.item, mostUsed) { mostUsed(state.slots[slot].slot) }, nav,
            onChange = { against = null; sheet = PageSheet.PICK },
            onRemove = {
                val at = slot
                val removed = state.slots[at]
                close()
                actions.onClearSlot(at)
                onRemoved("Removed ${removed.species?.let(::displayName)}") { actions.onPutBack(at, removed.slot) }
            },
            onDismiss = close, field = field, canUndo = canUndo, doubles = picker.doubles, brain = brain, mostUsedOf = mostUsed, incoming = incoming, onTune = build?.let { b -> { incoming = null; b.tune(slot) } },
        )
        // Picking goes on to the new Pokémon's own sheet, where its build starts.
        PageSheet.PICK -> if (data != null) PokemonPicker(
            state.roster, owned, data, state.team.slots, slot, brain, picker, { id ->
                // Picked to stop an attack: it comes with its most used set, so its ability and item are there at once.
                val ready = against?.let { (attack, _) -> coach?.let { c -> readyAgainst(c, id, state.team.slots, slot, attack) } }
                if (ready != null) onSlot(slot, "${speciesName(data, id)} is on the team") { ready } else actions.onSpecies(slot, id)
                against = null; field = null; incoming = null; sheet = PageSheet.POKEMON }, close,
            onWhyNot = { why -> why.slots?.let { actions.onReplaceTeam(state.team.copy(slots = it)) }; close() },
            onOpenSettings = { close(); nav.onOpenTool(Routes.DONT_SUGGEST) },
            start = against?.let { (attack, type) -> PickerStart(types = listOfNotNull(type), stops = attack) } ?: PickerStart(),
        )
        PageSheet.MENU -> TeamMenuSheet(
            teamTitle(state.team.name),
            { onTools ->
                teamMenu(canRedo, build = build?.let { builderLabel(state.team.slots) }) { pick ->
                    if (pick != TeamMenuPick.TOOLS) close()
                    when (pick) {
                        TeamMenuPick.REDO -> actions.onRedo()
                        TeamMenuPick.IMPROVE -> build?.open()
                        TeamMenuPick.RENAME -> sheet = PageSheet.RENAME
                        TeamMenuPick.SHARE -> sheet = PageSheet.SHARE
                        TeamMenuPick.NOTES -> sheet = PageSheet.NOTES
                        TeamMenuPick.HISTORY -> nav.onOpenHistory()
                        TeamMenuPick.TOOLS -> onTools()
                        TeamMenuPick.FOLDER -> sheet = PageSheet.FOLDER
                        TeamMenuPick.PRINT -> nav.onOpenTool(Routes.teamSheet(state.team.id))
                        TeamMenuPick.DELETE -> menu.onDelete()
                    }
                }
            },
            toolsMenu(state.team.id, nav.onOpenPlanner, nav.onOpenMetaCheck, nav.onOpenTool).closing(close), close,
        )
        PageSheet.SHARE -> ActionSheet("Share", menu.shareActions, divided = true, onDismiss = close)
        PageSheet.NOTES -> TeamNotesSheet(state.team.note, actions::onNote, close)
        PageSheet.RENAME -> RenameDialog(state.team.name, { actions.onRename(it); close() }, close)
        PageSheet.FOLDER -> MoveToFolderSheet(menu.folders.current, menu.folders.counts, { menu.onMoveToFolder(it); close() }, close)
        // Coach item 5: a core from the top tournament teams of one style, with its usual sets; one Undo takes it back.
        PageSheet.CORES -> if (data == null) LaunchedEffect(Unit) { close() }
        else ProvenCoresDialog(data, close, cores, onTech = { main -> close(); nav.onOpenTool(Routes.build(main)) }) { slots -> actions.onReplaceTeam(state.team.copy(slots = slots)); close() }
        null -> {}
    }
}

/** What the message bar says once the builder's changes are in. */
internal fun improvedLine(from: List<TeamSlot>, to: List<TeamSlot>): String = slotsChange(from, to).now.size.let { if (it == 1) "Changed 1 Pokémon" else "Changed $it Pokémon" }

private fun teamTitle(name: String) = name.trim().ifEmpty { "Untitled team" }

/** Undo of one changed slot: null once it is as it [was]; else what to say, as a newer edit is never overwritten. */
internal fun undoSlot(current: TeamSlot, was: TeamSlot, changed: TeamSlot, put: (TeamSlot) -> Unit): String? = when (current) {
    changed -> { put(was); null }
    was -> null // the bar's Undo was quicker
    else -> "That Pokémon changed since. Undo in the bar takes back one change at a time."
}

/** No Pokémon in any slot: the page shows the ways to start instead of the tabs (A9). */
internal fun teamIsEmpty(species: List<String?>): Boolean = species.all { it == null }

internal const val EMPTY_TEAM_TITLE = "Start your team"
internal const val EMPTY_TEAM_ADD = "Add first Pokémon"

/**
 * The empty team (A9, TE): the mascot, "Start your team", the one gold "Add first Pokémon" (the picker for slot 1), then the other
 * ways to start: Build a team ([onBuild]: the builder) and Proven cores and fun techs ([onCore], coach item 5; null without the game
 * data). The tabs come back with the first member.
 */
@Composable
private fun EmptyTeam(onAdd: () -> Unit, onBuild: () -> Unit, onCore: (() -> Unit)? = null) {
    EmptyState(BittoPose.Idle, EMPTY_TEAM_TITLE, null, Modifier.padding(top = Spacing.xs))
    PixelButton(EMPTY_TEAM_ADD, onAdd, Modifier.tourSpot(TourSpot.AddFirst).fillMaxWidth().padding(bottom = Spacing.sm), style = PixelButtonStyle.Primary, icon = PixelIcons.plus)
    val rows = listOfNotNull(
        SheetAction(BUILD_TEAM, IconMeaning.BestSix, null, opensList = true, onClick = onBuild),
        onCore?.let { SheetAction(EMPTY_TEAM_CORE, IconMeaning.Counters, null, opensList = true, onClick = it) },
    )
    rows.forEachIndexed { i, a -> if (i > 0) PixelDivider(); ActionRow(a, onClick = a.onClick) }
}

/** A page of one column that stands in the team page's place: the team page may be as wide as the window, these are not. */
@Composable
private fun InPlace(page: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) { page() } }

/** The room at both sides of a wide page and of each of its panes. */
internal val WIDE_PAGE_PAD = Spacing.xl

/** The tabs that stand in two panes on a wide page. */
private val WIDE_TABS = setOf(TeamTab.SUMMARY, TeamTab.THREATS)

/** The first line under the tabs while a change could not be saved: the edits stay on screen and are tried again by themselves. */
@Composable
private fun SaveFailedLine(onRetry: () -> Unit) = Column(Modifier.background(MaterialTheme.colorScheme.background).padding(horizontal = screenPadding())) {
    Row(Modifier.fillMaxWidth().heightIn(min = 47.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(Glyphs.problem, 16.dp, tint = statusInk(StatusTone.BAD))
        Text("Could not save", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        PixelButton("Try again", onRetry, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
    }
    PixelDivider()
}

/** Back, the team's name (a tap renames it) and [actions]; also the bar of the page's loading and error states. [strip] takes the name's place. */
@Composable
internal fun TeamBar(name: String?, onBack: () -> Unit, onRename: (() -> Unit)? = null, strip: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) = PixelTopAppBar(
    name?.let(::teamTitle), navigationIcon = if (LocalPageBeside.current) null else ({ PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) }), // no arrow beside the list (wave 3 item 3)
    titleEnd = strip, onTitle = onRename?.let { "Rename" to it }, actions = actions,
)

/**
 * The open tab's part, its skeleton while the first answer is on its way, or a sentence when it failed. A part that waits for a newer
 * answer stays, with "updating"; Damage for another [pair] than it was worked out for keeps its rows and waits below them.
 */
@Composable
private fun OpenTab(
    tab: TeamTab, analysis: TeamAnalysis?, pair: DamagePair, state: TeamEditorUiState, actions: TeamEditorActions, data: GameData?, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onMove: (slot: Int, moveId: String) -> Unit, onTab: (TeamTab) -> Unit, damage: DamageActions, choices: FoeChoices, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?,
    speedSwitches: SpeedSwitches, onOpenFoeSet: (Foe) -> Unit, wide: Boolean, build: TeamBuilderHost?, onSlot: SlotChange, onSlots: SlotsApply, onDetails: () -> Unit, onSpeedLine: () -> Unit, cheer: Boolean, onCheered: () -> Unit, fixer: WeaknessHost?, fixHost: ((BuilderProblem?) -> FixHost)?, onSpeedSwitches: (SpeedSwitches) -> Unit,
) {
    val updating = analysis != null && tab in analysis.pending
    // The foes the rows are about: Threats and Speed place the "vs Top 20" chip in their own card (B22), Damage beside "Against". Each tab puts the source line at its end.
    val foes = if (analysis == null) null else when (tab) {
        TeamTab.SUMMARY -> analysis.threats?.foes ?: analysis.input.foes
        TeamTab.THREATS -> analysis.threats?.foes
        TeamTab.SPEED -> analysis.speed?.foes
        TeamTab.DAMAGE -> analysis.damage?.foes
        else -> null
    }
    val tournament = analysis?.input?.brain?.context?.metaTeams.orEmpty()
    val against: @Composable () -> Unit = { if (data != null && foes != null) FoesChip(data, foes, tournament, choices) }
    val againstShort: @Composable (Boolean) -> Unit = { short -> if (data != null && foes != null) FoesChip(data, foes, tournament, choices, short = short) }
    when {
        analysis != null && tab in analysis.failed -> PixelCard { NoteRow("${tab.label} can't be worked out for this team right now. Your team is saved and not affected.") }
        // Damage for another pair keeps its two rows (the new pick already shows) and waits with skeletons below them.
        (analysis == null || !analysis.has(tab)) && tab == TeamTab.SUMMARY -> SummarySkeleton()
        analysis == null || !analysis.has(tab) -> repeat(2) { SkeletonCard(lines = 3) }
        else -> when (tab) {
            TeamTab.SUMMARY -> SummaryTab(analysis, data, state, actions, nav, onEdit, onTab, choices, wide, build, onSlot, onSlots, onDetails, cheer = cheer, onCheered = onCheered) { againstShort(false) }
            TeamTab.DEFENSE -> DefenseTab(analysis.defense!!, updating, defenseAdvice(analysis.defense, analysis.input.data.typeChart), { onEdit(it, null) }, build?.let { b -> { type -> b.open(BuilderTask.FIX, BuilderProblem.Type(type)) } }, fixer, onOpenWeakness = nav.onOpenWeakness)
            TeamTab.OFFENSE -> {
                val brain = analysis.input.brain as? DefaultTeamBrain
                val slots = state.team.slots
                OffenseTab(analysis.offense!!, updating, offenseAdvice(analysis.offense, analysis.input.data.typeChart), remember(brain, slots) { { type -> brain?.let { hardMoves(it, slots, type) }.orEmpty() } }, onMove, fixHost?.invoke(null)) { onEdit(it, SheetField.MOVES) }
            }
            TeamTab.THREATS -> {
                val part = analysis.threats!!
                ThreatsTab(
                    part, updating, { againstShort(isLargeText()) }, wide = wide, onFix = build?.let { b -> { r -> b.open(BuilderTask.FIX, foeProblem(part.foes, r)) } }, host = fixHost?.let { h -> { r -> h(foeProblem(part.foes, r)) } },
                ) { damage.onConditions(Conditions(trickRoom = it.best.trickRoom)); damage.onMine(it.best.slot); damage.onFoe(it.foe); onTab(TeamTab.DAMAGE) } // the row's verdict, not older conditions
            }
            TeamTab.SPEED -> SpeedTab(analysis.speed!!, updating, speedSwitches, onSpeedSwitches, against, onFull = onSpeedLine, host = fixHost?.invoke(null),
                // The points alone, on the slot as it is now: an edit made since the answer stays.
                onOrder = { f -> actions.onReplaceTeam(state.team.copy(slots = state.team.slots.mapIndexed { i, s -> if (i == f.slot && s.speciesId == f.next.speciesId) s.copy(sp = f.next.sp) else s })) },
            ) { onEdit(it, null) }
            TeamTab.DAMAGE -> DamageTab(analysis.damage!!, updating, data, nav, damage, { againstShort(true) }, onOpenFoeSet, pair, advice = damageAdvice(analysis.damage, analysis.threats))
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
