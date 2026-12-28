package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import app.pokihelp.core.designsystem.components.PixelDivider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.displayName
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue




import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.HelpInTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProItemTable
import app.pokihelp.feature.promode.ProResultCard
import app.pokihelp.feature.promode.ProStatsTable
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.ui.Routes
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import kotlinx.coroutines.channels.ReceiveChannel
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent

@Composable
fun CalcScreen(
    data: GameData, attackerRequests: Flow<String>, attackerSets: Flow<Side>, snackbar: SnackbarHostState, onMessage: (String) -> Unit,
    appScope: CoroutineScope, // outlives this screen, so Undo still works after leaving Calc
    modifier: Modifier = Modifier, onSpeedTiers: () -> Unit = {}, onCounters: () -> Unit = {},
    matchups: ReceiveChannel<CalcInputs>? = null, // Vs the meta's "Open in calc": a whole matchup
    onOpenTool: (String) -> Unit = {},            // a pro tool's route
    onProGo: (String) -> Unit = {},               // the pro switch bar's route
    // The app's owner (PokiHelpAppUi passes the activity's), so the Calc tab and a pushed Calc share one calc; null: this entry's own.
    vmOwner: ViewModelStoreOwner? = null,
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Calc tab tapped again
) {
    val container = LocalAppContainer.current
    val owner = vmOwner ?: checkNotNull(LocalViewModelStoreOwner.current) { "CalcScreen needs a ViewModelStoreOwner" }
    val vm: CalcViewModel = remember(owner, data) {
        calcViewModelIn(owner, data) {
            val p = container.preferences
            // Meta sets and "Outspeeds X% of the top 50" read live sets once the top 50 are held, else the Smogon file.
            CalcViewModel(
                data, p.format, p.lastCalc, p::setLastCalc, p.savedCalcs, p::updateSavedCalcs, p.calcHistory, p::updateCalcHistory,
                usage = container.meta.speedUsageFlow(data, META_SPEED_TOP), // live as soon as ranks show, not once all 50 sets are held
                loadSets = { d -> loadWhenRanked(container.meta, container.appScope, data, d, META_SPEED_TOP) },
                blocks = container.blocks.state.map { it.blocks.toSet() },
            )
        }
    }
    // The top-50 load waits only while this screen is started: a calc left on the back stack never starts it later.
    LifecycleStartEffect(vm) { vm.onScreen(true); onStopOrDispose { vm.onScreen(false) } }
    val state by vm.state.collectAsStateWithLifecycle()
    // "Open in calc" from the detail screen. The VM ignores species until its saved format has loaded,
    // so wait for the first state; the calc's own roster rules still apply.
    LaunchedEffect(vm, attackerRequests) {
        vm.state.first { it != null }
        attackerRequests.collect { vm.onSpecies(CalcSide.ATTACKER, it) }
    }
    LaunchedEffect(vm, attackerSets) {
        vm.state.first { it != null }
        attackerSets.collect { vm.onAttackerSide(it) }
    }
    LaunchedEffect(vm, matchups) {
        if (matchups == null) return@LaunchedEffect
        vm.state.first { it != null }
        for (inputs in matchups) vm.onLoad(inputs)
    }
    LaunchedEffect(vm) { vm.messages.collect(onMessage) }
    val saved by vm.saved.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val teams by remember(container) { container.teams.teams.map { it.teams } }.collectAsStateWithLifecycle(emptyList())
    // Optimize vs meta's Top N: the team page's saved choice (one value app-wide).
    val foeCount by remember(container) { container.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    val teamPicks = remember(teams, data) {
        val r = Rosters.of(data)
        mapOf(CalcSide.ATTACKER to calcTeamPicks(data, teams, true, r.attackers), CalcSide.DEFENDER to calcTeamPicks(data, teams, false, r.calc))
    }
    // Item 31: "Clear" on the recent list and "Clear all" on the field offer Undo instead of a silent wipe. The snackbar runs
    // in the app's scope, like the saved-calc Undo, so it still works after leaving Calc.
    val undoable = remember(vm, snackbar, appScope) {
        object : CalcActions by vm {
            override fun onClearHistory() = vm.clearHistory { cleared ->
                appScope.launch {
                    val r = snackbar.showSnackbar("Recent calcs cleared", actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed && !vm.undoClearHistory(cleared)) snackbar.showSnackbar(SAVE_CALC_FAILED)
                }
            }
            override fun onClearField() {
                val before = vm.clearFieldForUndo() ?: return
                appScope.launch {
                    if (snackbar.showSnackbar("Field cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.undoClearField(before)
                }
            }
        }
    }
    Column(modifier.fillMaxSize()) {
      if (PRO_MODE_READY) ProSwitchBar(Routes.CALC, onProGo) // P11
      state?.let {
        CalcContent(
            // Pro mode: Tiers opens the way the switch bar does, so Calc and Tiers stay separate tools with their own state.
            it, undoable, Modifier.weight(1f), onSpeedTiers = if (LocalProMode.current) ({ onProGo(Routes.SPEED) }) else onSpeedTiers, onCounters = onCounters, saved = saved, history = history,
            onOpenTool = onOpenTool, prepReady = PREP_READY,
            onOpenOptimizer = if (PREP_READY) ({ onOpenTool(Routes.optimizer()) }) else null,
            teamPicks = teamPicks, scrollToTop = scrollToTop,
            foeCount = foeCount, onFoeCount = { n -> appScope.launch { container.preferences.setTeamFoeCount(n) } },
            onDeleteSaved = { row ->
                vm.deleteSaved(row.id) { entry, index ->
                    appScope.launch {
                        val r = snackbar.showResult("Saved calc deleted", ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed && !vm.restoreSaved(entry, index)) snackbar.showResult(SAVE_CALC_FAILED, ResultKind.Failure)
                    }
                }
            },
        )
      }
    }
}

private enum class Picker { ATTACKER, DEFENDER, MOVE, FOE2, ALLY }

/** What the overlay at the top of the Damage tab shows: the short verdict, and under it the side switch. */
internal data class PinState(val verdict: Boolean, val switch: Boolean)

/**
 * Edges are in scroll-content pixels. The verdict pins once the whole hero has left the top; the switch pins under it once the
 * in-flow switch would sit behind the pinned verdict. Pro never pins (Q30).
 */
internal fun pinState(scrollPx: Int, heroBottomPx: Int, switchTopPx: Int, pinnedVerdictPx: Int, pro: Boolean): PinState {
    if (pro) return PinState(false, false)
    val verdict = scrollPx >= heroBottomPx
    return PinState(verdict, verdict && scrollPx + pinnedVerdictPx >= switchTopPx)
}

@Composable
fun CalcContent(
    state: CalcUiState,
    actions: CalcActions,
    modifier: Modifier = Modifier,
    fieldOpen: Boolean = false,
    onSpeedTiers: () -> Unit = {},
    onCounters: () -> Unit = {},
    saved: List<SavedCalcRow> = emptyList(),
    history: List<SavedCalcRow> = emptyList(),
    onDeleteSaved: (SavedCalcRow) -> Unit = {},
    initialTool: CalcTool = CalcTool.DAMAGE,
    initialSide: CalcSide = CalcSide.ATTACKER,
    onOpenTool: (String) -> Unit = {},           // a pro tool's route
    prepReady: Boolean = PREP_READY,             // the prep tools (Optimize SP, Vs the meta, KO odds) show in the Pro tools sheet
    onOpenOptimizer: (() -> Unit)? = null,       // Reverse calc's "Open Spread optimizer"; null hides it
    teamPicks: Map<CalcSide, List<Pair<TeamPick, Side>>> = emptyMap(), // the Pokémon pickers' "From your teams" (item 30)
    scrollToTop: Flow<Unit> = emptyFlow(),       // item 24: the Calc tab tapped again
    foeCount: Int = TEAM_FOE_COUNT_DEFAULT,       // Optimize vs meta's Top N (the team page's saved choice)
    onFoeCount: (Int) -> Unit = {},
    vsMetaInitiallyOpen: Boolean = false,
) {
    var vsMetaOpen by rememberSaveable { mutableStateOf(vsMetaInitiallyOpen) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    var side by rememberSaveable { mutableStateOf(initialSide) }
    val tabMotion = rememberTabMotion(tool.ordinal)
    // Every tool's blocks take this, so the open tool steps in under the fixed tools row (the tab-content wrapper, item 11).
    val card = Modifier.tabContent(tabMotion).padding(horizontal = screenPadding())
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    ScrollToTopOn(scrollToTop, scroll)
    val pro = LocalProMode.current // spec 8.10: result as one row with the rolls, a stats table, the item strip as a table
    val reduced = rememberReducedMotion()
    // A new tool starts at its top, not wherever the last one was scrolled to.
    fun open(t: CalcTool) {
        if (t != tool) scope.launch { scroll.scrollTo(0) }
        tool = t
    }
    var proOpen by rememberSaveable { mutableStateOf(false) }
    // Edges of the hero and the in-flow switch, in the scrolling column's own pixels; far away until they are placed.
    var heroBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
    var switchTop by remember { mutableIntStateOf(Int.MAX_VALUE) }
    // Seeded at the pinned verdict's usual height (80 dp minimum + 4 dp top) so the switch doesn't jump on its first layout.
    val density = LocalDensity.current
    var verdictPx by remember { mutableIntStateOf(with(density) { 84.dp.roundToPx() }) }
    val pin by remember(pro) { derivedStateOf { pinState(scroll.value, heroBottom, switchTop, verdictPx, pro) } }
    val showPin = tool == CalcTool.DAMAGE && !pro
    val onSelectSide: (CalcSide) -> Unit = { side = it }
    val onChangePokemon: (CalcSide) -> Unit = { picker = if (it == CalcSide.ATTACKER) Picker.ATTACKER else Picker.DEFENDER }
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().swipeTabs(CalcTool.entries.size, tool.ordinal, { open(CalcTool.entries[it]) }, motion = tabMotion).verticalScroll(scroll).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ToolsRow(tool, ::open, { proOpen = true }, prepReady)
            when (tool) {
                CalcTool.REVERSE -> ReverseTab(state, actions, card, onOpenOptimizer)
                CalcTool.SAVED -> SavedTab(saved, history, { actions.onLoad(it.inputs); open(CalcTool.DAMAGE) }, onDeleteSaved, actions::onClearHistory, card)
                else -> {
                    // What the calc doesn't count sits behind the top bar's "?", after the tool's and Compare's topics.
                    HelpInTopBar(CALC_FOOTNOTE_HELP, order = 2)
                    // The hero card carries no credit: the tab says it once, in its footer (HeroSource at the end). The hero's
                    // bottom edge is the card's own, so the verdict pins as soon as the card has left the top.
                    val hero = card.onPlaced { heroBottom = it.positionInParent().y.roundToInt() + it.size.height }
                    if (pro) {
                        ProResultCard(state, card)
                        ProStatsTable(state, card)
                    } else ResultCard(state, hero)
                    // Compare, when on, stays a card under the hero, so the switch heads the side panel straight under it.
                    CompareCard(state, actions, card)
                    SideSwitch(
                        state, side, onSelectSide, onChangePokemon, actions::onSwap,
                        card.onPlaced { switchTop = it.positionInParent().y.roundToInt() },
                    )
                    // The side panel and the sections under it sit on the page: no cards, a divider and a label per section.
                    SidePanel(state, actions, side, onPickMove = { picker = Picker.MOVE }, modifier = card)
                    val swapsCaption = itemSwapsCaption(side, displayName(state.attacker.species), state.move.name)
                    if (pro) ProItemTable(state.itemStrip, state.inputs.attacker.item, swapsCaption) { actions.onItem(CalcSide.ATTACKER, it) }
                    else ItemSwapTable(
                        state.itemStrip, state.inputs.attacker.item, swapsCaption,
                        { actions.onItem(CalcSide.ATTACKER, it) }, card,
                    )
                    // Max damage (owner 2026-12-27): the best nature, SP and item into this defender, and Optimize vs meta.
                    MaxDamageSection(state, actions, card, onVsMeta = { vsMetaOpen = true })
                    SpreadCard(
                        state, { picker = if (it == Partner.FOE2) Picker.FOE2 else Picker.ALLY }, { actions.onPartner(it, null) },
                        { actions.onField(withOneTarget(state.inputs.field, it)) }, card,
                    )
                    FieldPanel(state.inputs, actions, card, initiallyOpen = fieldOpen)
                    CalcActionRow(state, actions, saved, card)
                    // The one credit, at the end of the tab: live (linked, dated), Smogon or Sample; nothing without usage.
                    HeroSource(state, card)
                }
            }
        }
        // Wraps its content (never fillMaxHeight), on an opaque strip so the page never shows through. A drag that starts on it
        // still scrolls the page: the strip sits over the scrolling column and would otherwise take the gesture.
        if (showPin && pin.verdict) Column(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().background(MaterialTheme.colorScheme.background)
                .scrollable(scroll, Orientation.Vertical, reverseDirection = true),
        ) {
            PinnedVerdict(
                state,
                { scope.launch { if (reduced) scroll.scrollTo(0) else scroll.animateScrollTo(0, tween(Motion.glideMs)) } },
                Modifier.onSizeChanged { verdictPx = it.height }.padding(start = screenPadding(), end = screenPadding(), top = 4.dp),
            )
            if (pin.switch) SideSwitch(state, side, onSelectSide, onChangePokemon, actions::onSwap, Modifier.padding(horizontal = screenPadding(), vertical = 4.dp))
            else Spacer(Modifier.height(4.dp))
            // Item 4: a 1 dp ink rule under the strip, so what scrolls beneath it reads as passing under an edge, not cut off.
            PixelDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
    if (vsMetaOpen) VsMetaDialog(state, actions, foeCount, onFoeCount) { vsMetaOpen = false }
    if (proOpen) ProToolsSheet(prepReady, { target -> proOpen = false; routeProTool(target, onSpeedTiers, onCounters, onOpenTool) }) { proOpen = false }
    when (picker) {
        Picker.ATTACKER, Picker.DEFENDER -> {
            val side = if (picker == Picker.ATTACKER) CalcSide.ATTACKER else CalcSide.DEFENDER
            val roster = if (side == CalcSide.ATTACKER) state.attackerRoster else state.roster
            val picks = teamPicks[side].orEmpty()
            SpeciesPickerSheet(
                roster, { actions.onSpecies(side, it); picker = null }, { picker = null },
                fromTeams = picks.map { it.first }, onPickTeam = { t -> picks.firstOrNull { it.first.key == t.key }?.let { actions.onTeamSet(side, it.second) }; picker = null },
            )
        }
        Picker.MOVE -> MovePickerSheet(state.moves, { actions.onMove(it); picker = null }, { picker = null }, doubles = state.inputs.field.doubles, setMoves = state.inputs.attacker.setMoves)
        Picker.FOE2 -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.FOE2, it); picker = null }, { picker = null })
        Picker.ALLY -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.ALLY, it); picker = null }, { picker = null })
        null -> {}
    }
}

@Preview(showBackground = true, heightDp = 2800) @Composable private fun CalcLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } }
@Preview(showBackground = true, heightDp = 2800, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } }
@Preview(showBackground = true, heightDp = 2800) @Composable private fun CalcScrolledLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, initialSide = CalcSide.DEFENDER) } }
@Preview(showBackground = true, heightDp = 1200) @Composable private fun CalcReverseLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, initialTool = CalcTool.REVERSE) } }
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcSavedDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, initialTool = CalcTool.SAVED) } }
@Preview(showBackground = true, heightDp = 3000) @Composable private fun CalcFieldOpenLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, fieldOpen = true) } }
@Preview(showBackground = true, heightDp = 3000, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcFieldOpenDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, fieldOpen = true) } }
@Preview(showBackground = true, heightDp = 2600, widthDp = 320, fontScale = 1.3f) @Composable private fun CalcProNarrowLight() =
    PokiHelpTheme(darkTheme = false) { CompositionLocalProvider(LocalProMode provides true, LocalDenseTokens provides ProDense) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } } }
@Preview(showBackground = true, heightDp = 2400, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcProDark() =
    PokiHelpTheme(darkTheme = true) { CompositionLocalProvider(LocalProMode provides true, LocalDenseTokens provides ProDense) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } } }
