package app.pokihelp.feature.speed

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.ItemGlyph
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.domain.damage.Status
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import app.pokihelp.core.designsystem.occurrenceKeys
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeFilterButton
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.calc.previewCalcData
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.ui.Routes
import kotlin.math.abs

@Composable
fun SpeedScreen(
    data: GameData, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onProGo: (String) -> Unit = {},
    onOpenPokemon: (String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: SpeedViewModel = viewModel(
        key = "speed-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                // "Outspeeds X% of the top 50" reads live sets once the top 50 are held, else the Smogon file.
                SpeedViewModel(
                    data, container.teams.teams, container.meta.speedUsageFlow(data, META_SPEED_TOP), container.preferences.format, createSavedStateHandle(),
                    loadSets = { d -> loadWhenRanked(container.meta, container.appScope, data, d, META_SPEED_TOP) },
                )
            }
        },
    )
    // The top-50 load waits only while this screen is started: a tool left on the back stack never starts it later.
    LifecycleStartEffect(vm) { vm.onScreen(true); onStopOrDispose { vm.onScreen(false) } }
    val state by vm.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize()) {
        if (PRO_MODE_READY) ProSwitchBar(Routes.SPEED, onProGo) // P11
        SpeedContent(state, vm, Modifier.weight(1f), onOpenTeams = onOpenTeams, onOpenPokemon = onOpenPokemon)
    }
}

private val STAGES = listOf(-1, 1, 2)

/** Measured widths of one table, in dp; they follow the font scale. */
private data class TableWidths(val rank: Float, val col: Float, val you: Float, val nameMin: Float)

/** The table's name style: body size at SemiBold, a step down from card titles so a long name keeps one line. */
@Composable
private fun nameStyle(): TextStyle = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold)

private fun measureWidths(m: TextMeasurer, t: PokiTypography, name: TextStyle, d: Density, youChars: Int, roster: List<Species>, symbolDp: Float): TableWidths = with(d) {
    fun w(s: String, st: TextStyle) = m.measure(s, st, softWrap = false, maxLines = 1).size.width.toDp().value
    // Rows show the 16dp type symbols (F9 dense rows), 4dp apart; full chips took the room the 0 SP column needs at 1.0.
    val pair = roster.maxOfOrNull { s -> s.types.size * symbolDp + 4f * (s.types.size - 1) } ?: 0f
    TableWidths(
        // Wide enough for the pinned rows' "You" / "Foe" tag as well as a three-digit rank.
        rank = maxOf(w("000", t.numberDense), w("You", t.label), w("Foe", t.label)) + 1f,
        col = maxOf(w("0000", t.numberDense), w("32 SP", t.caption)) + 1f,
        you = Dense.glyph.value + 2f + w("+" + "8".repeat(youChars - 1), t.numberDense) + 1f,
        // A typical long name ("Mega Garchomp", 13 letters) on one line; longer ones end in a middle "…".
        nameMin = maxOf(w("Mega Garchomp", name), pair),
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SpeedContent(
    state: SpeedUiState, actions: SpeedActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false, onOpenTeams: () -> Unit = {},
    onOpenPokemon: (String) -> Unit = {},
) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    var adjust by rememberSaveable { mutableStateOf(false) }
    var typePicker by rememberSaveable { mutableStateOf(false) }
    var modsOpen by rememberSaveable { mutableStateOf(false) }
    val i = state.inputs
    val spe = i.kind == StatKind.SPE
    // Stable per-row callbacks: rows get the id-taking function, not a fresh lambda each recomposition.
    val openLatest = rememberUpdatedState(onOpenPokemon)
    val openId = remember { { id: String -> openLatest.value(id) } }
    val pinId = remember(actions) { { id: String -> actions.onPin(id) } }
    val measurer = rememberTextMeasurer()
    val type = MaterialTheme.pokiType
    val name = nameStyle()
    val density = LocalDensity.current
    val pad = screenPadding()
    val sprite = LocalDenseTokens.current.listSprite
    val firstRow = state.entries.firstNotNullOfOrNull { (it as? SpeedEntry.Tier)?.row }
    val labels = firstRow?.labels ?: listOf("0 SP", "32 SP", "Max")
    val chars = diffChars(state.entries)
    val symbolDp = typeIconSide(ChipSize.Symbol.symbol).value
    val widths = remember(chars, type, density, state.roster, symbolDp) { measureWidths(measurer, type, name, density, chars, state.roster, symbolDp) }
    val pinned = state.pinned != null
    // The bottom bar's measured height: the list leaves room for it (and nothing when there is no bar).
    var barPx by remember { mutableIntStateOf(0) }
    val barShown = tierBarActions(i.teamMode, pinned, state.teams.isNotEmpty()).isNotEmpty()
    val barDp = if (barShown) with(density) { barPx.toDp() } else 0.dp
    val side = Modifier.padding(horizontal = pad)
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The You column only takes room while something is pinned; pinning may drop a column once (owner: fine).
        val spec = tableSpec((maxWidth - pad * 2).value, labels.size, widths.rank, widths.col, if (pinned) widths.you else 0f, widths.nameMin, sprite.value)
        val table = Table(spec, widths, labels, pinned)
        HelpInTopBar(SPEED_HELP)
        // Rows span the screen (their lines too); the controls take the side padding themselves.
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(bottom = barDp + Spacing.lg),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // The stat tabs stay in My team too (review: stuck on Speed); another stat leaves My team, which is Speed only.
                    StatPicker(
                        StatKind.entries.map { it.label }, StatKind.entries.map { "Rank by ${it.spoken}" }, i.kind.ordinal,
                        { actions.onKind(StatKind.entries[it]) },
                    )
                    Column(side.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        // A team is at most six rows, so it needs no search.
                        if (!i.teamMode) PixelSearchBar(i.query, actions::onQuery, "Search Pokémon", Modifier.fillMaxWidth())
                        val filters = tierFilters(i.kind, i.teamMode)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                            filters.forEach { f ->
                                when (f) {
                                    TierFilter.TYPES -> TypeFilterButton(i.types, { typePicker = true })
                                    TierFilter.MODIFIERS -> ModifiersButton(modifierSummary(i), if (filters.size > 1) Modifier.weight(1f) else Modifier) { modsOpen = true }
                                    TierFilter.MY_TEAM -> PixelFilterChip("My team", i.teamMode, { actions.onTeamMode(!i.teamMode) })
                                }
                            }
                        }
                    }
                }
            }
            if (i.teamMode) {
                // No team: the toggles would do nothing, so only the way to make one shows.
                if (state.teams.isEmpty()) item {
                    Box(side) {
                        EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.") {
                            PixelButton("New team", onOpenTeams, icon = PixelIcons.plus, spokenText = "Create a team")
                        }
                    }
                } else {
                    // Selection comes from the resolved team, so a deleted team never stays highlighted.
                    item { TeamPickerRow(state.teams, state.team?.id, actions::onTeam, side.padding(top = Spacing.sm, bottom = Spacing.sm)) }
                    // My team: the foe row sticks only while one is pinned.
                    if (pinned) stickyHeader {
                        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) { PinnedHeader(state, table) }
                    }
                    if (state.teamRows.isEmpty()) item {
                        Text("This team has no Pokémon yet.", side, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // A team may hold the same species twice: the second copy's key is "id#2".
                    val teamKeys = occurrenceKeys(state.teamRows.map { it.species.id }, "team:")
                    itemsIndexed(state.teamRows, key = { i, _ -> teamKeys[i] }) { _, r -> TeamSpeedRowView(r, openId) }
                }
            } else {
                stickyHeader {
                    // Opaque, so rows never show through; the column header, then the pinned You row under it.
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 4.dp)) {
                        // Trick Room forces turn order (slowest first), so the sort toggle then reads "Slowest first" and is off.
                        val forced = spe && i.trickRoom
                        ColumnHeader(table) { SortToggle(i.lowestFirst || forced, forced) { actions.onLowestFirst(!i.lowestFirst) } }
                        PinnedHeader(state, table)
                    }
                }
                if (state.entries.isEmpty()) item {
                    Box(side) { EmptyState(BittoPose.NoResults, "No Pokémon match", "Try a different name or clear a type filter.") }
                }
                var rank = 0
                val ranks = state.entries.map { if (it is SpeedEntry.Tier) ++rank else 0 }
                itemsIndexed(state.entries, key = { _, e -> if (e is SpeedEntry.Tier) e.row.species.id else "pinned" }) { idx, e ->
                    when (e) {
                        is SpeedEntry.Tier -> TierRow(e, ranks[idx], table, boosted = spe && weatherRush(e.row.species, i.weather), openId, pinId)
                        is SpeedEntry.Pinned -> PinnedMarker(e, table)
                    }
                }
            }
        }
        TiersBottomBar(
            state, onPick = { picker = true }, onAdjust = { adjust = true }, onUnpin = { actions.onPin(null) },
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { barPx = it.height },
        )
    }
    if (adjust && state.pinned != null) AdjustSheet(state, actions, onPick = { adjust = false; picker = true }, onDismiss = { adjust = false })
    // Saveable flags can come back after process death: only reopen a sheet that still has something to show.
    if (picker && state.roster.isNotEmpty()) PickerSheet(state.roster, { actions.onPin(it); picker = false }, { picker = false })
    // A Pokémon has at most two types, and the filter keeps those with all picked types. The filter is All Pokémon only.
    if (typePicker && !i.teamMode) TypePickerSheet(i.types, max = 2) { actions.onTypes(it); typePicker = false }
    if (modsOpen && spe) ModifiersSheet(state, actions) { modsOpen = false }
}

/** One table's geometry, shared by the header, the rows, the pinned row and the marker so every column lines up. */
private data class Table(val spec: TableSpec, val w: TableWidths, val labels: List<String>, val pinned: Boolean) {
    /** Indices of [labels] shown as columns: the last [TableSpec.valueCols]. */
    val shown: List<Int> get() = labels.indices.toList().takeLast(spec.valueCols)
}

internal val SPEED_HELP = HelpTopic(
    title = "Stat tiers",
    lines = listOf(
        "Every Pokémon's stat at level 50: with 0 SP, with 32 SP, and Max (32 SP and a +10% nature). On narrow screens only Max shows; TalkBack reads all three.",
        "Tap a Pokémon to open its page. Hold it to compare it as You.",
        "Compare Pokémon at the bottom picks one to compare; once one is pinned, the bar has Change, Adjust and Unpin.",
        "My team puts your team in Speed order against an opponent you pick (Foe). It is Speed only: pick another stat to leave it.",
        "The You column is yours minus that Pokémon (its Max). The arrow points up when yours is higher or faster and down when lower or slower.",
        "Green means yours moves first (or has more); red means it moves after (or has less). In Trick Room the slower Pokémon moves first, so a down arrow turns green and an up arrow red.",
        "A grey compare mark means a tie in one of the columns; the number beside it is the Max difference.",
        "Modifiers (Speed only): Sun, Rain, Sand and Snow double Chlorophyll, Swift Swim, Sand Rush and Slush Rush users, marked x2 by the name. Tailwind doubles everyone. Trick Room lets the slowest move first. Your Pokémon: Choice Scarf is x1.5, paralysis halves Speed, stages are -1, +1 and +2.",
        "Numbers are the final values with every modifier on. TalkBack also reads the unmodified one.",
        "Outspeeds X% counts the 50 most used Pokémon of the ladder at their most common Speed. Weather doubles those whose most used ability is its Speed ability; Tailwind is left out because it doubles everyone. Ties are counted on their own.",
    ),
    example = "Hold Garchomp, then open Modifiers and tap Choice Scarf: its Speed goes from 169 to 253, and the You column shows who it now outspeeds.",
)

/** The pinned row's tag: in My team the pin is the opponent, so it never reads "You". */
internal fun pinLabel(teamMode: Boolean) = if (teamMode) "Foe" else "You"

/** "Speed stage minus 1" / "plus 2": the chip shows only "-1" / "+2". */
internal fun stageSpoken(st: Int) = "Speed stage " + (if (st > 0) "plus $st" else "minus ${-st}")

private fun weatherLabel(w: Weather) = w.name.lowercase().replaceFirstChar { it.uppercase() }

private val StatKind.spoken get() = when (this) {
    StatKind.HP -> "HP"; StatKind.ATK -> "Attack"; StatKind.DEF -> "Defense"; StatKind.SPA -> "Special Attack"
    StatKind.SPD -> "Special Defense"; StatKind.SPE -> "Speed"; StatKind.BST -> "base stat total"
}

@Composable
private fun GroupLabel(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** "Modifiers: Rain · Scarf · +1 ⌄" in one compact control; the chips live in [ModifiersSheet]. */
@Composable
private fun ModifiersButton(summary: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val on = summary != "None"
    PixelSurface(
        modifier.semantics { contentDescription = "Modifiers: $summary. Change" }, shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (on) pick.content else c.onSurface, shadow = 2.dp, onClick = onClick, role = Role.Button, tileHeight = LocalDenseTokens.current.chipTile,
    ) {
        // UI audit A1: while a modifier is on it is the selection ink with its corner notch (not colour alone); gold is the primary button only.
        if (on) SelectedNotch(pick.notch)
        Row(
            Modifier.align(Alignment.CenterStart).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Modifiers", style = MaterialTheme.pokiType.label, maxLines = 1)
            Text(summary, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** Every Speed modifier: field (weather, Tailwind, Trick Room) for all rows and the pin; the pin's own Scarf, paralysis and stage. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModifiersSheet(state: SpeedUiState, actions: SpeedActions, onDismiss: () -> Unit) {
    val i = state.inputs
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelText("Modifiers", Modifier.semantics { heading() }, maxLines = 1)
            FieldChips(i, actions)
            if (state.pinned != null) PinChips(i.pin?.mods ?: SpeedMods(), actions, if (i.teamMode) "Opponent" else "Your Pokémon")
            else Text("Pin a Pokémon (hold its row) for Choice Scarf, paralysis and stages.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PixelButton("Done", onDismiss, Modifier.fillMaxWidth())
        }
    }
}

/** Field effects, for every row and the pin: weather (tap again to clear), Tailwind, Trick Room. Wraps instead of scrolling sideways. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldChips(i: SpeedInputs, actions: SpeedActions) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
) {
    GroupLabel("Field")
    Weather.entries.drop(1).forEach { w -> PixelFilterChip(weatherLabel(w), i.weather == w, { actions.onWeather(if (i.weather == w) Weather.NONE else w) }, leading = { FieldIcon(FieldIcons.of(w)!!) }) }
    if (i.teamMode) {
        PixelFilterChip("My Tailwind", i.myTailwind, { actions.onMyTailwind(!i.myTailwind) }, leading = { FieldIcon(FieldIcons.tailwind) })
        PixelFilterChip("Their Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) }, leading = { FieldIcon(FieldIcons.tailwind) })
    } else PixelFilterChip("Tailwind", i.tailwind, { actions.onTailwind(!i.tailwind) }, leading = { FieldIcon(FieldIcons.tailwind) })
    PixelFilterChip("Trick Room", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) }, leading = { FieldIcon(FieldIcons.trickRoom) })
}

/** The pin's own Speed modifiers: Choice Scarf, paralysis and one stage (tap the chosen stage again for 0). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinChips(m: SpeedMods, actions: SpeedActions, title: String) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
) {
    GroupLabel(title)
    PixelFilterChip("Choice Scarf", m.scarf, { actions.onPinMods(m.copy(scarf = !m.scarf)) }, leading = { ItemGlyph("choicescarf") })
    PixelFilterChip("Paralysis", m.paralyzed, { actions.onPinMods(m.copy(paralyzed = !m.paralyzed)) }, leading = { StatusIcon(Status.PARALYSIS) })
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

/** "▼ Highest first" as a small 48dp text toggle in the name column's header; [forced] (Trick Room) shows it fixed. */
@Composable
private fun SortToggle(lowest: Boolean, forced: Boolean, onToggle: () -> Unit) {
    val order = if (forced) "slowest first, fixed by Trick Room" else if (lowest) "lowest first, tap to flip" else "highest first, tap to flip"
    // Arrow plus the short word "Rank", which always fits; the full order is in the description.
    Row(
        Modifier.heightIn(min = 48.dp)
            .pixelClickable(enabled = !forced, role = Role.Button, onClickLabel = if (lowest) "Show highest first" else "Show lowest first", onClick = onToggle)
            .semantics { contentDescription = "Sorted $order" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PixelIcon(if (lowest) PixelIcons.arrowUp else PixelIcons.arrowDown, null)
        Text("Rank", Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.label, maxLines = 1, softWrap = false)
    }
}

/** Summary of the pinned config, so the compared number is never ambiguous: "Garchomp · 32 SP · +10% · Scarf → 253". */
internal fun pinSummary(name: String, kind: StatKind, pin: PinConfig, value: Int, rush: Weather? = null): String =
    (listOf(name) + pinConfigParts(kind, pin, rush)).joinToString(" · ") + " → $value"

/** "32 SP", "+10%", stage, "Scarf", "Para", "Rain x2": the pin's set-up without its name. */
internal fun pinConfigParts(kind: StatKind, pin: PinConfig, rush: Weather? = null): List<String> {
    val m = pin.mods
    return buildList {
        if (kind != StatKind.BST) add("${pin.sp} SP")
        if (kind.hasNature && pin.nature != SpeedNature.NEUTRAL) add(pin.nature.label)
        if (kind == StatKind.SPE) {
            if (m.stage != 0) add(if (m.stage > 0) "+${m.stage}" else "${m.stage}")
            if (m.scarf) add("Scarf")
            if (m.paralyzed) add("Para")
            if (rush != null) add("${weatherLabel(rush)} x2")
        }
    }
}

/** The pin's weather doubling, for its summary; null when none applies. */
private val SpeedUiState.pinRush: Weather?
    get() = inputs.weather.takeIf { inputs.kind == StatKind.SPE && pinned != null && weatherRush(pinned, it) }

/** "Outspeeds 71% of top 50 · Ladder": the source in a word (usageTag); the Adjust sheet has the full source line. */
private val SpeedUiState.metaLine: String?
    get() = meta?.let { metaSpeedText(it, inputs.trickRoom) + usageTag(usage)?.let { t -> " · $t" }.orEmpty() }

/** The rank slot, the sprite and the name block's start: shared by every row kind so the columns line up. */
@Composable
private fun RowShell(
    table: Table, modifier: Modifier, edge: Color?, rank: @Composable () -> Unit, sprite: @Composable () -> Unit,
    name: @Composable () -> Unit, cells: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (edge != null) Modifier.drawBehind { drawRect(edge, size = Size(3.dp.toPx(), size.height)) } else Modifier)
            .padding(horizontal = screenPadding() + T_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (table.spec.showRank) {
            Box(Modifier.width(table.w.rank.dp), contentAlignment = Alignment.CenterEnd) { rank() }
            Spacer(Modifier.width(T_COL_GAP.dp))
        }
        Box(Modifier.width(LocalDenseTokens.current.listSprite), contentAlignment = Alignment.Center) { sprite() }
        Spacer(Modifier.width(T_SPRITE_GAP.dp))
        Box(Modifier.weight(1f)) { name() }
        Spacer(Modifier.width(T_NAME_GAP.dp))
        cells()
    }
}

/** The sticky header row: column names right-aligned over their columns, a hairline under it; the sort toggle over the names. */
@Composable
private fun ColumnHeader(table: Table, lead: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    RowShell(
        table,
        Modifier.heightIn(min = 40.dp).rowLine(line), // the sort toggle keeps its own 48dp target
        edge = null, rank = { Caption("#", Modifier.clearAndSetSemantics {}) }, sprite = {}, name = { lead() },
        cells = {
            // The captions are read with each row's values, so TalkBack skips them here.
            Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                table.shown.forEach { idx ->
                    Caption(table.labels[idx], Modifier.width(table.w.col.dp))
                    Spacer(Modifier.width(T_COL_GAP.dp))
                }
                if (table.pinned) Box(Modifier.width(table.w.you.dp), contentAlignment = Alignment.CenterEnd) { Caption("You") }
            }
        },
    )
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1)

/** One row per Pokémon: rank, sprite, name over its type chips, the shown benchmarks (Max bold) and the You difference. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun TierRow(e: SpeedEntry.Tier, rank: Int, table: Table, boosted: Boolean, onOpen: (String) -> Unit, onPin: (String) -> Unit) {
    val r = e.row
    val s = r.species
    val vals = r.shownValues
    val order = e.vsPinned
    val diff = e.diff?.takeIf { order != null }
    val spoken = tierSpoken(e, boosted) + (if (order != null && diff != null) " " + diffSpoken(diff, order, r.kind, e.tie) else "")
    val valueColor = if (boosted) MaterialTheme.colorScheme.primary else Color.Unspecified
    RowShell(
        table,
        Modifier.heightIn(min = LocalDenseTokens.current.spriteRowMin).rowLine(MaterialTheme.colorScheme.outlineVariant)
            .combinedClickable(role = Role.Button, onClickLabel = "Open ${displayName(s)}", onLongClickLabel = "Compare as You", onLongClick = { onPin(s.id) }, onClick = { onOpen(s.id) })
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        edge = null,
        rank = { Text("$rank", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) },
        sprite = { SpriteSlot(s.spriteId, s.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null, peekable = false) }, // long press: Compare as You
        name = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // One line; a longer name keeps its start and its form ("Mega C…izard X"), never cut mid-word onto a second line.
                    Text(displayName(s), Modifier.weight(1f, fill = false).realName(displayName(s)), style = nameStyle(), maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis)
                    if (boosted) BoostMark()
                }
                // The 16dp type symbols on one line; the name block is sized to hold the widest pair, so the row never grows
                // (types are also read by TalkBack).
                Row(
                    Modifier.fillMaxWidth().clipToBounds().wrapContentWidth(Alignment.Start, unbounded = true),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) { s.types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
            }
        },
        cells = {
            table.shown.forEach { idx ->
                Value(vals[idx], table.w.col, bold = idx == vals.lastIndex, color = valueColor)
                Spacer(Modifier.width(T_COL_GAP.dp))
            }
            if (table.pinned) Box(Modifier.width(table.w.you.dp), contentAlignment = Alignment.CenterEnd) {
                if (order != null && diff != null) DiffCell(diff, order)
            }
        },
    )
}

/** "x2" by the name of a row its weather ability doubles, on a neutral tile (gold is only selection); its values are in the accent colour (help explains both). */
@Composable
private fun BoostMark() = Text(
    "x2", Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 4.dp),
    style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
)

@Composable
private fun Value(v: Int, widthDp: Float, bold: Boolean, color: Color = Color.Unspecified) = Text(
    v.toString(), Modifier.width(widthDp.dp), style = MaterialTheme.pokiType.numberDense, color = color, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
    fontWeight = if (bold) FontWeight.Bold else null,
)

/** What TalkBack reads for a row: name, types, every benchmark (hidden columns too) and, when modified, the unmodified value. */
internal fun tierSpoken(e: SpeedEntry.Tier, boosted: Boolean): String {
    val r = e.row
    val values = r.labels.zip(r.shownValues).joinToString(", ") { (l, v) -> "$l $v" }
    val base = if (r.shown != r.raw) " Unmodified ${r.rawValues.last()}." else ""
    val mark = if (boosted) " Doubled by its weather ability." else ""
    return "${displayName(r.species)}, ${r.species.types.joinToString(" and ")}. ${r.kind.label}: $values.$mark$base"
}

/**
 * Characters the You column reserves: the widest difference shown, at least 4 ("+120" / "-210"), so a pin with ordinary values
 * never changes the columns and a "+1014" is never clipped.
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

/**
 * One line: arrow by the sign (up: yours is higher or faster), colour by the verdict (green: yours moves first or has more; red:
 * after or less), so in Trick Room a down arrow is green. A tie on any column shows the grey compare mark with the Max difference,
 * or the word "Tie" when Max ties too.
 */
@Composable
private fun DiffCell(diff: Int, order: Order) {
    val c = when (order) {
        Order.FIRST -> MaterialTheme.pokiColors.success
        Order.LAST -> MaterialTheme.colorScheme.error
        Order.TIE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(if (order == Order.TIE) PixelIcons.compare else if (diff > 0) PixelIcons.arrowUp else PixelIcons.arrowDown, null, tint = c)
        Text(if (order == Order.TIE && diff == 0) "Tie" else signedDiff(diff), style = MaterialTheme.pokiType.numberDense, color = c, maxLines = 1, softWrap = false)
    }
}

/**
 * The sticky "You" row, styled as a table row with an accent edge: "You" in the rank slot, sprite, name over the meta line and the
 * value in the Max column. It shows only while something is pinned; Compare, Change, Adjust and Unpin are in the bottom bar.
 */
@Composable
private fun PinnedHeader(state: SpeedUiState, table: Table) {
    val pin = state.inputs.pin
    val sp = state.pinned
    if (pin == null || sp == null) return
    val c = MaterialTheme.colorScheme
    val summary = pinSummary(displayName(sp), state.inputs.kind, pin, state.pinnedValue, state.pinRush)
    val second = state.metaLine ?: pinConfigParts(state.inputs.kind, pin, state.pinRush).joinToString(" · ")
    RowShell(
        table,
        // Polite live region: a long-press pin (or any change to it) is read out without moving focus.
        Modifier.heightIn(min = LocalDenseTokens.current.spriteRowMin).background(c.surfaceContainerHigh)
            .semantics(mergeDescendants = true) {
                contentDescription = (if (state.inputs.teamMode) "Opponent" else "Yours") + ": $summary. ${state.metaLine ?: ""}"; liveRegion = LiveRegionMode.Polite
            },
        edge = c.primary,
        rank = { Text(pinLabel(state.inputs.teamMode), style = MaterialTheme.pokiType.label, color = c.primary, maxLines = 1) },
        sprite = { SpriteSlot(sp.spriteId, sp.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null) },
        name = {
            Column {
                Text(displayName(sp), Modifier.realName(displayName(sp)), style = nameStyle(), maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis)
                if (second.isNotBlank()) Text(second, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        cells = {
            // The value sits under the Max column; the hidden columns' room stays empty so it lines up.
            val before = table.shown.size - 1
            if (before > 0) Spacer(Modifier.width((before * (table.w.col + T_COL_GAP)).dp))
            Value(state.pinnedValue, table.w.col, bold = true)
            Spacer(Modifier.width(T_COL_GAP.dp))
            Spacer(Modifier.width(table.w.you.dp)) // the You cell stays empty
        },
    )
}

/** Where yours sits in the list: a slim accent line with its value in the Max column (not a control; Adjust is on the sticky row). */
@Composable
private fun PinnedMarker(e: SpeedEntry.Pinned, table: Table) {
    val c = MaterialTheme.colorScheme
    RowShell(
        table,
        Modifier.heightIn(min = 32.dp).background(c.surfaceContainerHigh).semantics(mergeDescendants = true) {
            contentDescription = "Yours here: ${displayName(e.species)}, ${e.kind.label} ${e.value}"
        },
        edge = c.primary,
        rank = { Text("You", style = MaterialTheme.pokiType.label, color = c.primary, maxLines = 1) },
        sprite = {},
        name = { Text(displayName(e.species), Modifier.realName(displayName(e.species)), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis) },
        cells = {
            val before = table.shown.size - 1
            if (before > 0) Spacer(Modifier.width((before * (table.w.col + T_COL_GAP)).dp))
            Value(e.value, table.w.col, bold = true, color = c.primary)
            Spacer(Modifier.width((T_COL_GAP + table.w.you).dp))
        },
    )
}

@Composable
private fun TeamSpeedRowView(r: TeamSpeedRow, onOpen: (String) -> Unit) {
    val s = r.species
    Row(
        Modifier.fillMaxWidth().heightIn(min = LocalDenseTokens.current.spriteRowMin).rowLine(MaterialTheme.colorScheme.outlineVariant).pixelClickable(role = Role.Button, onClickLabel = "Open ${displayName(s)}") { onOpen(s.id) }
            .semantics(mergeDescendants = true) { contentDescription = teamRowSpoken(r) }.padding(horizontal = screenPadding() + T_PAD.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayName(s), Modifier.realName(displayName(s)), style = nameStyle(), maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis)
            val note = listOfNotNull(r.order?.let { speedVerdict(it) }, "Choice Scarf".takeIf { r.scarf }).joinToString(" · ")
            if (note.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                r.order?.let { PixelIcon(verdictIcon(it), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(note, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(r.speed.toString(), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun verdictIcon(o: Order) = when (o) {
    Order.TIE -> PixelIcons.compare
    Order.FIRST -> PixelIcons.bolt
    Order.LAST -> PixelIcons.clock
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AdjustSheet(state: SpeedUiState, actions: SpeedActions, onPick: () -> Unit, onDismiss: () -> Unit) {
    val pin = state.inputs.pin ?: return
    val sp = state.pinned ?: return
    val kind = state.inputs.kind
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(displayName(sp), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(pinSummary(displayName(sp), kind, pin, state.pinnedValue, state.pinRush), style = MaterialTheme.pokiType.numberDense)
            if (kind != StatKind.BST) SpSlider("SP", pin.sp, actions::onPinSp)
            if (kind.hasNature) SegmentedControl(SpeedNature.entries.map { it.label }, pin.nature.ordinal, { actions.onPinNature(SpeedNature.entries[it]) }, Modifier.fillMaxWidth())
            val meta = state.meta
            val usage = state.usage
            if (meta != null && usage?.format != null) {
                Text(metaSpeedText(meta, state.inputs.trickRoom), style = MaterialTheme.pokiType.body)
                BestSourceLine(usage)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Change", onPick, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelButton("Unpin", { actions.onPin(null); onDismiss() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSheet(roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    PickerDialog("Choose Pokémon", onDismiss) {
        PixelSearchBar(query, { query = it }, "Search Pokémon", Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            items(shown, key = { it.id }) { s ->
                PokemonListRow(s.num, displayName(s), s.types, s.spriteId, onClick = { onPick(s.id) })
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
