package app.pokihelp.feature.speed

import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.ui.Routes
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.components.realName

import app.pokihelp.core.designsystem.components.breakAfterHyphen

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.calc.previewCalcData
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.ui.LocalAppContainer

@Composable
fun SpeedScreen(data: GameData, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onProGo: (String) -> Unit = {}) {
    val container = LocalAppContainer.current
    val vm: SpeedViewModel = viewModel(key = "speed-${data.dataVersion}", factory = viewModelFactory { initializer { SpeedViewModel(data, container.teams.teams) } })
    val state by vm.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize()) {
        if (PRO_MODE_READY) ProSwitchBar(Routes.SPEED, onProGo) // P11
        SpeedContent(state, vm, Modifier.weight(1f), onOpenTeams = onOpenTeams)
    }
}

private val STAGES = listOf(-1, 0, 1, 2)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SpeedContent(state: SpeedUiState, actions: SpeedActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false, onOpenTeams: () -> Unit = {}) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    var adjust by rememberSaveable { mutableStateOf(false) }
    val i = state.inputs
    val spe = i.kind == StatKind.SPE
    LazyColumn(modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        item {
            SegmentedControl(listOf("All Pokémon", "My team"), if (i.teamMode) 1 else 0, { actions.onTeamMode(it == 1) }, Modifier.fillMaxWidth().padding(top = Spacing.sm))
        }
        if (i.teamMode) {
            // No team: the toggles would do nothing, so only the way to make one shows.
            if (state.teams.isEmpty()) item {
                EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.") {
                    PixelButton("Create a team", onOpenTeams, icon = PixelIcons.plus)
                }
            } else {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        PixelFilterChip("My Tailwind", i.myTailwind, { actions.onMyTailwind(!i.myTailwind) })
                        PixelFilterChip("Their Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) })
                        PixelFilterChip("Trick Room", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) })
                    }
                }
                // Selection comes from the resolved team, so a deleted team never stays highlighted.
                item { TeamPickerRow(state.teams, state.team?.id, actions::onTeam) }
                stickyHeader {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 8.dp, bottom = 4.dp)) {
                        PinSummary(state, onAdjust = { adjust = true }, onPick = { picker = true }, emptyLabel = "Pick the opponent")
                    }
                }
                if (state.teamRows.isEmpty()) item {
                    Text("This team has no Pokémon yet.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // No keys: a team may hold the same species twice.
                items(state.teamRows) { TeamSpeedRowView(it) }
            }
        } else {
            item {
                // All seven stats in one bar (it splits into rows by itself only when the width is short), then a one-line legend.
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SegmentedControl(
                        StatKind.entries.map { it.label }, i.kind.ordinal, { actions.onKind(StatKind.entries[it]) }, Modifier.fillMaxWidth(),
                        showCheck = false, contentDescriptions = StatKind.entries.map { "Rank by ${it.spoken}" },
                    )
                    Text(legend(i.kind), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { PixelSearchBar(i.query, actions::onQuery, "Search Pokémon") }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ALL_TYPES.forEach { t -> PixelFilterChip(t, t in i.types, { actions.onToggleType(t) }) }
                }
            }
            if (spe) item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelFilterChip("Tailwind (x2, all)", i.tailwind, { actions.onTailwind(!i.tailwind) })
                    PixelFilterChip("Trick Room", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) })
                }
            }
            stickyHeader {
                // Opaque screen background, with the gap above/below inside it, so rows never show through.
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PinSummary(state, onAdjust = { adjust = true }, onPick = { picker = true })
                    // Trick Room forces turn order (slowest first), so the sort toggle then reads "Slowest first" and is off.
                    val forced = spe && i.trickRoom
                    ColumnHeader(
                        state.entries.firstNotNullOfOrNull { (it as? SpeedEntry.Tier)?.row }?.labels ?: emptyList(),
                    ) { SortToggle(i.lowestFirst || forced, forced) { actions.onLowestFirst(!i.lowestFirst) } }
                }
            }
            if (state.entries.isEmpty()) item {
                EmptyState(BittoPose.NoResults, "No Pokémon match", "Try a different name or clear a type filter.")
            }
            items(state.entries, key = { if (it is SpeedEntry.Tier) it.row.species.id else "pinned" }) { e ->
                when (e) {
                    is SpeedEntry.Tier -> TierRow(e)
                    is SpeedEntry.Pinned -> PinnedLine(e)
                }
            }
        }
    }
    if (adjust && state.pinned != null) AdjustSheet(state, actions, onPick = { adjust = false; picker = true }, onDismiss = { adjust = false })
    if (picker) PickerSheet(state.roster, { actions.onPin(it); picker = false }, { picker = false })
}

/** One short line under the stat bar (density pass; the long form lives in each row's spoken text). */
internal fun legend(k: StatKind) = when (k) {
    StatKind.BST -> "Sum of the six base stats."
    StatKind.HP -> "Level 50, at 0 and 32 SP."
    else -> "Level 50, at 0 SP, 32 SP and Max (+10%)."
}

private val StatKind.spoken get() = when (this) {
    StatKind.HP -> "HP"; StatKind.ATK -> "Attack"; StatKind.DEF -> "Defense"; StatKind.SPA -> "Special Attack"
    StatKind.SPD -> "Special Defense"; StatKind.SPE -> "Speed"; StatKind.BST -> "base stat total"
}

/** "▼ Highest first" as a small 48dp text toggle at the start of the column header; [forced] (Trick Room) shows it fixed. */
@Composable
private fun SortToggle(lowest: Boolean, forced: Boolean, onToggle: () -> Unit) {
    val label = if (forced) "Slowest first" else if (lowest) "Lowest first" else "Highest first"
    Row(
        Modifier.heightIn(min = 48.dp)
            .clickable(enabled = !forced, role = Role.Button, onClickLabel = if (lowest) "Show highest first" else "Show lowest first", onClick = onToggle)
            .padding(end = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PixelIcon(if (lowest) PixelIcons.arrowUp else PixelIcons.arrowDown, null)
        PixelText(label, maxLines = Int.MAX_VALUE)
    }
}

/** Summary of the pinned config, so the compared number is never ambiguous: "Garchomp · 32 SP · +10% · Scarf → 253". */
internal fun pinSummary(name: String, kind: StatKind, pin: PinConfig, value: Int): String {
    val m = pin.mods
    val parts = buildList {
        add(name)
        if (kind != StatKind.BST) add("${pin.sp} SP")
        if (kind.hasNature && pin.nature != SpeedNature.NEUTRAL) add(pin.nature.label)
        if (kind == StatKind.SPE) {
            if (m.stage != 0) add(if (m.stage > 0) "+${m.stage}" else "${m.stage}")
            if (m.scarf) add("Scarf")
            if (m.paralyzed) add("Para")
        }
    }
    return parts.joinToString(" · ") + " → $value"
}

@Composable
private fun PinSummary(state: SpeedUiState, onAdjust: () -> Unit, onPick: () -> Unit, emptyLabel: String = "Compare a Pokémon") {
    val pin = state.inputs.pin
    val sp = state.pinned
    if (pin == null || sp == null) {
        // A compact button, not a full-width slab.
        PixelButton(emptyLabel, onPick, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus)
        return
    }
    val text = pinSummary(sp.name, state.inputs.kind, pin, state.pinnedValue)
    PixelSurface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow, shadow = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpriteSlot(sp.spriteId, sp.types.first(), 40.dp, contentDescription = null)
            Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 2)
            PixelButton("Adjust", onAdjust, style = PixelButtonStyle.Secondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AdjustSheet(state: SpeedUiState, actions: SpeedActions, onPick: () -> Unit, onDismiss: () -> Unit) {
    val pin = state.inputs.pin ?: return
    val sp = state.pinned ?: return
    val kind = state.inputs.kind
    val m = pin.mods
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelText(sp.name, Modifier.semantics { heading() }, maxLines = 2)
            Text(pinSummary(sp.name, kind, pin, state.pinnedValue), style = MaterialTheme.pokiType.table14)
            if (kind != StatKind.BST) SpSlider("SP", pin.sp, actions::onPinSp)
            if (kind.hasNature) SegmentedControl(SpeedNature.entries.map { it.label }, pin.nature.ordinal, { actions.onPinNature(SpeedNature.entries[it]) }, Modifier.fillMaxWidth())
            if (kind == StatKind.SPE) {
                Text("Stage", style = MaterialTheme.pokiType.body)
                SegmentedControl(
                    STAGES.map { if (it > 0) "+$it" else "$it" }, STAGES.indexOf(m.stage).coerceAtLeast(0),
                    { actions.onPinMods(m.copy(stage = STAGES[it])) }, Modifier.fillMaxWidth(),
                    contentDescriptions = STAGES.map { if (it == -1) "Minus 1 stage, Icy Wind" else "Stage $it" },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelFilterChip("Choice Scarf", m.scarf, { actions.onPinMods(m.copy(scarf = !m.scarf)) })
                    PixelFilterChip("Paralysis", m.paralyzed, { actions.onPinMods(m.copy(paralyzed = !m.paralyzed)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Done", onDismiss, Modifier.weight(1f))
                PixelButton("Change", onPick, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelButton("Clear", { actions.onPin(null); onDismiss() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            }
        }
    }
}

private val NUM_W = 48.dp
/** Row sprite (density pass; was 48). */
private val TIER_SPRITE = 40.dp

@Composable
private fun Num(v: Int, bold: Boolean = false, small: Int? = null) = Column(Modifier.width(NUM_W), horizontalAlignment = Alignment.End) {
    Text(v.toString(), style = MaterialTheme.pokiType.table14, textAlign = TextAlign.End, maxLines = 1, fontWeight = if (bold) FontWeight.SemiBold else null)
    // Unmodified value, shown small when Tailwind doubles the list.
    if (small != null) Text(small.toString(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

private fun orderText(o: Order, kind: StatKind) = when {
    o == Order.TIE -> "Tie"
    kind == StatKind.SPE -> if (o == Order.FIRST) "You move first" else "You move after"
    else -> if (o == Order.FIRST) "You have more" else "You have less"
}

@Composable
private fun ColumnHeader(labels: List<String>, lead: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.weight(1f)) { lead() }
    // Caption size so "32 SP" stays on one line at large text; if it still cannot, it wraps at the space rather than clipping.
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { Text(it, Modifier.width(NUM_W), style = MaterialTheme.pokiType.caption, textAlign = TextAlign.End) }
    }
}

private fun verdictIcon(o: Order, kind: StatKind) = when {
    o == Order.TIE -> PixelIcons.compare
    kind == StatKind.SPE -> if (o == Order.FIRST) PixelIcons.bolt else PixelIcons.clock
    else -> if (o == Order.FIRST) PixelIcons.plus else PixelIcons.minus
}

/** True when the name column keeps room for a whole word beside [valueCount] number columns; otherwise the numbers drop below the name. */
internal fun tierNumbersBeside(widthDp: Float, valueCount: Int, fontScale: Float): Boolean {
    val nameRoom = widthDp - TIER_SPRITE.value - valueCount * NUM_W.value - (valueCount + 1) * 8f
    return nameRoom >= 120f * fontScale
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TierRow(e: SpeedEntry.Tier) {
    val r = e.row
    val s = r.species
    val verdict = e.vsPinned?.let { if (it == Order.TIE) "Ties ${e.tie ?: ""}".trim() else orderText(it, r.kind) }
    val vals = r.shownValues
    val spoken = "${s.name}. ${r.kind.label} " + vals.joinToString(", ") + "." + (verdict?.let { " $it." } ?: "")
    val showRaw = r.shown != r.raw
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val beside = tierNumbersBeside(maxWidth.value, vals.size, LocalDensity.current.fontScale)
    val raws = r.rawValues
    @Composable
    fun Numbers(m: Modifier = Modifier) = Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vals.forEachIndexed { idx, v -> Num(v, bold = idx == vals.lastIndex, small = if (showRaw) raws[idx] else null) }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), TIER_SPRITE, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Wraps only at spaces and after hyphens, a short last segment kept glued ("Garchomp-" / "Mega-Z"); never cut.
            Text(breakAfterHyphen(s.name), Modifier.realName(s.name), style = MaterialTheme.pokiType.cardTitle)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { s.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
            if (verdict != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(verdictIcon(e.vsPinned!!, r.kind), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(verdict, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!beside) Numbers(Modifier.fillMaxWidth().wrapContentWidth(Alignment.End))
        }
        if (beside) Numbers()
    }
    }
}

@Composable
private fun TeamSpeedRowView(r: TeamSpeedRow) {
    val s = r.species
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).semantics(mergeDescendants = true) { contentDescription = teamRowSpoken(r) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), TIER_SPRITE, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(breakAfterHyphen(s.name), Modifier.realName(s.name), style = MaterialTheme.pokiType.cardTitle)
            if (r.scarf) Text("Choice Scarf", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.order?.let { o ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(verdictIcon(o, StatKind.SPE), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(speedVerdict(o), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        // A visible label: the bare number alone does not say which stat it is.
        Column(Modifier.width(NUM_W), horizontalAlignment = Alignment.End) {
            Text("Spe", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Num(r.speed, bold = true)
        }
    }
}

@Composable
private fun PinnedLine(e: SpeedEntry.Pinned) {
    PixelSurface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, shadow = 4.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).semantics(mergeDescendants = true) { contentDescription = "Your Pokémon ${e.species.name}, ${e.kind.label} ${e.value}" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpriteSlot(e.species.spriteId, e.species.types.first(), TIER_SPRITE, contentDescription = null)
            Column(Modifier.weight(1f)) {
                PixelText("YOU", maxLines = 1)
                Text(breakAfterHyphen(e.species.name), Modifier.realName(e.species.name), style = MaterialTheme.pokiType.cardTitle)
            }
            Text(e.value.toString(), style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSheet(roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    PixelBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        PixelSearchBar(query, { query = it }, "Search Pokémon", Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            items(shown, key = { it.id }) { s ->
                PokemonListRow(s.num, s.name, s.types, s.spriteId, onClick = { onPick(s.id) })
            }
        }
    }
}

private val previewInputs = SpeedInputs(pin = PinConfig("garchomp", 32, SpeedNature.PLUS, SpeedMods(tailwind = true)))

@Preview(showBackground = true, heightDp = 900) @Composable private fun SpeedLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SpeedContent(buildSpeedState(previewCalcData, previewInputs), object : SpeedActions {}) } }
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun SpeedDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SpeedContent(buildSpeedState(previewCalcData, previewInputs), object : SpeedActions {}) } }
@Preview(showBackground = true, heightDp = 600) @Composable private fun SpeedEmptyLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SpeedContent(buildSpeedState(previewCalcData, SpeedInputs(query = "zzz")), object : SpeedActions {}) } }
