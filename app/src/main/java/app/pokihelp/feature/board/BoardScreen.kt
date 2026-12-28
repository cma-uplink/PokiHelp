package app.pokihelp.feature.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.teams.page.LocalSlotShiny
import app.pokihelp.feature.teams.page.SpeedLineChart
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/** The Board's "?" (spec 14). */
val BOARD_HELP = HelpTopic(
    "Board",
    listOf(
        "Set the field and see who moves first and what each move does. No guessing of plays.",
        "Tap a Pokémon to change it, its HP, stages or status. Tap a move to see its damage on each target.",
        "Turn order: priority moves first, then Speed. Trick Room puts the slower first within each priority.",
        "Intimidate lowers the Attack of both Pokémon across from it. Turn it off under Field. Pokémon you choose stay until you clear the board; the rest follow your first team and the most used.",
    ),
    "Earthquake hits both foes and your ally: each takes ×0.75.",
)

/** Route BOARD (spec 14): two of yours against two foes, the field, each move's damage and the turn order. */
@Composable
fun BoardScreen(data: GameData) {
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
    LaunchedEffect(vm.restored, teams, usage?.format, source) { if (vm.restored) teams?.let { vm.fill(data, it, usage?.format, source) } }
    // Every change is kept: the writer runs on the app scope, so leaving the screen right after a change loses nothing.
    LaunchedEffect(vm) { snapshotFlow { if (vm.restored) vm.saved() else null }.filterNotNull().distinctUntilChanged().collect(saver::save) }
    HelpInTopBar(BOARD_HELP)
    // "Clear board" offers Undo; this route has no message bar of its own in the shell, so it hosts one (as Battle plan does).
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        BoardContent(
            data, vm.mons, vm.field, teams.orEmpty(), usage,
            onField = vm::changeField, onPut = { spot, mon -> vm.put(data, spot, mon) }, onEdit = vm::edit, onMove = vm::pickMove,
            onClear = {
                val before = vm.clear(data, teams.orEmpty(), usage?.format, source)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    if (snackbar.showSnackbar("Board cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.undoClear(before)
                    }
                }
            },
        )
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun BoardContent(
    data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, teams: List<Team>, usage: BestUsage?,
    onField: (BoardField) -> Unit, onPut: (Spot, BoardMon?) -> Unit, onEdit: (Spot, (BoardMon) -> BoardMon) -> Unit, onMove: (Spot, String) -> Unit,
    onClear: () -> Unit, modifier: Modifier = Modifier,
) {
    var editing by rememberSaveable { mutableStateOf<Spot?>(null) }
    var picking by rememberSaveable { mutableStateOf<Spot?>(null) }
    // A stale id (data update) gives no numbers and a note, never a crash.
    val order = remember(data, mons, field) { runCatching { boardOrder(data, mons, field) }.getOrNull() }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        BoardFieldCard(field, onField)
        listOf(false, true).forEach { mine ->
            SideCard(data, mons, field, mine, onOpen = { spot -> if (spot in mons) editing = spot else picking = spot }, onMove = onMove)
        }
        TurnOrderCard(data, mons, order, field.trickRoom) { spot -> editing = spot }
        if (usage?.format != null && mons.values.any { it.source.startsWith(MOST_USED) }) BestSourceLine(usage)
        // Secondary, at the end: the board is kept between visits, and this is the way back to the start.
        if (mons.isNotEmpty() || field != BoardField()) PixelButton("Clear board", onClear, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross)
    }
    editing?.let { spot ->
        val mon = mons[spot]
        if (mon == null) editing = null
        else MonSheet(
            data, spot, mon, onDismiss = { editing = null }, onChange = { change -> onEdit(spot, change) },
            onSwap = { editing = null; picking = spot }, onRemove = { editing = null; onPut(spot, null) },
        )
    }
    picking?.let { spot ->
        val picks = remember(data, teams) { boardTeamPicks(data, teams) }
        val format = usage?.format
        val source = usage?.let(::bestShortSource).orEmpty()
        SpeciesPickerSheet(
            calcRoster(data),
            onPick = { id ->
                picking = null
                boardMonFor(data, id, format, source)?.let { m ->
                    // Status and HP stay on a species change, as in the calc.
                    val old = mons[spot]
                    onPut(spot, if (old == null) m else m.copy(side = m.side.copy(status = old.side.status, hpPercent = old.side.hpPercent)))
                }
            },
            onDismiss = { picking = null },
            fromTeams = picks.map { it.first },
            onPickTeam = { pick -> picking = null; picks.firstOrNull { it.first.key == pick.key }?.let { onPut(spot, it.second) } },
        )
    }
}

private const val MOST_USED = "Most used set"

/**
 * The field in one card: a 48dp header with what is on (and "Clear" while the field is set), and under it when open one labelled
 * line of small chips per group (owner rule, no wasted space). Weather and terrain: nothing picked is none; a tap on the picked
 * one clears it.
 */
@Composable
private fun BoardFieldCard(field: BoardField, onField: (BoardField) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    // Clear field leaves the Intimidate switch as it is: it is how the board works, not part of the field.
    val plain = BoardField(autoIntimidate = field.autoIntimidate)
    PixelCard(Modifier.fillMaxWidth()) {
        SectionLabel(
            "Field",
            Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Collapse field" else "Expand field") { open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
        ) {
            Row(Modifier.widthIn(max = 200.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                FitText(boardFieldSummary(field), MaterialTheme.pokiType.body, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant)
                // "Clear" sits in the header while the open field is set, never on a line of its own.
                if (open && field != plain) SheetClearAction("Clear", { onField(plain) }, Modifier.semantics { contentDescription = "Clear field" })
                PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
            }
        }
        if (open) Column {
            val w = filterLabelWidth(listOf("Weather", "Terrain", "Field", sideName(true), sideName(false)))
            val weathers = Weather.entries.filter { it != Weather.NONE }
            LabelGroup(weathers.map(::enumLabel)) {
                CompactFilterRow(
                    "Weather", weathers.map { wx -> fieldOption(enumLabel(wx), field.weather == wx, FieldIcons.of(wx)) { onField(field.copy(weather = if (field.weather == wx) Weather.NONE else wx)) } },
                    labelWidth = w, single = true,
                )
            }
            val terrains = Terrain.entries.filter { it != Terrain.NONE }
            LabelGroup(terrains.map(::enumLabel)) {
                CompactFilterRow(
                    "Terrain", terrains.map { t -> fieldOption(enumLabel(t), field.terrain == t, FieldIcons.of(t)) { onField(field.copy(terrain = if (field.terrain == t) Terrain.NONE else t)) } },
                    labelWidth = w, single = true,
                )
            }
            CompactFilterRow(
                "Field",
                listOf(
                    fieldOption("Trick Room", field.trickRoom, FieldIcons.trickRoom) { onField(field.copy(trickRoom = !field.trickRoom)) },
                    fieldOption("Intimidate on entry", field.autoIntimidate, null) { onField(field.copy(autoIntimidate = !field.autoIntimidate)) },
                ),
                labelWidth = w, onClear = { onField(field.copy(trickRoom = false, autoIntimidate = false)) },
            )
            listOf(true, false).forEach { mine ->
                LabelGroup(listOf("Tailwind", "Reflect", "Light Screen")) {
                    CompactFilterRow(
                        sideName(mine),
                        listOf(
                            fieldOption("Tailwind", field.tailwind(mine), FieldIcons.tailwind) {
                                onField(if (mine) field.copy(myTailwind = !field.myTailwind) else field.copy(foeTailwind = !field.foeTailwind))
                            },
                            fieldOption("Reflect", field.reflect(mine), FieldIcons.reflect) {
                                onField(if (mine) field.copy(myReflect = !field.myReflect) else field.copy(foeReflect = !field.foeReflect))
                            },
                            fieldOption("Light Screen", field.lightScreen(mine), FieldIcons.lightScreen) {
                                onField(if (mine) field.copy(myLightScreen = !field.myLightScreen) else field.copy(foeLightScreen = !field.foeLightScreen))
                            },
                        ),
                        labelWidth = w,
                        onClear = {
                            onField(
                                if (mine) field.copy(myTailwind = false, myReflect = false, myLightScreen = false)
                                else field.copy(foeTailwind = false, foeReflect = false, foeLightScreen = false),
                            )
                        },
                    )
                }
            }
        }
    }
}

private fun fieldOption(text: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) =
    FilterOption(text, selected, onClick, leading = icon?.let { { FieldIcon(it, size = SmallChipIcon) } })

/** One side: "Foes" or "You", each Pokémon with its moves and, for the picked move, what it does to each target. */
@Composable
private fun SideCard(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, mine: Boolean, onOpen: (Spot) -> Unit, onMove: (Spot, String) -> Unit) {
    SectionCard(sideName(mine)) {
        Spot.entries.filter { it.mine == mine }.forEachIndexed { i, spot ->
            if (i > 0) PixelDivider()
            val mon = mons[spot]
            if (mon == null) EmptySpot(mine) { onOpen(spot) }
            else MonBlock(data, mons, field, spot, mon, { onOpen(spot) }) { onMove(spot, it) }
        }
    }
}

@Composable
private fun EmptySpot(mine: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.plus, null)
        Text(if (mine) "Add your Pokémon" else "Add a foe", style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A Pokémon: its row (tap to change it), its four moves as chips, then the picked move's damage on each target. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonBlock(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot, mon: BoardMon, onOpen: () -> Unit, onMove: (String) -> Unit) {
    val species = data.speciesById[mon.side.speciesId] ?: return
    val c = MaterialTheme.colorScheme
    val name = displayName(species)
    val state = monStateText(mon)
    val intimidate = remember(data, mons, field, spot) { runCatching { intimidateNote(data, mons, field, spot) }.getOrNull() }
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change $name", onClick = onOpen)
                .clearAndSetSemantics { contentDescription = listOfNotNull(name, state, intimidate).joinToString(", ") },
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, shiny = mon.side.shiny, contentDescription = null)
            Column(Modifier.weight(1f)) {
                FitText(name, MaterialTheme.pokiType.cardTitle)
                if (state != null) FitText(state, MaterialTheme.pokiType.caption, color = c.onSurfaceVariant)
                if (intimidate != null) FitText(intimidate, MaterialTheme.pokiType.caption, color = c.onSurfaceVariant)
            }
            PixelIcon(PixelIcons.chevronRight, null, tint = c.onSurfaceVariant)
        }
        val moves = mon.moves.mapNotNull(data.movesById::get)
        if (moves.isEmpty()) Text("No moves in this set.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
        // The four moves as a 2 x 2 grid of equal chips: compact, and the same shape on every card.
        else Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            LabelGroup(moves.map { it.name }) {
                moves.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        pair.forEach { m -> PixelFilterChip(m.name, mon.move == m.id, { onMove(m.id) }, Modifier.weight(1f), role = Role.RadioButton) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        val picked = mon.move?.let(data.movesById::get)
        if (picked != null) {
            val hits = remember(data, mons, field, spot, picked.id) { runCatching { boardHits(data, mons, field, spot, picked.id) }.getOrNull() }
            when {
                picked.category == "Status" -> Text("${picked.name} does no damage.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                hits == null || !calcSupports(picked) -> Text("The calc can't work this move out.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                hits.isEmpty() -> Text("Nobody to hit: add a foe.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                else -> {
                    // A spread hit, or a one-target move shown on each foe as if aimed at it (it saves a tap, but must not read as a spread).
                    hitsCaption(picked, hits)?.let { Text(it, style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    hits.forEach { h -> HitLine(data, mons, h) }
                }
            }
        }
    }
}

/** "Incineroar · ally | 38.2–45.1% · 2HKO": one face, the name gives way first. */
@Composable
private fun HitLine(data: GameData, mons: Map<Spot, BoardMon>, h: BoardHit) {
    val target = mons[h.target]?.side?.speciesId?.let(data.speciesById::get) ?: return
    val who = displayName(target) + if (h.target.mine) " (yours)" else ""
    val numbers = hitNumbers(h)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$who: $numbers" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(who, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(numbers, style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false)
    }
}

/** The order card: the four on the Speed line (yours above, foes below), then the numbered order with priority and ties. */
@Composable
private fun TurnOrderCard(data: GameData, mons: Map<Spot, BoardMon>, order: List<OrderEntry>?, trickRoom: Boolean, onEdit: (Spot) -> Unit) {
    SectionCard("Turn order") {
        val c = MaterialTheme.colorScheme
        when {
            order == null -> Text("Can't work the order out.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            order.isEmpty() -> Text("Add Pokémon to see who moves first.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            else -> {
                val rows = remember(data, mons, order) { boardSpeedRows(data, mons, order) }
                CompositionLocalProvider(LocalSlotShiny provides { slot -> slot?.let { mons[spotOfSlot(it)]?.side?.shiny } == true }) {
                    SpeedLineChart(rows, trickRoom, onEdit = { slot -> onEdit(spotOfSlot(slot)) }, summaryText = boardOrderSummary(data, mons, order))
                }
                if (order.map { it.priority }.distinct().size > 1) {
                    Text("Priority first; the line is Speed only", style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                order.forEachIndexed { i, e -> OrderRow(data, mons, i + 1, e) }
            }
        }
    }
}

/** "1 [sprite] Incineroar · Fake Out +3 | 80"; a tie adds "Ties with Garchomp" under it. */
@Composable
private fun OrderRow(data: GameData, mons: Map<Spot, BoardMon>, n: Int, e: OrderEntry) {
    val species = mons[e.spot]?.side?.speciesId?.let(data.speciesById::get) ?: return
    val c = MaterialTheme.colorScheme
    val line = orderLineText(data, mons, e)
    val ties = tiesText(data, mons, e)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text("$n", Modifier.widthIn(min = 16.dp), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
            Box(Modifier.size(Sprites.inline)) { SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = mons[e.spot]?.side?.shiny == true, contentDescription = null) }
            Text(line, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${e.speed} Spe", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
        if (ties != null) Text(ties, Modifier.padding(start = 16.dp + Sprites.inline + Spacing.sm * 2), style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Change the Pokémon, or its HP, Attack and Speed stages and status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonSheet(
    data: GameData, spot: Spot, mon: BoardMon, onDismiss: () -> Unit, onChange: ((BoardMon) -> BoardMon) -> Unit, onSwap: () -> Unit, onRemove: () -> Unit,
) {
    val species = data.speciesById[mon.side.speciesId]
    val name = species?.let(::displayName) ?: "?"
    PixelBottomSheet(onDismiss, title = if (spot.mine) "Your $name" else "Foe $name") {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (mon.source.isNotBlank()) Text("Set: ${mon.source}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                PixelButton("Change Pokémon", onSwap, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap)
                PixelButton("Remove", onRemove, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross)
            }
            PixelStepper("HP %", mon.side.hpPercent, { d -> onChange { it.copy(side = it.side.copy(hpPercent = (it.side.hpPercent + d * 5).coerceIn(1, 100))) } }, range = 1..100, signed = false)
            PixelStepper("Attack stage", mon.side.boost, { d -> onChange { it.copy(side = it.side.copy(boost = (it.side.boost + d).coerceIn(-6, 6))) } })
            PixelStepper("Speed stage", mon.speStage, { d -> onChange { it.copy(speStage = (it.speStage + d).coerceIn(-6, 6)) } })
            LabelGroup(BOARD_STATUSES.map { it.label }) {
                CompactFilterRow(
                    "Status", BOARD_STATUSES.map { s -> FilterOption(s.label, mon.side.status == s, { onChange { it.copy(side = it.side.copy(status = s, burned = false)) } }) },
                    single = true,
                )
            }
        }
    }
}

/** The statuses that change damage or Speed on the board. */
private val BOARD_STATUSES = listOf(Status.NONE, Status.BURN, Status.PARALYSIS, Status.POISON, Status.SLEEP)

internal fun sideName(mine: Boolean) = if (mine) "You" else "Foes"
