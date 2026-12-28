package app.pokihelp.feature.battle

import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.data.meta.theirBuildsLine
import app.pokihelp.core.data.meta.LocalMetaSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import app.pokihelp.feature.teams.clipboardText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.meta.tourFoe
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Gates the bring-4 planner and meta check (H13). SP5 sets it to true in its last commit. */
const val BATTLE_READY = true

/** H13, route PLANNER; the editor's "Battle plan" card. [foe]: a Meta library team's key ([foeKey]), loaded as their team. */
@Composable
fun PlannerScreen(data: GameData, teamId: String?, metaIndex: Int?, foe: String? = null) {
    val container = LocalAppContainer.current
    val vm: PlannerViewModel = viewModel(
        key = "planner-$teamId-$metaIndex-$foe-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                PlannerViewModel(
                    data, savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(data, teamId), teamId, metaIndex,
                    // After process death the file may still be loading: wait a little for it, never forever.
                    loadFoe = { foe?.let { key -> tourFoe(withTimeoutOrNull(10_000) { container.meta.tournaments.filterNotNull().first() }, key) } },
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    // Item 31: "Clear" offers Undo; this route has no snackbar of its own in the shell, so it hosts one.
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        if (s == null) SkeletonPage(Modifier.padding(screenPadding())) else PlannerContent(data, s, vm, vm.roster, onCleared = { before ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Their team cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                    vm.onRestoreOpponents(before)
                }
            }
        }, onPasteFailed = {
            scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(PASTE_NOTHING) }
        })
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerContent(
    data: GameData, state: PlannerUiState, actions: PlannerActions, roster: List<Species>, modifier: Modifier = Modifier,
    onCleared: (before: List<TeamSlot>) -> Unit = {}, // after "Clear": what their team was, for Undo
    onPasteFailed: () -> Unit = {}, // "Paste their team" found no Pokémon in the copied text
) {
    var picking by rememberSaveable { mutableIntStateOf(-1) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val pasteScope = rememberCoroutineScope()
    var loading by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.")
            return@Column
        }
        TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
        SectionCard(
            "Their team",
            trailing = if (state.opponents.any { it.speciesId != null }) {
                { PixelButton("Clear", { val before = state.opponents; actions.onClearAll(); onCleared(before) }, style = PixelButtonStyle.Secondary, spokenText = "Clear their team") }
            } else null,
        ) {
            OpponentTiles(data, state.opponents, onPick = { picking = it }, onClear = actions::onClearOpponent)
            // Wave 2: their six from team preview, a Showdown paste or a team code, in one tap.
            PixelButton(
                "Paste their team", {
                    pasteScope.launch {
                        val slots = theirTeamFromText(clipboardText(clipboard, context), data)
                        if (slots.isEmpty()) onPasteFailed() else actions.onPaste(slots)
                    }
                },
                Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, shorter = listOf("Paste"),
            )
        }
        // The meta team and where its builds come from sit under the card, not in it (frame 115).
        val source = LocalMetaSource.current
        fun metaName(i: Int) = state.metaTeams[i].name + if (source.isSample) " · Sample" else ""
        if (state.metaTeams.isNotEmpty()) SelectRow("Meta team", state.loadedSample?.takeIf { it in state.metaTeams.indices }?.let(::metaName) ?: state.foeName ?: "Load one", { loading = true })
        if (loading) ActionSheet("Load a meta team", state.metaTeams.indices.map { i ->
            choiceAction(metaName(i), state.loadedSample == i) { actions.onLoadSample(i) }
        }) { loading = false }
        // Wave 3 item 6: where their builds come from is behind the top bar's "?", not a paragraph on the page.
        HelpInTopBar(remember(source) { plannerHelp(theirBuildsLine(source)) })
        if (state.message == PICK_THEIRS) EmptyState(BittoPose.Thinking, PICK_THEIRS, body = null)
        else state.message?.let { ReasonLine(Reason("planner:message", it)) }
        val plan = state.plan
        val team = state.team
        if (plan != null && team != null) {
            val mine = sixSlots(team.slots)
            val view = remember(plan, mine) { planView(data, plan, mine) }
            BringCard(data, view, mine)
            if (state.notes.isNotEmpty()) SectionCard("Battle notes") { ReasonList(state.notes, max = state.notes.size) }
            AnswersCard(data, plan, mine, state)
            // One of yours against one of theirs, square by square; hidden while there is no foe team. Under Trick Room when
            // the bring is built for it (a setter and slow partners), until the chip says otherwise.
            var trickRoom by rememberSaveable(team.id, plan.trickRoom) { mutableStateOf(plan.trickRoom) }
            val grid = remember(plan, trickRoom) { matchupGrid(plan.board, trickRoom) }
            if (grid != null) {
                val foes = grid.cols.map { j -> state.opponentIndex.getOrNull(j)?.let(state.opponents::getOrNull) }
                MatchupGridCard(data, grid, mine, foes, plan.bring.toSet(), trickRoom, onTrickRoom = { trickRoom = !trickRoom })
            }
            if (plan.alternatives.isNotEmpty()) OtherOptions(data, plan.alternatives, mine)
        }
    }
    if (picking >= 0) {
        val choices = remember(roster, state.opponents, picking) { opponentChoices(data, roster, state.opponents, picking) }
        SpeciesPickerSheet(choices, { actions.onOpponent(picking, it); picking = -1 }, { picking = -1 })
    }
}

private val TILE = 56.dp
/** The smallest one-row tile: room for the 40dp sprite plus the tile's edge (a 360dp phone gives 45dp, so its six share one row). */
private val TILE_MIN_ONE_ROW = 44.dp
/** A tile's height: the 48dp target. */
private val TILE_HEIGHT = 48.dp
private val TILE_GAP = 6.dp

/**
 * Six tiles: one row when each still gets 44dp or more (a 360dp phone gives 45dp), else two rows of three tiles that
 * fill the card (320dp phones). Tap chooses; long-press clears.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpponentTiles(data: GameData, opponents: List<TeamSlot>, onPick: (Int) -> Unit, onClear: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val oneRow = ((maxWidth - TILE_GAP * 5) / 6).coerceAtMost(TILE)
        val (perRow, tile) = if (oneRow >= TILE_MIN_ONE_ROW) 6 to oneRow else 3 to (maxWidth - TILE_GAP * 2) / 3
        FlowRow(horizontalArrangement = if (perRow == 6) Arrangement.SpaceBetween else Arrangement.spacedBy(TILE_GAP), verticalArrangement = Arrangement.spacedBy(Rhythm.item), maxItemsInEachRow = perRow) {
            opponents.forEachIndexed { i, slot -> OpponentTile(data, i, slot, tile, { onPick(i) }, { onClear(i) }) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OpponentTile(data: GameData, index: Int, slot: TeamSlot, width: Dp, onPick: () -> Unit, onClear: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sp = slot.speciesId?.let(data.speciesById::get)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PixelSurface(
        Modifier.width(width).heightIn(min = TILE_HEIGHT)
            .combinedClickable(
                interaction, null, role = Role.Button,
                onClickLabel = if (sp == null) "Choose" else "Change",
                onLongClickLabel = if (sp == null) null else "Clear",
                onLongClick = if (sp == null) null else onClear,
                onClick = onPick,
            )
            .semantics { contentDescription = "Their slot ${index + 1}, ${sp?.let(::displayName) ?: "empty, choose"}" },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface, shadow = 2.dp, pressed = pressed,
    ) {
        if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), Sprites.row, Modifier.align(Alignment.Center), contentDescription = null, peekable = false)
        else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = Dense.glyphButton)
    }
}

/** The Battle plan's "?" in the top bar: where their builds come from (it was a line under the meta team) and how the plan reads. */
internal fun plannerHelp(builds: String): HelpTopic = HelpTopic(
    "Battle plan",
    listOf("Add their six: paste their team, pick them one by one, or load a meta team.", builds, "The plan says which of yours to bring, who leads and why."),
)

@Composable
private fun SubHeading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)

@Composable
private fun MemberRow(data: GameData, slot: TeamSlot, reasons: List<Reason>) {
    val sp = slot.speciesId?.let(data.speciesById::get) ?: return
    Row(Modifier.fillMaxWidth().heightIn(min = Dense.rowMin), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(sp.spriteId, sp.types.first(), Dense.listSprite, shiny = slot.shiny, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(breakAfterHyphen(displayName(sp)), Modifier.realName(displayName(sp)), style = MaterialTheme.pokiType.cardTitle)
            ReasonList(reasons, max = 2)
        }
    }
}

private fun names(data: GameData, mine: List<TeamSlot>, slots: List<Int>) = slots.mapNotNull(mine::getOrNull).joinToString(" and ") { nameOf(data, it) }

@Composable
private fun BringCard(data: GameData, view: PlanView, mine: List<TeamSlot>) {
    SectionCard("Bring ${view.bring.size}") {
        // The 48dp rows sit 4dp apart, not the card's 8dp: the sprites already space them (owner rule, 2026-12-26).
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { view.bring.forEach { MemberRow(data, mine[it.slot], it.reasons) } }
        ReasonList(view.otherReasons, max = 3)
        SubHeading("Lead with")
        Text(names(data, mine, view.lead), style = MaterialTheme.pokiType.body)
        ReasonList(view.leadReasons, max = 2)
        if (view.back.isNotEmpty()) {
            SubHeading("In the back")
            Text(names(data, mine, view.back), style = MaterialTheme.pokiType.body)
            ReasonList(view.backReasons, max = 1)
        }
        if (view.leave.isNotEmpty()) {
            SubHeading("Leave at home")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { view.leave.forEach { MemberRow(data, mine[it.slot], it.reasons) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswersCard(data: GameData, plan: BringPlan, mine: List<TeamSlot>, state: PlannerUiState) {
    if (plan.answers.isEmpty()) return
    SectionCard("Matchups") {
      Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { // 48dp sprite rows 4dp apart, not the card's 8dp
        plan.answers.forEach { a ->
            val opp = state.opponentIndex.getOrNull(a.opponent)?.let(state.opponents::getOrNull)
            val sp = opp?.speciesId?.let(data.speciesById::get) ?: return@forEach
            val tag = answerTag(data, a, mine)
            val icon = when (tag.tone) { StatusTone.GOOD -> PixelIcons.check; StatusTone.WARN -> PixelIcons.compare; else -> PixelIcons.cross }
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                SpriteSlot(sp.spriteId, sp.types.first(), Dense.listSprite, contentDescription = null)
                FlowRow(
                    Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(breakAfterHyphen(displayName(sp)), Modifier.realName(displayName(sp)), style = MaterialTheme.pokiType.cardTitle)
                    StatusBadge(tag.text, icon, tag.tone)
                }
            }
        }
      }
    }
}

/** The two next-best bring sets, collapsed at first (spec 9.2). */
@Composable
private fun OtherOptions(data: GameData, alternatives: List<BringPlan>, mine: List<TeamSlot>) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard("Other options") {
        PixelButton(
            if (open) "Hide" else "Show", { open = !open }, Modifier.fillMaxWidth(), spokenText = if (open) "Hide other options" else "Show other options",
            style = PixelButtonStyle.Secondary, icon = if (open) PixelIcons.chevronUp else PixelIcons.chevronDown,
        )
        if (open) alternatives.forEach { alt ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(bringLine(data, alt, mine), style = MaterialTheme.pokiType.body)
                Text("Value ${"%.1f".format(alt.value)}", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
