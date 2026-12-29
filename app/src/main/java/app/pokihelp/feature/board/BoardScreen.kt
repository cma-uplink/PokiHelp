package app.pokihelp.feature.board

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ActionsInTopBar
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.HpMeter
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.NumberBox
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.RollBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StepperLook
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TurnOrderLine
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.FIELD_WIDE_ABILITIES
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.mostUsedFor
import app.pokihelp.feature.teams.page.Foe
import app.pokihelp.feature.teams.page.FoeSetPage
import app.pokihelp.feature.teams.page.FoldRow
import app.pokihelp.feature.teams.page.LocalSlotShiny
import app.pokihelp.feature.teams.page.SpeedLineChart
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.PANE_MIN_WIDTH
import app.pokihelp.ui.mayShowPageBeside
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Board's "?" (spec 14). */
val BOARD_HELP = HelpTopic(
    "Board",
    listOf(
        "Set the field and see who moves first and what each move does. No guessing of plays.",
        "Tap a Pokémon to change it, its HP, stages or status. Tap a move to see its damage on each target.",
        "Turn order: priority moves first, then Speed. Trick Room puts the slower first within each priority. Tap it to pick each one's move.",
        "Intimidate lowers the Attack of both Pokémon across from it. Turn it off under Field. Pokémon you choose stay until you clear the board; the rest follow your first team and the most used.",
    ),
    "Earthquake hits both foes and your ally: each takes ×0.75.",
)

/** Route BOARD (spec 14): two of yours against two foes, the field, each move's damage and the turn order. */
@Composable
fun BoardScreen(data: GameData, onOpenCalc: (CalcInputs) -> Unit = {}) {
    val vm: BoardViewModel = viewModel()
    val container = LocalAppContainer.current
    val teams by remember(container) { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(null)
    val usage = rememberBestUsage(data, doubles = true, fetch = true)
    val source = usage?.let(::bestShortSource).orEmpty()
    val saver = container.boardSaver
    // The board left last time: the writer's newest copy first (it may not be on disk yet), else the saved one.
    LaunchedEffect(vm) {
        if (!vm.restored) vm.restore(data, saver.pending ?: container.preferences.lastBoard.catch { emit(null) }.firstOrNull())
    }
    // A data update keeps the board and drops only what the data no longer has.
    LaunchedEffect(vm.restored, data) { if (vm.restored) vm.onData(data) }
    LaunchedEffect(vm.restored, data, teams, usage?.format, source) { if (vm.restored) teams?.let { vm.fill(data, it, usage?.format, source) } }
    // Every change is kept: the writer runs on the app scope, so leaving the screen right after a change loses nothing.
    LaunchedEffect(vm) { snapshotFlow { if (vm.restored) vm.saved() else null }.filterNotNull().distinctUntilChanged().collect(saver::save) }
    // Counted off the main thread; the last numbers stand until the next ones are there.
    val numbers by produceState<BoardNumbers?>(null, data, vm.mons, vm.field) {
        val (mons, field) = vm.mons to vm.field
        value = withContext(Dispatchers.Default) { boardNumbers(data, mons, field) { ensureActive() } }
    }
    // "Clear" offers Undo; this route has no message bar of its own in the shell, so it hosts one (as Battle plan does).
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        if (!vm.restored || teams == null) SkeletonPage(Modifier.padding(screenPadding()))
        else BoardContent(
            data, vm.mons, vm.field, numbers, teams.orEmpty(), usage,
            onField = vm::changeField, onPut = { spot, mon -> vm.put(data, spot, mon) }, onEdit = vm::edit, onMove = vm::pickMove,
            onTeam = { vm.useTeam(data, it) }, onOpenCalc = onOpenCalc,
            onClear = {
                val cleared = vm.clear(data, teams.orEmpty(), usage?.format, source)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    if (snackbar.showSnackbar("Board cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.undoClear(data, cleared)
                    }
                }
            },
        )
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** The board's own column on a tablet; the Pokémon at hand takes the rest. */
private val BOARD_PANE = 792.dp

/** From here on the two cards of a side stand beside each other. */
private val TWO_CARDS = 600.dp

/** What is open over the board: a Pokémon's sheet, one of its moves, its set, the picker, the turn order or the teams. */
private enum class BoardSheet { MON, MOVE, SET, PICK, ORDER, TEAM }

@Composable
internal fun BoardContent(
    data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, numbers: BoardNumbers?, teams: List<Team>, usage: BestUsage?,
    onField: (BoardField) -> Unit, onPut: (Spot, BoardMon?) -> Unit, onEdit: (Spot, (BoardMon) -> BoardMon) -> Unit, onMove: (Spot, String) -> Unit,
    onClear: () -> Unit, modifier: Modifier = Modifier, onTeam: (List<BoardMon>) -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {},
) {
    HelpInTopBar(BOARD_HELP)
    if (mons.isNotEmpty() || field != BoardField()) ActionsInTopBar {
        PixelButton("Clear", onClear, Modifier.padding(end = Spacing.md), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Clear board")
    }
    var sheet by rememberSaveable { mutableStateOf<BoardSheet?>(null) }
    var at by rememberSaveable { mutableStateOf(Spot.YOU_1) }
    var moveId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = { spot: Spot, s: BoardSheet -> at = spot; sheet = s }
    val chosen = if (sheet == BoardSheet.MOVE) at to moveId else null
    val cards: @Composable (Boolean, Boolean) -> Unit = { mine, wide ->
        SideCards(data, mons, field, numbers, mine, wide, chosen, onOpen = { spot -> open(spot, if (spot in mons) BoardSheet.MON else BoardSheet.PICK) }) { spot, id -> moveId = id; open(spot, BoardSheet.MOVE) }
    }
    val order: @Composable () -> Unit = { OrderBand(data, mons, numbers?.order) { sheet = BoardSheet.ORDER } }
    val source: @Composable () -> Unit = {
        if (usage?.format != null && mons.values.any { it.source.startsWith(MOST_USED) }) BestSourceLine(usage, Modifier.padding(top = Spacing.md))
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val beside = maxWidth >= BOARD_PANE + PANE_MIN_WIDTH && mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current)
        val wide = maxWidth >= TWO_CARDS
        Row {
            Column(Modifier.then(if (beside) Modifier.width(BOARD_PANE) else Modifier.weight(1f)).height(this@BoxWithConstraints.maxHeight).verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
                val side = Modifier.padding(horizontal = if (beside) Spacing.xl else screenPadding())
                Column(side) { cards(false, wide) }
                Column(if (wide) Modifier.padding(vertical = Spacing.md) else Modifier) { order() }
                Column(side) {
                    cards(true, wide)
                    if (teams.isNotEmpty() && Spot.entries.none { it.mine && it in mons }) {
                        PixelButton("Use a team", { sheet = BoardSheet.TEAM }, Modifier.fillMaxWidth().padding(top = Spacing.md), style = PixelButtonStyle.Secondary)
                    }
                    if (mons.isNotEmpty() || field != BoardField()) {
                        if (wide) PixelDivider(Modifier.padding(top = Spacing.sm))
                        FieldFold(field, onField, startOpen = beside)
                    }
                    source()
                }
            }
            if (beside) {
                PixelVerticalDivider(Modifier.height(this@BoxWithConstraints.maxHeight))
                val spot = at.takeIf { it in mons } ?: mons.keys.minByOrNull { if (it.mine) it.ordinal else it.ordinal + Spot.entries.size }
                Column(Modifier.weight(1f).height(this@BoxWithConstraints.maxHeight).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl).padding(bottom = Spacing.lg)) {
                    if (spot != null) {
                        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { Text(nameAt(data, mons, spot), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title) }
                        MonEditor(data, mons, field, spot, { onEdit(spot, it) }, { open(spot, BoardSheet.SET) }, { open(spot, BoardSheet.PICK) }) { onPut(spot, null) }
                    }
                }
            }
        }
        val close = { sheet = null }
        when (sheet) {
            // Beside the board the Pokémon is in its pane: nothing is left open to pop up when the window turns narrow.
            BoardSheet.MON -> {
                if (beside || at !in mons) sheet = null
                else PixelBottomSheet(close, title = nameAt(data, mons, at)) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
                        MonEditor(data, mons, field, at, { onEdit(at, it) }, { sheet = BoardSheet.SET }, { sheet = BoardSheet.PICK }) { sheet = null; onPut(at, null) }
                    }
                }
            }
            BoardSheet.MOVE -> {
                val move = moveId?.let(data.movesById::get)
                if (move == null || at !in mons) sheet = null
                else MoveSheet(data, mons, field, at, move, numbers?.hits(at, move.id), remember(data, mons, field, at, move) { runCatching { boardCalcInputs(data, mons, field, at, move.id) }.getOrNull() }, { sheet = null; onOpenCalc(it) }, close)
            }
            BoardSheet.SET -> mons[at]?.let { mon -> SetPage(data, mon, usage, { change -> onEdit(at, change) }, close) } ?: close()
            BoardSheet.PICK -> PickSheet(data, mons, teams, usage, at, onPut, close)
            BoardSheet.ORDER -> OrderSheet(data, mons, field, numbers?.order, onMove, onOpen = { spot -> open(spot, BoardSheet.MON) }, close)
            BoardSheet.TEAM -> {
                // A team stands here with two that can battle; its first two come in.
                val leads = remember(data, teams) { teams.map { t -> t to boardTeamPicks(data, listOf(t)).map { it.second }.take(2) }.filter { it.second.isNotEmpty() } }
                ActionSheet("Choose a team", leads.map { (t, lead) -> choiceAction(teamLabel(t.name), false, detail = lead.joinToString(", ") { displayName(data, it.side.speciesId) }) { onTeam(lead) } }, close)
            }
            null -> {}
        }
    }
}

private const val MOST_USED = "Most used set"

@Composable
private fun PickSheet(data: GameData, mons: Map<Spot, BoardMon>, teams: List<Team>, usage: BestUsage?, spot: Spot, onPut: (Spot, BoardMon?) -> Unit, onDismiss: () -> Unit) {
    val picks = remember(data, teams) { boardTeamPicks(data, teams) }
    SpeciesPickerSheet(
        calcRoster(data),
        onPick = { id ->
            onDismiss()
            boardMonFor(data, id, usage?.format, usage?.let(::bestShortSource).orEmpty())?.let { m ->
                // Status and HP stay on a species change, as in the calc.
                val old = mons[spot]
                onPut(spot, if (old == null) m else m.copy(side = m.side.copy(status = old.side.status, hpPercent = old.side.hpPercent)))
            }
        },
        onDismiss = onDismiss,
        fromTeams = picks.map { it.first },
        onPickTeam = { pick -> onDismiss(); picks.firstOrNull { it.first.key == pick.key }?.let { onPut(spot, it.second) } },
    )
}

/** One side: its label and its two places, under each other or, with [wide], beside each other. */
@Composable
private fun SideCards(
    data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, numbers: BoardNumbers?, mine: Boolean, wide: Boolean, chosen: Pair<Spot, String?>?, onOpen: (Spot) -> Unit, onMove: (Spot, String) -> Unit,
) {
    SectionLabel(sideName(mine), if (mine && !wide) Modifier.padding(top = if (mons.isEmpty()) Spacing.md else Spacing.xs) else Modifier)
    val spots = Spot.entries.filter { it.mine == mine }
    val card: @Composable (Spot) -> Unit = { spot ->
        val mon = mons[spot]
        if (mon == null) EmptySpot(mine) { onOpen(spot) }
        else MonCard(data, mons, field, numbers, spot, mon, chosen?.takeIf { it.first == spot }?.second, { onOpen(spot) }) { onMove(spot, it) }
    }
    if (wide) Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) { spots.forEach { Column(Modifier.weight(1f)) { card(it) } } }
    // The turn order's own band closes the foes' side.
    else spots.forEach { card(it); if (mine || it != spots.last() || mons.size < 2) PixelDivider() }
}

@Composable
private fun EmptySpot(mine: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
) {
    EmptySlot(Sprites.party)
    Text(if (mine) "Add a Pokémon" else "Add a foe", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A damage column: wide enough for "185–219%" after its square, at any text size. */
@Composable
private fun hitColumn(): Dp = 68.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)

/**
 * A Pokémon on the board: sprite, name, stages, status and HP (a tap opens it), then its moves with what each does to the two across
 * from it. The move rows are 24dp, so they share one target: the tap goes to the row under the finger, and TalkBack has each move as
 * an action.
 */
@Composable
private fun MonCard(
    data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, numbers: BoardNumbers?, spot: Spot, mon: BoardMon, chosen: String?, onOpen: () -> Unit, onMove: (String) -> Unit,
) {
    val species = data.speciesById[mon.side.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = displayName(species)
    val tags = remember(data, mons, field, spot) { runCatching { monTags(data, mons, field, spot) }.getOrDefault(emptyList()) }
    val intimidate = remember(data, mons, field, spot) { runCatching { intimidateNote(data, mons, field, spot) }.getOrNull() }
    val column = hitColumn()
    val moves = mon.moves.mapNotNull(data.movesById::get)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)) {
        // Name, HP and the heads of the damage columns open the Pokémon together: one target over 48dp.
        Column(
            Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClickLabel = "Change $name", onClick = onOpen)
                .clearAndSetSemantics { contentDescription = listOfNotNull(name, "HP ${mon.side.hpPercent}%", tags.joinToString(", ").ifEmpty { null }, intimidate).joinToString(", ") },
        ) {
            Row(Modifier.heightIn(min = 36.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = mon.side.shiny, contentDescription = null, itemId = mon.side.item, itemMegaTypes = species.types.takeIf { species.isMega }, tapRetries = false)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Two small tags fit beside the name; more take a line of their own.
                    val inLine = tags.size <= 2 && !isLargeText()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (inLine) tags.forEach { MiniTag(it, dense = true) }
                        Text("${mon.side.hpPercent}%", style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                    if (!inLine) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { tags.forEach { MiniTag(it, dense = true) } }
                    HpMeter(mon.side.hpPercent / 100f)
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                spot.foes.forEach { f ->
                    Box(Modifier.width(column), contentAlignment = Alignment.CenterEnd) {
                        mons[f]?.side?.let { s -> data.speciesById[s.speciesId]?.let { sp -> SpriteSlot(sp.spriteId, sp.types.first(), 16.dp, shiny = s.shiny, contentDescription = null, peekable = false, tapRetries = false) } }
                    }
                }
            }
        }
        if (moves.isEmpty()) Text("No moves in this set.", style = t.body, color = soft)
        val latest by rememberUpdatedState(onMove)
        val spoken = moves.joinToString(". ") { moveSpoken(data, mons, it, numbers?.hits(spot, it.id)) }
        Column(
            Modifier.fillMaxWidth()
                .pointerInput(mon.moves) { detectTapGestures { p -> mon.moves.getOrNull((p.y / size.height * mon.moves.size).toInt())?.let { latest(it) } } }
                .clearAndSetSemantics {
                    contentDescription = spoken
                    customActions = moves.map { m -> CustomAccessibilityAction("${m.name}: damage") { latest(m.id); true } }
                },
        ) {
            moves.forEach { m -> MoveRow(remember(data, mons, field, spot, m) { boardMove(data, mons, field, spot, m) }, spot.foes.map { f -> numbers?.hits(spot, m.id)?.firstOrNull { it.target == f } }, column, m.id == chosen) }
        }
    }
}

@Composable
private fun MoveRow(move: Move, hits: List<BoardHit?>, column: Dp, chosen: Boolean) {
    val pick = MaterialTheme.selection
    val ink = if (chosen) pick.content else MaterialTheme.colorScheme.onSurface
    val soft = if (chosen) pick.content else MaterialTheme.colorScheme.onSurfaceVariant
    val number = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.SemiBold)
    Row(
        // The chosen row's fill reaches 6dp past the text on both sides.
        Modifier.fillMaxWidth().heightIn(min = 24.dp).drawBehind { if (chosen) drawRect(pick.fill, Offset(-6.dp.toPx(), 0f), Size(size.width + 12.dp.toPx(), size.height)) },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeIcon(move.type, nameOnLongPress = false)
        val body = MaterialTheme.pokiType.body
        Text(
            move.name, Modifier.weight(1f), style = body, fontWeight = FontWeight.Medium, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            // Large text on a small phone: the name gets smaller before it is cut.
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = body.fontSize, stepSize = 0.5.sp),
        )
        hits.forEach { h ->
            Row(Modifier.width(column), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (h == null) Text("–", style = number, color = soft)
                else {
                    Box(Modifier.size(8.dp).background(MaterialTheme.scales.ko.getValue(koBandOf(h)).band))
                    Text(hitRange(h), style = number, color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** The four in the order they act, as one line of sprites between the sides, from the second Pokémon on; a tap opens the order in full. */
@Composable
private fun OrderBand(data: GameData, mons: Map<Spot, BoardMon>, order: List<OrderEntry>?, onOpen: () -> Unit) {
    val rows = order?.filter { it.spot in mons } ?: return
    if (rows.size < 2) return
    Box(Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClickLabel = "Show the order and pick moves", onClick = onOpen).semantics(mergeDescendants = true) {}) {
        TurnOrderLine(
            "Turn order", rows.map { e -> mons.getValue(e.spot).side.speciesId.let(data.speciesById::get).let { it?.spriteId to (it?.types?.firstOrNull() ?: "normal") } },
            "Turn order: " + rows.mapIndexed { i, e -> "${i + 1} ${orderLineText(data, mons, e)}" + (tiesText(data, mons, e)?.let { ", $it" } ?: "") }.joinToString("; "),
        )
    }
}

/** The order in full: the four on the Speed line, then who acts when, with the priority of the move picked for each and any tie. A tap picks a move. */
@Composable
private fun OrderSheet(
    data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, order: List<OrderEntry>?, onMove: (Spot, String) -> Unit, onOpen: (Spot) -> Unit, onDismiss: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<Spot?>(null) }
    PixelBottomSheet(onDismiss, title = "Turn order") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            val t = MaterialTheme.pokiType
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            if (order.isNullOrEmpty()) { Text("Can't work the order out.", style = t.body, color = soft); return@Column }
            val rows = remember(data, mons, order) { boardSpeedRows(data, mons, order) }
            CompositionLocalProvider(LocalSlotShiny provides { slot -> slot?.let { mons[spotOfSlot(it)]?.side?.shiny } == true }) {
                SpeedLineChart(rows, field.trickRoom, onEdit = { slot -> onOpen(spotOfSlot(slot)) }, summaryText = boardOrderSummary(data, mons, order))
            }
            if (order.map { it.priority }.distinct().size > 1) Text("Priority first; the line is Speed only", style = t.caption, color = soft)
            SectionLabel("Tap one to pick its move", Modifier.padding(top = Spacing.md))
            order.forEachIndexed { i, e ->
                if (i > 0) PixelDivider()
                OrderRow(data, mons, i + 1, e) { picking = e.spot }
            }
        }
    }
    picking?.let { spot ->
        val mon = mons[spot]
        if (mon == null) picking = null
        else ActionSheet(
            "${nameAt(data, mons, spot)}'s move",
            listOf(choiceAction("No move picked", mon.move == null, detail = "Speed alone places it") { mon.move?.let { onMove(spot, it) } }) +
                mon.moves.mapNotNull(data.movesById::get).map { m -> choiceAction(m.name, mon.move == m.id) { if (mon.move != m.id) onMove(spot, m.id) } },
        ) { picking = null }
    }
}

/** "1 [sprite] Incineroar · Fake Out +3 | 80"; a tie adds "Ties with Garchomp" under it. */
@Composable
private fun OrderRow(data: GameData, mons: Map<Spot, BoardMon>, n: Int, e: OrderEntry, onClick: () -> Unit) {
    val side = mons[e.spot]?.side ?: return
    val species = data.speciesById[side.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Pick its move", onClick = onClick).semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$n", Modifier.widthIn(min = 16.dp), style = t.body, color = soft)
        SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = side.shiny, contentDescription = null, tapRetries = false)
        Column(Modifier.weight(1f)) {
            Text(orderLineText(data, mons, e), style = t.body)
            tiesText(data, mons, e)?.let { Text(it, style = t.caption, color = soft) }
        }
        Text("${e.speed} Spe", style = t.body, color = soft, maxLines = 1, softWrap = false)
        PixelGlyph(Glyphs.chevronDown, tint = soft)
    }
}

/** A move into each target it can hit: the range, its bar, how it ends, and "Ally" on your own partner; then the way to the Calc. */
@Composable
private fun MoveSheet(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot, move: Move, hits: List<BoardHit>?, calc: CalcInputs?, onOpenCalc: (CalcInputs) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = move.name) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
        val t = MaterialTheme.pokiType
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Row(Modifier.heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            val used = remember(data, mons, field, spot, move) { boardMove(data, mons, field, spot, move) }
            TypeIcon(used.type)
            Text(moveLine(data, mons, spot, used, hits.orEmpty()), style = t.caption, color = soft)
        }
        when {
            move.category == "Status" -> Text("${move.name} does no damage.", Modifier.padding(top = Spacing.sm), style = t.body, color = soft)
            !calcSupports(move) -> Text("The calc can't work this move out.", Modifier.padding(top = Spacing.sm), style = t.body, color = soft)
            hits.isNullOrEmpty() -> Text("Nobody to hit: add a foe.", Modifier.padding(top = Spacing.sm), style = t.body, color = soft)
            else -> hits.forEachIndexed { i, h ->
                if (i > 0) PixelDivider()
                HitRow(data, mons, spot, h)
            }
        }
        if (calc != null) {
            PixelButton("Open in Calc", { onOpenCalc(calc) }, Modifier.fillMaxWidth().padding(top = Spacing.md), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc)
            if (losesStages(data, mons, field, spot, move)) Text("The Calc leaves out the target's stat stages", Modifier.padding(top = Spacing.xs), style = t.caption, color = soft)
        }
    }
}

@Composable
private fun HitRow(data: GameData, mons: Map<Spot, BoardMon>, from: Spot, h: BoardHit) {
    val side = mons[h.target]?.side ?: return
    val species = data.speciesById[side.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val band = koBandOf(h)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = side.shiny, contentDescription = null, tapRetries = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(displayName(species), Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (h.target == from.ally) MiniTag("Ally", dense = true)
                }
                Text(hitRange(h), style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
            RollBar((h.damage.minPercent / 100).toFloat(), (h.damage.maxPercent / 100).toFloat(), MaterialTheme.scales.ko.getValue(band).band)
        }
        KoWord(koWord(h), band, Modifier.widthIn(min = 64.dp))
    }
}

/** The Pokémon at hand, in its sheet or the tablet's pane: its set, HP, status and stages, then Change and Remove. Everything counts at once. */
@Composable
private fun MonEditor(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot, onChange: ((BoardMon) -> BoardMon) -> Unit, onSet: () -> Unit, onSwap: () -> Unit, onRemove: () -> Unit) {
    val mon = mons[spot] ?: return
    val species = data.speciesById[mon.side.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = displayName(species)
    val setHp = { n: Int -> onChange { it.copy(side = it.side.copy(hpPercent = n.coerceIn(1, 100))) } }
    var status by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.row, shiny = mon.side.shiny, contentDescription = null, itemId = mon.side.item, itemMegaTypes = species.types.takeIf { species.isMega })
        Column(Modifier.weight(1f)) {
            Text(name, style = t.cardTitle)
            Text(boardSetLine(data, mon), style = t.caption, color = soft)
        }
        PixelButton("Edit set", onSet, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Edit $name's set")
    }
    if (mon.source.isNotBlank()) Text("Set: ${mon.source}", Modifier.padding(bottom = Spacing.xs), style = t.caption, color = soft)
    PixelDivider()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Text("HP", Modifier.widthIn(min = 28.dp).clearAndSetSemantics {}, style = t.body, color = soft)
        PixelSlider(mon.side.hpPercent, setHp, 100, "HP", "${mon.side.hpPercent}%", Modifier.weight(1f))
        NumberBox(mon.side.hpPercent, 100, setHp, "HP in percent, ${mon.side.hpPercent}. Type a number", hint = "%", unit = "%")
    }
    SelectRow("Status", mon.side.status.label.takeIf { mon.side.status != Status.NONE } ?: "None", { status = true }, Modifier.padding(bottom = Spacing.xs))
    SectionLabel("Stat stages", Modifier.padding(top = Spacing.sm))
    STAGED.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            pair.forEach { s -> PixelStepper(s.short, mon.stage(s), { d -> onChange { it.withStage(s, it.stage(s) + d) } }, Modifier.weight(1f), look = StepperLook.Tight) }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    val intimidate = remember(data, mons, field, spot) { runCatching { intimidateNote(data, mons, field, spot) }.getOrNull() }
    if (intimidate != null) Text(intimidate, Modifier.padding(vertical = Spacing.xs), style = t.caption, color = soft)
    PixelDivider()
    Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Change", onSwap, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Change $name")
        PixelButton("Remove", onRemove, Modifier.weight(1f), style = PixelButtonStyle.Delete, spokenText = "Remove $name")
    }
    if (status) ActionSheet(
        "Status",
        BOARD_STATUSES.map { s -> choiceAction(if (s == Status.NONE) "None" else s.label, mon.side.status == s) { onChange { it.copy(side = it.side.copy(status = s, burned = false)) } } },
    ) { status = false }
}

/** The set of a Pokémon on the board, on the page the team's Damage tab has for a foe's set; HP, status and stages stay. */
@Composable
private fun SetPage(data: GameData, mon: BoardMon, usage: BestUsage?, onEdit: ((BoardMon) -> BoardMon) -> Unit, onDismiss: () -> Unit) {
    val species = data.speciesById[mon.side.speciesId] ?: return
    val before = remember { mon }
    val page = remember(data) { buildEditorState(Team("", "", emptyList()), data) }
    val foe = remember(mon) { Foe(species, Threat(mon.side, mon.moves, 0), false, boardSlot(data, mon), "board") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            FoeSetPage(foe, data, page, { slot -> mostUsedFor(slot, usage, null, true, data) }, { _, slot -> onEdit { withSet(data, it, slot, before) } }, onDismiss = onDismiss)
        }
    }
}

/** The statuses that change damage or Speed on the board. */
private val BOARD_STATUSES = listOf(Status.NONE, Status.BURN, Status.PARALYSIS, Status.POISON, Status.SLEEP)

/**
 * The field: a row with what is on, and under it when open one labelled line of small chips per group (owner rule, no wasted space).
 * Weather and terrain: nothing picked is none; a tap on the picked one clears it.
 */
@Composable
private fun FieldFold(field: BoardField, onField: (BoardField) -> Unit, startOpen: Boolean) {
    var open by rememberSaveable(startOpen) { mutableStateOf(startOpen) }
    // Clear leaves the Intimidate switch as it is: it is how the board works, not part of the field.
    val plain = BoardField(autoIntimidate = field.autoIntimidate)
    FoldRow("Field", open, { open = !open }) {
        if (!open) Text(boardFieldSummary(field), Modifier.widthIn(max = 200.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        else if (field != plain) TextLink("Clear", { onField(plain) }, Modifier.padding(end = Spacing.md), spoken = "Clear field")
    }
    if (!open) return
    val w = filterLabelWidth(FIELD_ROWS)
    val weathers = Weather.entries.filter { it != Weather.NONE }
    CompactFilterRow(
        FIELD_ROWS[0], weathers.map { wx -> option(enumLabel(wx), field.weather == wx, FieldIcons.of(wx)) { onField(field.copy(weather = if (field.weather == wx) Weather.NONE else wx)) } },
        labelWidth = w, single = true,
    )
    val terrains = Terrain.entries.filter { it != Terrain.NONE }
    CompactFilterRow(
        FIELD_ROWS[1], terrains.map { x -> option(enumLabel(x), field.terrain == x, FieldIcons.of(x)) { onField(field.copy(terrain = if (field.terrain == x) Terrain.NONE else x)) } },
        labelWidth = w, single = true,
    )
    listOf(true, false).forEach { mine ->
        fun set(yours: BoardField, theirs: BoardField) = onField(if (mine) yours else theirs)
        CompactFilterRow(
            FIELD_ROWS[if (mine) 2 else 3],
            listOf(
                option("Tailwind", field.tailwind(mine), FieldIcons.tailwind) { set(field.copy(myTailwind = !field.myTailwind), field.copy(foeTailwind = !field.foeTailwind)) },
                option("Reflect", field.reflect(mine), FieldIcons.reflect) { set(field.copy(myReflect = !field.myReflect), field.copy(foeReflect = !field.foeReflect)) },
                option("Light Screen", field.lightScreen(mine), FieldIcons.lightScreen) { set(field.copy(myLightScreen = !field.myLightScreen), field.copy(foeLightScreen = !field.foeLightScreen)) },
                option("Aurora Veil", field.auroraVeil(mine), FieldIcons.auroraVeil) { set(field.copy(myAuroraVeil = !field.myAuroraVeil), field.copy(foeAuroraVeil = !field.foeAuroraVeil)) },
                option("Helping Hand", field.helpingHand(mine), FieldIcons.helpingHand) { set(field.copy(myHelpingHand = !field.myHelpingHand), field.copy(foeHelpingHand = !field.foeHelpingHand)) },
                option("Friend Guard", field.friendGuard(mine), FieldIcons.friendGuard) { set(field.copy(myFriendGuard = !field.myFriendGuard), field.copy(foeFriendGuard = !field.foeFriendGuard)) },
            ),
            labelWidth = w,
            onClear = {
                set(
                    field.copy(myTailwind = false, myReflect = false, myLightScreen = false, myAuroraVeil = false, myHelpingHand = false, myFriendGuard = false),
                    field.copy(foeTailwind = false, foeReflect = false, foeLightScreen = false, foeAuroraVeil = false, foeHelpingHand = false, foeFriendGuard = false),
                )
            },
        )
    }
    CompactFilterRow(
        FIELD_ROWS[4],
        FIELD_WIDE_ABILITIES.map { (id, label) -> option(label, id in field.fieldAbilities, FieldIcons.ability(id)) { onField(field.copy(fieldAbilities = if (id in field.fieldAbilities) field.fieldAbilities - id else field.fieldAbilities + id)) } },
        labelWidth = w, onClear = { onField(field.copy(fieldAbilities = emptySet())) },
    )
    CompactFilterRow(
        FIELD_ROWS[5],
        listOf(
            option("Trick Room", field.trickRoom, FieldIcons.trickRoom) { onField(field.copy(trickRoom = !field.trickRoom)) },
            option("Critical hit", field.crit, FieldIcons.crit) { onField(field.copy(crit = !field.crit)) },
            option("Intimidate on entry", field.autoIntimidate, null) { onField(field.copy(autoIntimidate = !field.autoIntimidate)) },
        ),
        // As Field's own "Clear": the Intimidate switch stays.
        labelWidth = w, onClear = { onField(field.copy(trickRoom = false, crit = false)) }.takeIf { field.trickRoom || field.crit },
    )
}

/** The open field's row labels. Both sides attack here, so a side's own effects stand together instead of the Calc's attacker and defender rows. */
private val FIELD_ROWS = listOf("Weather", "Terrain", "Your side", "Foes' side", "On the field", "Also")

private fun option(text: String, selected: Boolean, icon: ImageVector?, onClick: () -> Unit) =
    FilterOption(text, selected, onClick, leading = icon?.let { { FieldIcon(it, size = SmallChipIcon) } })

internal fun sideName(mine: Boolean) = if (mine) "Yours" else "Foes"
