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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.createSavedStateHandle
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.components.nameWords
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.TypeFilterButton
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.usageSourceText
import kotlin.math.abs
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
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.calc.previewCalcData
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.ui.LocalAppContainer

@Composable
fun SpeedScreen(
    data: GameData, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onProGo: (String) -> Unit = {},
    onOpenPokemon: (String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: SpeedViewModel = viewModel(
        key = "speed-${data.dataVersion}",
        factory = viewModelFactory { initializer { SpeedViewModel(data, container.teams.teams, container.meta.usage, container.preferences.format, createSavedStateHandle()) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize()) {
        if (PRO_MODE_READY) ProSwitchBar(Routes.SPEED, onProGo) // P11
        SpeedContent(state, vm, Modifier.weight(1f), onOpenTeams = onOpenTeams, onOpenPokemon = onOpenPokemon)
    }
}

private val STAGES = listOf(-1, 1, 2)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SpeedContent(
    state: SpeedUiState, actions: SpeedActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false, onOpenTeams: () -> Unit = {},
    onOpenPokemon: (String) -> Unit = {},
) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    var adjust by rememberSaveable { mutableStateOf(false) }
    var typePicker by rememberSaveable { mutableStateOf(false) }
    val i = state.inputs
    val spe = i.kind == StatKind.SPE
    // Stable per-row callbacks: rows get the id-taking function, not a fresh lambda each recomposition.
    val openLatest = rememberUpdatedState(onOpenPokemon)
    val openId = remember { { id: String -> openLatest.value(id) } }
    val pinId = remember(actions) { { id: String -> actions.onPin(id) } }
    val measurer = rememberTextMeasurer()
    val type = MaterialTheme.pokiType
    val density = LocalDensity.current
    val pad = screenPadding()
    val valueCount = state.entries.firstNotNullOfOrNull { (it as? SpeedEntry.Tier)?.row }?.shownValues?.size ?: 3
    val words = remember(state.roster, type, density) { widestNameWordDp(state.roster, measurer, type, density) }
    val chars = diffChars(state.entries)
    val diffW = remember(chars, type, density) { diffWidth(chars, measurer, type, density) }
    BoxWithConstraints(modifier.fillMaxSize()) {
    // One placement for the whole list from the roster's widest word, with the You column counted pinned or not: pinning never reflows.
    val layout = TierLayout(tierNumbersBeside((maxWidth - pad * 2).value, valueCount, diffW.value, words), diffW)
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(listOf("All Pokémon", "My team"), if (i.teamMode) 1 else 0, { actions.onTeamMode(it == 1) }, Modifier.weight(1f))
                HelpButton(SPEED_HELP)
            }
        }
        if (i.teamMode) {
            // No team: the toggles would do nothing, so only the way to make one shows.
            if (state.teams.isEmpty()) item {
                EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.") {
                    PixelButton("Create a team", onOpenTeams, icon = PixelIcons.plus)
                }
            } else {
                item { FieldChips(i, actions) }
                if (state.pinned != null) item { PinChips(i.pin?.mods ?: SpeedMods(), actions, "Opponent") }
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
                items(state.teamRows) { r -> TeamSpeedRowView(r, openId) }
            }
        } else {
            item {
                // All seven stats in one bar (it splits into rows by itself only when the width is short), then a one-line legend.
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SegmentedControl(
                        StatKind.entries.map { it.label }, i.kind.ordinal, { actions.onKind(StatKind.entries[it]) }, Modifier.fillMaxWidth(),
                        showCheck = false, contentDescriptions = StatKind.entries.map { "Rank by ${it.spoken}" },
                    )
                    // Tapping a row opens the page as anywhere else; holding it to compare needs saying.
                    val hint = if (state.pinned == null) " Hold a Pokémon to compare." else ""
                    Text(legend(i.kind) + hint, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { SearchAndTypes(i.query, i.types, actions::onQuery) { typePicker = true } }
            if (spe) item { FieldChips(i, actions) }
            if (spe && state.pinned != null) item { PinChips(i.pin?.mods ?: SpeedMods(), actions, "Your Pokémon") }
            stickyHeader {
                // Opaque screen background, with the gap above/below inside it, so rows never show through.
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PinSummary(state, onAdjust = { adjust = true }, onPick = { picker = true })
                    // Trick Room forces turn order (slowest first), so the sort toggle then reads "Slowest first" and is off.
                    val forced = spe && i.trickRoom
                    ColumnHeader(
                        state.entries.firstNotNullOfOrNull { (it as? SpeedEntry.Tier)?.row }?.labels ?: emptyList(), diffW = layout.diffW.takeIf { state.pinned != null },
                    ) { SortToggle(i.lowestFirst || forced, forced) { actions.onLowestFirst(!i.lowestFirst) } }
                }
            }
            if (state.entries.isEmpty()) item {
                EmptyState(BittoPose.NoResults, "No Pokémon match", "Try a different name or clear a type filter.")
            }
            items(state.entries, key = { if (it is SpeedEntry.Tier) it.row.species.id else "pinned" }) { e ->
                when (e) {
                    is SpeedEntry.Tier -> TierRow(e, layout, openId, pinId)
                    is SpeedEntry.Pinned -> PinnedLine(e, layout) { adjust = true }
                }
            }
        }
    }
    }
    if (adjust && state.pinned != null) AdjustSheet(state, actions, onPick = { adjust = false; picker = true }, onDismiss = { adjust = false })
    // Saveable flags can come back after process death: only reopen a sheet that still has something to show.
    if (picker && state.roster.isNotEmpty()) PickerSheet(state.roster, { actions.onPin(it); picker = false }, { picker = false })
    // A Pokémon has at most two types, and the filter keeps those with all picked types. The filter is All Pokémon only.
    if (typePicker && !i.teamMode) TypePickerSheet(i.types, max = 2) { actions.onTypes(it); typePicker = false }
}

internal val SPEED_HELP = HelpTopic(
    title = "Stat tiers",
    lines = listOf(
        "Every Pokémon's stat at level 50: with 0 SP, with 32 SP, and Max (32 SP and a +10% nature).",
        "Tap a Pokémon to open its page. Hold it to compare it as You.",
        "The You column is yours minus that Pokémon (its Max). The arrow points up when yours is higher or faster and down when lower or slower.",
        "Green means yours moves first (or has more); red means it moves after (or has less). In Trick Room the slower Pokémon moves first, so a down arrow turns green and an up arrow red.",
        "Tie means equal in one of the columns; the number under Tie is the Max difference.",
        "Field: Sun, Rain, Sand and Snow double Chlorophyll, Swift Swim, Sand Rush and Slush Rush users. Tailwind doubles everyone. Trick Room lets the slowest move first.",
        "Your Pokémon: Choice Scarf is x1.5, paralysis halves Speed, stages are -1, +1 and +2.",
        "Outspeeds X% counts the 50 most used Pokémon of the ladder at their most common Speed. Weather doubles those whose most used ability is its Speed ability; Tailwind is left out because it doubles everyone. Ties are counted on their own.",
    ),
    example = "Hold Garchomp, then tap Choice Scarf: its Speed goes from 169 to 253, and the You column shows who it now outspeeds.",
)

/** "Speed stage minus 1" / "plus 2": the chip shows only "-1" / "+2". */
internal fun stageSpoken(st: Int) = "Speed stage " + (if (st > 0) "plus $st" else "minus ${-st}")

private fun weatherLabel(w: Weather) = w.name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun GroupLabel(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Search and the type filter side by side when the search keeps room for its hint; stacked at large text on narrow phones. */
@Composable
private fun SearchAndTypes(query: String, types: Set<String>, onQuery: (String) -> Unit, onTypes: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val half = maxWidth * 0.45f
    if (maxWidth.value / LocalDensity.current.fontScale >= 320f) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelSearchBar(query, onQuery, "Search Pokémon", Modifier.weight(1f))
            TypeFilterButton(types, onTypes, Modifier.widthIn(max = half))
        }
    } else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelSearchBar(query, onQuery, "Search Pokémon")
        TypeFilterButton(types, onTypes)
    }
}

/** Field effects, for every row and the pin: weather (tap again to clear), Tailwind, Trick Room. Wraps instead of scrolling sideways. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldChips(i: SpeedInputs, actions: SpeedActions) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
) {
    GroupLabel("Field")
    Weather.entries.drop(1).forEach { w -> PixelFilterChip(weatherLabel(w), i.weather == w, { actions.onWeather(if (i.weather == w) Weather.NONE else w) }) }
    if (i.teamMode) {
        PixelFilterChip("My Tailwind", i.myTailwind, { actions.onMyTailwind(!i.myTailwind) })
        PixelFilterChip("Their Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) })
    } else PixelFilterChip("Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) })
    PixelFilterChip("Trick Room", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) })
}

/** The pin's own Speed modifiers: Choice Scarf, paralysis and one stage (tap the chosen stage again for 0). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinChips(m: SpeedMods, actions: SpeedActions, title: String) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
) {
    GroupLabel(title)
    PixelFilterChip("Choice Scarf", m.scarf, { actions.onPinMods(m.copy(scarf = !m.scarf)) })
    PixelFilterChip("Paralysis", m.paralyzed, { actions.onPinMods(m.copy(paralyzed = !m.paralyzed)) })
    // Label and chips stay on one line together, so "Stage" never wraps away from them.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        GroupLabel("Stage")
        STAGES.forEach { st ->
            PixelFilterChip(
                if (st > 0) "+$st" else "$st", m.stage == st, { actions.onPinMods(m.copy(stage = if (m.stage == st) 0 else st)) },
                Modifier.semantics { contentDescription = stageSpoken(st) },
            )
        }
    }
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
internal fun pinSummary(name: String, kind: StatKind, pin: PinConfig, value: Int, rush: Weather? = null): String {
    val m = pin.mods
    val parts = buildList {
        add(name)
        if (kind != StatKind.BST) add("${pin.sp} SP")
        if (kind.hasNature && pin.nature != SpeedNature.NEUTRAL) add(pin.nature.label)
        if (kind == StatKind.SPE) {
            if (m.stage != 0) add(if (m.stage > 0) "+${m.stage}" else "${m.stage}")
            if (m.scarf) add("Scarf")
            if (m.paralyzed) add("Para")
            if (rush != null) add("${weatherLabel(rush)} x2")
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
    val text = pinSummary(sp.name, state.inputs.kind, pin, state.pinnedValue, state.pinRush)
    PixelSurface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow, shadow = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpriteSlot(sp.spriteId, sp.types.first(), 32.dp, contentDescription = null)
            // Polite live region: a long-press pin (or any change to it) is read out without moving focus.
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(text, style = MaterialTheme.pokiType.body, maxLines = 2)
                state.metaLine?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            PixelButton("Adjust", onAdjust, style = PixelButtonStyle.Secondary)
        }
    }
}

/** The pin's weather doubling, for its summary; null when none applies. */
private val SpeedUiState.pinRush: Weather?
    get() = inputs.weather.takeIf { inputs.kind == StatKind.SPE && pinned != null && weatherRush(pinned, it) }

/** "Outspeeds 71% of the top 50", with "· Sample" on sample data. */
private val SpeedUiState.metaLine: String?
    get() = meta?.let { metaSpeedText(it, inputs.trickRoom) + if (usage?.label == SAMPLE_LABEL) " · Sample" else "" }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AdjustSheet(state: SpeedUiState, actions: SpeedActions, onPick: () -> Unit, onDismiss: () -> Unit) {
    val pin = state.inputs.pin ?: return
    val sp = state.pinned ?: return
    val kind = state.inputs.kind
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelText(sp.name, Modifier.semantics { heading() }, maxLines = 2)
            Text(pinSummary(sp.name, kind, pin, state.pinnedValue, state.pinRush), style = MaterialTheme.pokiType.table14)
            if (kind != StatKind.BST) SpSlider("SP", pin.sp, actions::onPinSp)
            if (kind.hasNature) SegmentedControl(SpeedNature.entries.map { it.label }, pin.nature.ordinal, { actions.onPinNature(SpeedNature.entries[it]) }, Modifier.fillMaxWidth())
            // Scarf, paralysis and stages are chips on the screen itself (owner: modifiers on the Speed tab).
            val meta = state.meta
            val usage = state.usage
            val format = if (state.doubles) usage?.doubles else usage?.singles
            if (meta != null && usage != null && format != null) {
                Text(metaSpeedText(meta, state.inputs.trickRoom), style = MaterialTheme.pokiType.body)
                SourceLine(usage.label, usageSourceText(usage.label, format), usage.sourceUrl)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Change", onPick, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelButton("Unpin", { actions.onPin(null); onDismiss() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            }
        }
    }
}

private val NUM_W = 48.dp
private val GAP = 8.dp

/** One placement for all tier rows: numbers beside the name or under it, and the You column's width. */
internal data class TierLayout(val beside: Boolean, val diffW: Dp)

/** The You column: arrow, 2dp, then [chars] characters of the table font (measured, so it follows the font scale). */
private fun diffWidth(chars: Int, m: TextMeasurer, t: PokiTypography, d: androidx.compose.ui.unit.Density): Dp = with(d) {
    (m.measure("+" + "8".repeat(chars - 1), t.table14, softWrap = false, maxLines = 1).size.width.toDp() + Dense.glyph + 2.dp + 1.dp)
}

/** Widest single name word of the roster in the row's name style (a name never breaks inside a word, so this must fit). */
private fun widestNameWordDp(roster: List<Species>, m: TextMeasurer, t: PokiTypography, d: androidx.compose.ui.unit.Density): Float = with(d) {
    roster.flatMap { nameWords(it.name) }.distinct().sortedByDescending { it.length }.take(16)
        .maxOfOrNull { m.measure(it, t.cardTitle, softWrap = false, maxLines = 1).size.width.toDp().value } ?: 0f
}
/** Row sprite (density pass; was 48). */
private val TIER_SPRITE = 40.dp

@Composable
private fun Num(v: Int, bold: Boolean = false, small: Int? = null) = Column(Modifier.width(NUM_W), horizontalAlignment = Alignment.End) {
    Text(v.toString(), style = MaterialTheme.pokiType.table14, textAlign = TextAlign.End, maxLines = 1, fontWeight = if (bold) FontWeight.SemiBold else null)
    // Unmodified value, shown small when Tailwind doubles the list.
    if (small != null) Text(small.toString(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

/**
 * Characters the You column reserves: the widest difference shown, at least 4 ("+120" / "-210"), so a pin with ordinary values
 * never changes the list layout and a "+1014" is never clipped.
 */
internal fun diffChars(entries: List<SpeedEntry>): Int =
    maxOf(4, entries.maxOfOrNull { e -> (e as? SpeedEntry.Tier)?.diff?.let { signedDiff(it).length } ?: 0 } ?: 0)

/** "+12" / "-5" for the You column. */
internal fun signedDiff(d: Int) = if (d > 0) "+$d" else "$d"

/** What TalkBack reads for the You column, e.g. "Yours is 12 faster, you move first." [tie] is "Max 169" when one benchmark ties. */
internal fun diffSpoken(diff: Int, order: Order, kind: StatKind, tie: String?): String = when {
    order == Order.TIE -> "Ties yours" + (tie?.let { " at $it" } ?: "") + "."
    kind == StatKind.SPE -> "Yours is ${abs(diff)} ${if (diff > 0) "faster" else "slower"}, you move ${if (order == Order.FIRST) "first" else "after"}."
    else -> "Yours is ${abs(diff)} ${if (diff > 0) "higher" else "lower"}."
}

@Composable
private fun ColumnHeader(labels: List<String>, diffW: Dp?, lead: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.weight(1f)) { lead() }
    // Caption size so "32 SP" stays on one line at large text; if it still cannot, it wraps at the space rather than clipping.
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { Text(it, Modifier.width(NUM_W), style = MaterialTheme.pokiType.caption, textAlign = TextAlign.End) }
        // Same caption style as the other column headers beside it.
        if (diffW != null) Text("You", Modifier.width(diffW), style = MaterialTheme.pokiType.caption, textAlign = TextAlign.End)
    }
}

private fun verdictIcon(o: Order, kind: StatKind) = when {
    o == Order.TIE -> PixelIcons.compare
    kind == StatKind.SPE -> if (o == Order.FIRST) PixelIcons.bolt else PixelIcons.clock
    else -> if (o == Order.FIRST) PixelIcons.plus else PixelIcons.minus
}

/** True when the widest name word still fits beside [valueCount] number columns and the You column ([diffDp], counted even unpinned); otherwise the numbers drop below the name. */
internal fun tierNumbersBeside(rowDp: Float, valueCount: Int, diffDp: Float, widestWordDp: Float): Boolean {
    val nameRoom = rowDp - TIER_SPRITE.value - valueCount * NUM_W.value - (valueCount + 1) * GAP.value - (diffDp + GAP.value)
    return nameRoom >= widestWordDp
}

/**
 * Arrow by the sign (up: yours is higher or faster), colour by the verdict (green: yours moves first or has more; red: after or
 * less), so in Trick Room a down arrow is green. A tie on any column reads "Tie", with the Max difference under it when Max differs.
 */
@Composable
private fun DiffCell(diff: Int, order: Order, width: Dp) {
    val c = when (order) {
        Order.FIRST -> MaterialTheme.pokiColors.success
        Order.LAST -> MaterialTheme.colorScheme.error
        Order.TIE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(Modifier.width(width), horizontalAlignment = Alignment.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(if (order == Order.TIE) PixelIcons.compare else if (diff > 0) PixelIcons.arrowUp else PixelIcons.arrowDown, null, tint = c)
            Text(if (order == Order.TIE) "Tie" else signedDiff(diff), style = MaterialTheme.pokiType.table14, color = c, maxLines = 1, softWrap = false)
        }
        if (order == Order.TIE && diff != 0) Text(signedDiff(diff), style = MaterialTheme.pokiType.table14, color = c, maxLines = 1, softWrap = false)
    }
}

/** Tap opens the Pokémon page (B3); a long press pins it as You. [layout] is the list's, so every row places its numbers alike. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun TierRow(e: SpeedEntry.Tier, layout: TierLayout, onOpen: (String) -> Unit, onPin: (String) -> Unit) {
    val r = e.row
    val s = r.species
    val vals = r.shownValues
    val order = e.vsPinned
    val diff = e.diff?.takeIf { order != null }
    val spoken = "${s.name}. ${r.kind.label} " + vals.joinToString(", ") + "." + (if (order != null && diff != null) " " + diffSpoken(diff, order, r.kind, e.tie) else "")
    val showRaw = r.shown != r.raw
    val raws = r.rawValues
    @Composable
    fun Numbers(m: Modifier = Modifier) = Row(m, horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
        vals.forEachIndexed { idx, v -> Num(v, bold = idx == vals.lastIndex, small = if (showRaw) raws[idx] else null) }
        if (order != null && diff != null) DiffCell(diff, order, layout.diffW)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin)
            .combinedClickable(role = Role.Button, onClickLabel = "Open ${s.name}", onLongClickLabel = "Compare as You", onLongClick = { onPin(s.id) }, onClick = { onOpen(s.id) })
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), TIER_SPRITE, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Wraps only at spaces and after hyphens, a short last segment kept glued ("Garchomp-" / "Mega-Z"); the layout keeps every word whole.
            Text(breakAfterHyphen(s.name), Modifier.realName(s.name), style = MaterialTheme.pokiType.cardTitle)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { s.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
            if (!layout.beside) Numbers(Modifier.fillMaxWidth().wrapContentWidth(Alignment.End))
        }
        if (layout.beside) Numbers()
    }
}

@Composable
private fun TeamSpeedRowView(r: TeamSpeedRow, onOpen: (String) -> Unit) {
    val s = r.species
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).clickable(role = Role.Button, onClickLabel = "Open ${s.name}") { onOpen(s.id) }
            .semantics(mergeDescendants = true) { contentDescription = teamRowSpoken(r) },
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

/**
 * Where yours sits in the list: one slim row with a primary edge. Beside layout: the value under the Max column. Stacked layout
 * (narrow, large text): the value under the name. The name is one line and ends in "…" when short of room, never cut mid-word.
 */
@Composable
private fun PinnedLine(e: SpeedEntry.Pinned, layout: TierLayout, onAdjust: () -> Unit) {
    val edge = MaterialTheme.colorScheme.primary
    @Composable
    fun Name(m: Modifier) = Text(e.species.name, m.realName(e.species.name), style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    @Composable
    fun Value(m: Modifier = Modifier) =
        Text(e.value.toString(), m, style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .drawBehind { drawRect(edge, size = Size(3.dp.toPx(), size.height)) }
            .clickable(role = Role.Button, onClickLabel = "Adjust", onClick = onAdjust)
            .semantics(mergeDescendants = true) { contentDescription = "Yours: ${e.species.name}, ${e.kind.label} ${e.value}" }
            .padding(start = 3.dp + Spacing.sm, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Text("You", style = MaterialTheme.pokiType.label, color = edge, maxLines = 1)
        if (layout.beside) {
            Name(Modifier.weight(1f))
            Value(Modifier.width(NUM_W))
            Spacer(Modifier.width(layout.diffW)) // keeps the value in line with the rows' Max column
        } else Column(Modifier.weight(1f)) {
            Name(Modifier)
            Value()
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
