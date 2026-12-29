package app.pokihelp.feature.battle

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.theirBuildsLine
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.meta.tourFoe
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.reasonTone
import app.pokihelp.feature.teams.clipboardText
import app.pokihelp.feature.teams.page.FoldRow
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.PANE_MIN_WIDTH
import app.pokihelp.ui.mayShowPageBeside
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Gates the bring-4 planner and meta check (H13). SP5 sets it to true in its last commit. */
const val BATTLE_READY = true

/** H13, route PLANNER; the editor's "Battle plan" card. [foe]: a Meta library team's key ([foeKey]), loaded as their team. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun PlannerScreen(data: GameData, teamId: String?, metaIndex: Int?, foe: String? = null) {
    val container = LocalAppContainer.current
    // No data version in the key: a data update must not drop their team ([PlannerViewModel.onData]).
    val vm: PlannerViewModel = viewModel(
        key = "planner-$teamId-$metaIndex-$foe",
        factory = viewModelFactory {
            initializer {
                val game = MutableStateFlow(data)
                PlannerViewModel(
                    game, savedTeams(container.teams.teams, container.teamSaver.pending), game.flatMapLatest { container.brainHub.brains(it, teamId) }, teamId, metaIndex,
                    // After process death the file may still be loading: wait a little for it, never forever.
                    loadFoe = { foe?.let { key -> tourFoe(withTimeoutOrNull(10_000) { container.meta.tournaments.filterNotNull().first() }, key) } },
                    saved = createSavedStateHandle(),
                )
            }
        },
    )
    LaunchedEffect(vm, data) { vm.onData(data) }
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    // Item 31: "Clear" offers Undo; this route has no snackbar of its own in the shell, so it hosts one.
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        if (s == null) SkeletonPage(Modifier.padding(screenPadding())) else PlannerContent(data, s, vm, remember(data) { vm.roster }, onCleared = { before ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Their team cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                    vm.onRestoreOpponents(before)
                }
            }
        })
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** The tablet's left pane: teams and plan. */
private val PLAN_PANE = 480.dp
/** Six squares of 56 and the sprites beside them. */
private val GRID_PANE = 424.dp

@Composable
fun PlannerContent(
    data: GameData, state: PlannerUiState, actions: PlannerActions, roster: List<Species>, modifier: Modifier = Modifier,
    onCleared: (before: List<TeamSlot>) -> Unit = {}, // after "Clear": what their team was, for Undo
) {
    val source = LocalMetaSource.current
    HelpInTopBar(remember(source) { plannerHelp(theirBuildsLine(source)) })
    if (state.teams.isEmpty()) {
        EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.", Modifier.padding(screenPadding()))
        return
    }
    val plan = state.plan
    val mine = remember(state.team) { sixSlots(state.team?.slots.orEmpty()) }
    val foes = { i: Int -> state.opponentIndex.getOrNull(i)?.let(state.opponents::getOrNull) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The grid's pane needs its six squares at full size; what is left, up to 480dp, is the plan's.
        val left = minOf(PLAN_PANE, maxWidth - GRID_PANE - Spacing.xl * 4)
        if (left >= PANE_MIN_WIDTH && mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current)) TwoPanes(data, state, actions, roster, onCleared, plan, mine, foes, left)
        else OnePane(data, state, actions, roster, onCleared, plan, mine, foes)
    }
}

@Composable
private fun TwoPanes(
    data: GameData, state: PlannerUiState, actions: PlannerActions, roster: List<Species>, onCleared: (List<TeamSlot>) -> Unit,
    plan: BringPlan?, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?, left: Dp,
) {
    Row(Modifier.fillMaxSize().padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        Column(Modifier.width(left).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
            Entry(data, state, actions, roster, onCleared)
            if (plan != null) { PlanRows(data, plan, mine, foes); OtherOptions(data, plan, mine, foes, line = false) }
        }
        PixelVerticalDivider(Modifier.fillMaxHeight())
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
            if (plan != null) {
                SectionLabel(MATCHUP_GRID_TITLE, Modifier.padding(top = Spacing.xs))
                Grid(data, plan, mine, foes, state.team?.id, wide = true)
                Spacer(Modifier.height(Spacing.md))
                PixelDivider()
                Notes(data, plan, mine, foes, state.notes, startOpen = true)
            }
        }
    }
}

@Composable
private fun OnePane(
    data: GameData, state: PlannerUiState, actions: PlannerActions, roster: List<Species>, onCleared: (List<TeamSlot>) -> Unit,
    plan: BringPlan?, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
        Entry(data, state, actions, roster, onCleared)
        var grid by rememberSaveable { mutableStateOf(false) } // stays open while another team's plan is made
        if (plan == null) return@Column
        PlanRows(data, plan, mine, foes)
        OtherOptions(data, plan, mine, foes)
        if (plan.board != null) {
            FoldRow(MATCHUP_GRID_TITLE, grid, { grid = !grid })
            if (grid) { Grid(data, plan, mine, foes, state.team?.id, wide = false); Spacer(Modifier.height(Spacing.lg)) }
            PixelDivider()
        }
        Notes(data, plan, mine, foes, state.notes, startOpen = false)
        PixelDivider()
    }
}

/** Your team, their six slots and the two ways to fill them; then what is missing for a plan, if anything. */
@Composable
private fun Entry(data: GameData, state: PlannerUiState, actions: PlannerActions, roster: List<Species>, onCleared: (List<TeamSlot>) -> Unit) {
    var picking by rememberSaveable { mutableIntStateOf(-1) }
    var loading by rememberSaveable { mutableStateOf(false) }
    var noTeam by remember { mutableStateOf(false) } // "The clipboard has no team": until the next tap
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); noTeam = false } },
    ) {
        TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(
                "Their team", Modifier.weight(1f).padding(top = 4.dp),
                trailing = if (state.opponents.any { it.speciesId != null }) {
                    { TextLink("Clear", { val before = state.opponents; actions.onClearAll(); onCleared(before) }, spoken = "Clear their team") }
                } else null,
            )
        }
        OpponentTiles(data, state.opponents, onPick = { picking = it }, onClear = actions::onClearOpponent)
        Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val large = isLargeText()
            PixelButton(
                "Paste their team", {
                    scope.launch {
                        val slots = theirTeamFromText(clipboardText(clipboard, context), data)
                        if (slots.isEmpty()) noTeam = true else actions.onPaste(slots)
                    }
                },
                Modifier.weight(if (large) 1.5f else 1.35f), style = PixelButtonStyle.Secondary, icon = if (large) null else PixelIcons.copy, shorter = listOf("Paste"), tight = true, pad = Spacing.sm,
            )
            PixelButton("Meta team", { loading = true }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = state.metaTeams.isNotEmpty() || state.foeName != null, opensList = true, pad = Spacing.sm)
        }
        if (noTeam) Row(
            Modifier.fillMaxWidth().padding(top = Spacing.xs).heightIn(min = 40.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusMark(StatusTone.WARN, tight = true)
            Text(PASTE_NOTHING, style = MaterialTheme.pokiType.body)
        }
        if (state.planning) SkeletonRows(Modifier.padding(top = Spacing.lg), count = 4)
        state.message?.let { m ->
            if (m == PICK_THEIRS) {
                if (!noTeam) Text(m, Modifier.fillMaxWidth().padding(top = Spacing.lg), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            } else ReasonLine(Reason("planner:message", m), Modifier.padding(top = Spacing.lg))
        }
    }
    val sample = LocalMetaSource.current.isSample
    if (loading) ActionSheet(
        "Load a meta team",
        // The tournament team the page was opened with is no meta team of the list: it stands first, as the one in use.
        listOfNotNull(state.foeName?.takeIf { state.loadedSample < 0 }?.let { choiceAction(it, true) {} }) +
            state.metaTeams.indices.map { i -> choiceAction(state.metaTeams[i].name + if (sample) " · Sample" else "", state.loadedSample == i) { actions.onLoadSample(i) } },
    ) { loading = false }
    if (picking >= 0) {
        val choices = remember(roster, state.opponents, picking) { opponentChoices(data, roster, state.opponents, picking) }
        SpeciesPickerSheet(choices, { actions.onOpponent(picking, it); picking = -1 }, { picking = -1 })
    }
}

/** Their six slots in one row of 48dp tiles; two rows of three where six would be smaller than that. */
@Composable
private fun OpponentTiles(data: GameData, opponents: List<TeamSlot>, onPick: (Int) -> Unit, onClear: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val oneRow = (maxWidth - Spacing.sm * 5) / 6 >= TILE
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        opponents.withIndex().chunked(if (oneRow) 6 else 3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { row.forEach { (i, slot) -> OpponentTile(data, i, slot, { onPick(i) }, { onClear(i) }) } }
        }
    }
}

private val TILE = Sprites.party

/** One of their slots: a tap fills or changes it, a long press clears it. */
@Composable
private fun OpponentTile(data: GameData, index: Int, slot: TeamSlot, onPick: () -> Unit, onClear: () -> Unit) {
    val sp = slot.speciesId?.let(data.speciesById::get)
    Box(
        Modifier.size(TILE)
            .combinedClickable(
                remember { MutableInteractionSource() }, null, role = Role.Button,
                onClickLabel = if (sp == null) "Choose" else "Change",
                onLongClickLabel = if (sp == null) null else "Clear",
                onLongClick = if (sp == null) null else onClear,
                onClick = onPick,
            )
            .semantics { contentDescription = "Their slot ${index + 1}, ${if (sp == null) "empty, choose" else nameOf(data, slot)}" },
    ) {
        if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), TILE, contentDescription = null, peekable = false, tapRetries = false)
        else EmptySlot(TILE)
    }
}

/** The Battle plan's "?": how their team comes in, where their builds come from, how the plan and the grid read. */
internal fun plannerHelp(builds: String): HelpTopic = HelpTopic(
    "Battle plan",
    listOf(
        "Add their six: paste their team, pick them one by one, or load a meta team. $builds", "The plan says which of yours to bring, who leads and why. Tap a row for all its reasons.", MATCHUP_GRID_HELP,
    ),
)

/** What a row of the plan opens: a title over whole reasons. */
private class Why(val title: String, val parts: List<Pair<String?, List<Reason>>>)

/** Bring 4, the lead, the back, who stays home and their likely leads: one short reason each, a tap for all of them. */
@Composable
private fun PlanRows(data: GameData, plan: BringPlan, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?) {
    val view = remember(data, plan, mine) { planView(data, plan, mine) }
    val foeName = { i: Int -> foes(i)?.let { nameOf(data, it) } }
    var why by remember(plan) { mutableStateOf<Why?>(null) }
    fun slotsOf(lines: List<MemberLine>) = lines.map { nameOf(data, mine[it.slot]) to it.reasons }
    SectionLabel("Bring ${view.bring.size}", Modifier.padding(top = Spacing.md))
    view.bring.forEach { m ->
        val name = nameOf(data, mine[m.slot])
        val short = remember(plan, m.slot, foes(0)) { bringShort(data, plan, m.slot, mine, foeName) }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "All reasons") { why = Why(name, listOf(null to m.reasons)) }.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Mon(data, mine[m.slot])
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                Text(name, Modifier.realName(name), style = MaterialTheme.pokiType.cardTitle)
                Text(short, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelDivider()
    }
    Column(Modifier.padding(vertical = Spacing.xs)) {
        SpriteReason(data, "Lead with", view.lead.map(mine::get), leadShort(plan).orEmpty()) { why = Why("Lead with", listOf(null to view.leadReasons)) }
        if (view.back.isNotEmpty()) SpriteReason(data, "In the back", view.back.map(mine::get), backShort(plan).orEmpty(), if (view.backReasons.isEmpty()) null else ({ why = Why("In the back", listOf(null to view.backReasons)) }))
        if (view.leave.isNotEmpty()) SpriteReason(data, "Leave at home", view.leave.map { mine[it.slot] }, remember(plan) { homeShort(plan, view.leave.map { it.slot }, foeName) }) { why = Why("Leave at home", slotsOf(view.leave)) }
    }
    PixelDivider()
    if (plan.foeLead.isNotEmpty()) {
        Column(Modifier.padding(vertical = Spacing.xs)) { SpriteReason(data, "Likely leads", plan.foeLead.mapNotNull(foes), foeLeadShort(plan), null) }
        PixelDivider()
    }
    why?.let { w ->
        PixelBottomSheet({ why = null }, title = w.title) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                w.parts.forEach { (who, reasons) ->
                    if (who != null) Text(who, Modifier.realName(who), style = MaterialTheme.pokiType.cardTitle)
                    ReasonList(reasons)
                }
            }
        }
    }
}

@Composable
private fun Mon(data: GameData, slot: TeamSlot, size: Dp = Sprites.inline, spoken: Boolean = false) {
    val sp = slot.speciesId?.let(data.speciesById::get) ?: return
    SpriteSlot(sp.spriteId, sp.types.first(), size, shiny = slot.shiny, contentDescription = if (spoken) nameOf(data, slot) else null)
}

/** "Lead with", its sprites and one reason; with [onWhy] the row opens the whole reason. */
@Composable
private fun SpriteReason(data: GameData, label: String, slots: List<TeamSlot>, reason: String, onWhy: (() -> Unit)?) {
    val large = isLargeText()
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (onWhy == null) 44.dp else 48.dp)
            .then(if (onWhy == null) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = "Whole reason", onClick = onWhy)).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(if (large) 76.dp else 92.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { slots.forEach { Mon(data, it, spoken = true) } }
        Text(reason, Modifier.weight(1f), style = MaterialTheme.pokiType.caption)
    }
}

/** The two next-best ways to pick four, closed at first (spec 9.2): the four, who leads, and what they are worth to the planner. */
@Composable
private fun OtherOptions(data: GameData, plan: BringPlan, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?, line: Boolean = true) {
    if (plan.alternatives.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    FoldRow("Other options", open, { open = !open })
    if (open) plan.alternatives.forEach { alt ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) { contentDescription = "${bringLine(data, alt, mine)}. ${leadBackLines(data, alt, mine).first}. Value ${"%.1f".format(alt.value)}" },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { (alt.lead + alt.back).map(mine::get).forEach { Mon(data, it) } }
            Text(leadShort(alt).orEmpty(), Modifier.weight(1f), style = MaterialTheme.pokiType.caption)
            Text("Value ${"%.1f".format(alt.value)}", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (line) PixelDivider()
}

/** The matchup grid with its Trick Room switch; it starts under Trick Room when the bring is built for it. */
@Composable
private fun Grid(data: GameData, plan: BringPlan, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?, teamId: String?, wide: Boolean) {
    var trickRoom by rememberSaveable(teamId, plan.trickRoom) { mutableStateOf(plan.trickRoom) }
    val grid = remember(plan, trickRoom) { matchupGrid(plan.board, trickRoom) } ?: return
    val changed = remember(plan) { matchupGrid(plan.board, false)?.let { a -> matchupGrid(plan.board, true)?.let { b -> changedSquares(a, b) } }.orEmpty() }
    MatchupGridBlock(data, grid, mine, grid.cols.map(foes), plan.bring.toSet(), trickRoom, { trickRoom = !trickRoom }, wide = wide, changed = changed)
}

/** The battle notes, and under them who answers each of theirs. */
@Composable
private fun ColumnScope.Notes(data: GameData, plan: BringPlan, mine: List<TeamSlot>, foes: (Int) -> TeamSlot?, notes: List<Reason>, startOpen: Boolean) {
    val view = remember(data, plan, mine) { planView(data, plan, mine) }
    val all = notes + view.otherReasons
    if (all.isEmpty() && plan.answers.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(startOpen) }
    FoldRow("Battle notes", open, { open = !open }, trailing = if (open || all.isEmpty()) null else ({ Text("${all.size}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }))
    if (!open) return
    all.forEach { n ->
        Row(Modifier.fillMaxWidth().heightIn(min = 20.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Box(Modifier.width(12.dp).padding(top = 4.dp), contentAlignment = Alignment.TopStart) { NoteMark(n) }
            Text(n.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        }
    }
    Spacer(Modifier.height(Spacing.sm))
    if (plan.answers.isEmpty()) return
    var answers by rememberSaveable { mutableStateOf(false) }
    PixelDivider()
    FoldRow("Answers to their team", answers, { answers = !answers })
    if (answers) plan.answers.forEach { a ->
        val foe = foes(a.opponent) ?: return@forEach
        val tag = answerTag(data, a, mine)
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Mon(data, foe)
            val name = nameOf(data, foe)
            Text(name, Modifier.weight(1f).realName(name), style = MaterialTheme.pokiType.cardTitle)
            StatusBadge(tag.text, tag.tone)
        }
    }
}

@Composable
private fun NoteMark(n: Reason) {
    val tone = reasonTone(n.tone)
    if (n.tone != Tone.INFO) StatusMark(tone, size = 10.dp)
}
