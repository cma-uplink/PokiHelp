package app.pokihelp.feature.speed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.NothingSelected
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.occurrenceKeys
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.icon
import app.pokihelp.feature.calc.previewCalcData
import app.pokihelp.feature.home.recentTeams
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.ListDetailPanes
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.PaneLayout
import app.pokihelp.ui.Routes
import app.pokihelp.ui.mayShowPageBeside
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun SpeedScreen(
    data: GameData, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onProGo: (String) -> Unit = {},
    onOpenPokemon: (String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: SpeedViewModel = viewModel(
        key = "speed",
        factory = viewModelFactory {
            initializer {
                // "Outspeeds X% of the top 50" reads live sets once the top 50 are held, else the Smogon file.
                val recent = combine(container.teams.teams, container.teamHistory.editedAt) { s, at -> s.copy(teams = recentTeams(s.teams, at)) }
                // Not keyed by the data version: new game data keeps the pin and the modifiers.
                val games = container.repository.data.filterNotNull()
                SpeedViewModel(
                    data, recent, games.flatMapLatest { container.meta.speedUsageFlow(it, META_SPEED_TOP) }, container.preferences.format, createSavedStateHandle(),
                    loadSets = { d -> loadWhenRanked(container.meta, container.appScope, container.repository.data.value ?: data, d, META_SPEED_TOP) }, games = games,
                )
            }
        },
    )
    // The top-50 load waits only while this screen is started: a tool left on the back stack never starts it later.
    LifecycleStartEffect(vm) { vm.onScreen(true); onStopOrDispose { vm.onScreen(false) } }
    val state by vm.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize()) {
        if (PRO_MODE_READY) ProSwitchBar(Routes.SPEED, onProGo) // P11
        SpeedContent(state, data, vm, Modifier.weight(1f), onOpenTeams = onOpenTeams, onOpenPokemon = onOpenPokemon)
    }
}

/** The list beside the open settings on a tablet, and the least those settings need. */
private val LIST_PANE = 680.dp
private val SIDE_PANE = 360.dp

/** Stat select width at normal and at large text. */
private val STAT_WIDTH = 136.dp
private val STAT_WIDTH_LARGE = 128.dp

@Composable
fun SpeedContent(
    state: SpeedUiState, data: GameData, actions: SpeedActions, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onOpenPokemon: (String) -> Unit = {},
) {
    HelpInTopBar(SPEED_HELP)
    var picker by rememberSaveable { mutableStateOf(false) }
    var adjust by rememberSaveable { mutableStateOf(false) }
    var modsOpen by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val beside = mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current) && maxWidth >= LIST_PANE + SIDE_PANE
        if (beside) ListDetailPanes(PaneLayout(true, LIST_PANE), maxWidth, {
            TierList(state, actions, onOpenTeams, onOpenPokemon, bar = false, onPick = { picker = true }, onAdjust = {}, onModifiers = { modsOpen = true })
        }) { PinPane(state, actions) { picker = true } }
        else TierList(state, actions, onOpenTeams, onOpenPokemon, bar = true, onPick = { picker = true }, onAdjust = { adjust = true }, onModifiers = { modsOpen = true })
        if (adjust && state.pinned != null && !beside) AdjustSheet(state, actions) { adjust = false }
        val megaTypes = remember(data) { megaTypesByItem(data.species) }
        if (picker && state.roster.isNotEmpty()) ChoosePokemon(
            state, megaTypes, data, actions, onSpread = if (state.inputs.teamMode && !beside) ({ picker = false; adjust = true }) else null, onDismiss = { picker = false },
        )
        if (modsOpen && state.inputs.kind == StatKind.SPE) ModifiersSheet(state, actions) { modsOpen = false }
    }
}

/** The page itself: which stat, whose table, what counts, then the rows and the bar under them. */
@Composable
private fun TierList(
    state: SpeedUiState, actions: SpeedActions, onOpenTeams: () -> Unit, onOpenPokemon: (String) -> Unit, bar: Boolean,
    onPick: () -> Unit, onAdjust: () -> Unit, onModifiers: () -> Unit,
) {
    val i = state.inputs
    val spe = i.kind == StatKind.SPE
    val pinned = state.pinned != null
    var stats by rememberSaveable { mutableStateOf(false) }
    var types by rememberSaveable { mutableStateOf(false) }
    var teams by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf(i.query.isNotEmpty()) }
    // Stable per-row callbacks: rows get the id-taking function, not a fresh lambda each recomposition.
    val openLatest = rememberUpdatedState(onOpenPokemon)
    val openId = remember { { id: String -> openLatest.value(id) } }
    val pinId = remember(actions) { { id: String -> actions.onPin(id) } }
    val cols = tierColumns(i.kind, pinned, remember(state.entries) { diffChars(state.entries) })
    val side = Modifier.padding(horizontal = screenPadding())
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(side.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SelectRow("Rank by", i.kind.spoken, { stats = true }, Modifier.width(if (isLargeText()) STAT_WIDTH_LARGE else STAT_WIDTH), labelShown = false)
                SegmentedControl(
                    listOf("All", "My team"), if (i.teamMode) 1 else 0,
                    // A second tap on My team, or holding it, chooses the team.
                    { if (it == 1 && i.teamMode && state.teams.size > 1) teams = true else actions.onTeamMode(it == 1) },
                    Modifier.weight(1f), allowStack = false,
                    onHold = if (state.teams.size > 1) ({ if (it == 1) teams = true }) else null, holdLabel = "Choose the team",
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (spe) SelectRow("Modifiers", modifierSummary(i), onModifiers, Modifier.weight(1f))
                else if (!i.teamMode) PixelSearchBar(i.query, actions::onQuery, "Search Pokémon", Modifier.weight(1f))
                // The glyph is 18 high here, smaller than in a top bar.
                if (spe && !i.teamMode) Box(
                    Modifier.size(48.dp).pixelClickable(role = Role.Button) { if (search) actions.onQuery(""); search = !search }
                        .semantics { contentDescription = if (search) "Close the search" else "Search Pokémon" },
                    contentAlignment = Alignment.CenterEnd,
                ) { PixelGlyph(Glyphs.search, 18.dp, Modifier.padding(end = 3.dp)) }
            }
            if (spe && !i.teamMode && search) PixelSearchBar(i.query, actions::onQuery, "Search Pokémon", Modifier.fillMaxWidth())
        }
        if (i.teamMode) LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = Spacing.lg)) { teamRows(state, side, openId, onOpenTeams, onPick) }
        else {
            TierHead(i, cols) { actions.onVersus32(!i.versus32) }
            LazyColumn(Modifier.weight(1f)) {
                if (state.entries.isEmpty()) item { EmptyState(BittoPose.NoResults, "No Pokémon match", "Try a different name or clear a type filter.", side) }
                items(state.entries, key = { it.row.species.id }) { e ->
                    val s = e.row.species
                    TierRow(e, cols, s.id == state.pinned?.id, boosted = spe && fieldRush(s, i.weather, i.electric), openId, pinId)
                }
            }
        }
        if (bar) TiersBottomBar(state, onPick, onAdjust) { actions.onPin(null) }
    }
    if (stats) StatDialog(i, actions, onTypes = { stats = false; types = true }) { stats = false }
    // A Pokémon has at most two types, and the filter keeps those with all picked types.
    if (types && !i.teamMode) TypePickerSheet(i.types, max = 2) { actions.onTypes(it); types = false }
    if (teams) ActionSheet("Choose team", state.teams.map { t -> choiceAction(teamLabel(t.name), t.id == state.team?.id) { actions.onTeam(t.id); actions.onTeamMode(true) } }) { teams = false }
}

/** My team in Speed order against one foe, from its real builds. */
private fun LazyListScope.teamRows(state: SpeedUiState, side: Modifier, onOpen: (String) -> Unit, onOpenTeams: () -> Unit, onPick: () -> Unit) {
    if (state.teams.isEmpty()) {
        item {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.", side) {
                PixelButton("New team", onOpenTeams, icon = PixelIcons.plus, spokenText = "Create a team")
            }
        }
        return
    }
    item(key = "foe") {
        val foe = state.pinned
        val pin = state.inputs.pin
        SelectRow(
            "Against",
            if (foe == null || pin == null) "Choose a Pokémon" else (listOf(displayName(foe)) + pinConfigParts(StatKind.SPE, pin) + "${state.pinnedValue}").joinToString(" · "),
            onPick, side.padding(top = Spacing.sm, bottom = Spacing.xs), empty = foe == null, leadingWidth = 32.dp,
            leading = foe?.let { f -> { SpriteSlot(f.spriteId, f.types.first(), 32.dp, contentDescription = null) } },
        )
    }
    if (state.teamRows.isEmpty()) item(key = "none") {
        Text("This team has no Pokémon yet.", side.padding(top = Spacing.md), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    // A team may hold the same species twice: the second copy's key is "id#2".
    val keys = occurrenceKeys(state.teamRows.map { it.species.id }, "team:")
    itemsIndexed(state.teamRows, key = { n, _ -> keys[n] }) { _, r -> Box(side) { TeamSpeedLine(r, onOpen) } }
    movesFirstLine(state.teamRows)?.let { line ->
        item(key = "first") { Text(line, side.padding(top = Spacing.md), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** On a tablet: the pinned Pokémon with its spread and the modifiers open beside the table, instead of the bar and the two sheets. */
@Composable
private fun PinPane(state: SpeedUiState, actions: SpeedActions, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val pin = state.pinned
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl, vertical = Spacing.md)) {
        if (pin == null) {
            NothingSelected("Choose a Pokémon to compare it with the table.", Modifier.height(240.dp))
            PixelButton("Compare Pokémon", onPick, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(pin.spriteId, pin.types.first(), 48.dp, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(displayName(pin), Modifier.semantics { heading() }, style = t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    state.pinnedRank?.let { Text("Rank $it of ${state.roster.size}", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                PixelButton("Change", onPick, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change the compared Pokémon")
                PixelButton("Unpin", { actions.onPin(null) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Unpin ${displayName(pin)}")
            }
            SectionLabel("Adjust", Modifier.padding(top = Spacing.md))
            AdjustControls(state, actions)
        }
        if (state.inputs.kind == StatKind.SPE) {
            SectionLabel("Modifiers", Modifier.padding(top = Spacing.md))
            ModifierControls(state.inputs, actions)
        }
    }
}

internal val SPEED_HELP = HelpTopic(
    title = "Stat tiers",
    lines = listOf(
        "Every Pokémon's stat at level 50: with 0 SP, with 32 SP, and Max (32 SP and a +10% nature). Equal values share a rank.",
        "Tap a Pokémon to open its page. Hold it to compare it as You.",
        "Compare Pokémon at the bottom picks one to compare; once one is pinned, the bar has Change, Adjust and Unpin.",
        "The You column is yours minus that Pokémon's Max. Tap You to compare with 32 SP instead.",
        "Green means yours moves first (or has more); red means it moves after (or has less); = is a tie. In Trick Room the slower Pokémon moves first, so a minus turns green.",
        "Modifiers (Speed only) count for every Pokémon. Sun, Rain, Sand, Snow and Electric Terrain double the ones with a matching Speed ability, marked x2 by the name. More has Trick Room.",
        "Adjust sets the nature and Stat Points of yours. Only Garchomp, or whoever is pinned, gives it alone a Choice Scarf, paralysis or a stage, and shows how many of the top 50 it outspeeds.",
        "Outspeeds X% counts the 50 most used Pokémon of the ladder at their most common Speed. Weather doubles those whose most used ability is its Speed ability; Tailwind is left out because it doubles everyone. Ties are counted on their own.",
        "My team puts your team in Speed order against one Pokémon. Hold My team to choose the team. It is Speed only: pick another stat to leave it.",
        "Rank by also turns the order and filters by type.",
    ),
    example = "Hold Garchomp, tap Adjust, open Only Garchomp and switch on Choice Scarf: its Speed goes from 169 to 253, and the You column shows who it now outspeeds.",
)

private val previewInputs = SpeedInputs(pin = PinConfig("garchomp", 32, SpeedNature.PLUS, SpeedMods(tailwind = true)))

@Preview(showBackground = true, heightDp = 900) @Composable private fun SpeedLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SpeedContent(buildSpeedState(previewCalcData, previewInputs), previewCalcData, object : SpeedActions {}) } }
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun SpeedDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SpeedContent(buildSpeedState(previewCalcData, previewInputs), previewCalcData, object : SpeedActions {}) } }
@Preview(showBackground = true, heightDp = 600) @Composable private fun SpeedEmptyLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SpeedContent(buildSpeedState(previewCalcData, SpeedInputs(query = "zzz")), previewCalcData, object : SpeedActions {}) } }
