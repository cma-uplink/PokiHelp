package app.pokihelp.feature.calc

import androidx.compose.runtime.snapshotFlow
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.designsystem.tourSpot
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.onePane
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.SlotUsageLookup
import app.pokihelp.core.domain.brain.UsageInputs
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.LoneGoalsSheet
import app.pokihelp.feature.dex.calcGoalsStart
import app.pokihelp.feature.dex.calcSideWithGoals
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProItemTable
import app.pokihelp.feature.promode.ProResultCard
import app.pokihelp.feature.promode.ProStatsTable
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.feature.teams.page.Conditions
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
        // Meta sets and "Outspeeds X% of the top 50" read live sets once the top 50 are held, else the Smogon file.
        val feed = CalcFeed(
            data, usage = container.meta.speedUsageFlow(data, META_SPEED_TOP), // live as soon as ranks show, not once all 50 sets are held
            loadSets = { d -> loadWhenRanked(container.meta, container.appScope, data, d, META_SPEED_TOP) },
        )
        calcViewModelIn(owner, feed) {
            val p = container.preferences
            CalcViewModel(
                data, p.format, p.lastCalc, p::setLastCalc, p.savedCalcs, p::updateSavedCalcs, p.calcHistory, p::updateCalcHistory,
                usage = feed.usage, loadSets = feed.loadSets,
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
        attackerSets.collect { vm.onAttackerSide(withTeamHelpers(container.teams.teams.first().teams, it, data)) }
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
    // Item 31: "Clear" on the recent list and on the field, and every one-tap change (item swap, other way, Max damage) offer Undo
    // instead of asking first. The snackbar runs in the app's scope, like the saved-calc Undo, so it still works after leaving Calc.
    val undoable = remember(vm, snackbar, appScope) {
        object : CalcActions by vm {
            private fun offerUndo(text: String, undo: () -> Unit) {
                appScope.launch { if (snackbar.showSnackbar(text, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo() }
            }
            /** Makes [change] at once, then offers to take back what it changed, and only that. */
            private fun once(text: String, change: () -> Unit) {
                val before = vm.state.value?.inputs ?: return
                change()
                val after = vm.state.value?.inputs ?: return
                if (after != before) offerUndo(text) { vm.undoTo(before, after) }
            }
            override fun onSwapItem(id: String?, name: String, side: CalcSide) = once(if (id == null) "Item taken off" else "$name put in") { vm.onSwapItem(id, name, side) }
            override fun onChange(way: DamageWay) = once("${way.label.removePrefix("Use ")} applied") { vm.onChange(way) }
            override fun onApplyBuild(side: CalcSide, plan: SpPlan) = once("Spread applied") { vm.onApplyBuild(side, plan) }
            override fun onApplyWay(ways: OtherWays, way: OtherWay) = once("${way.change.label} applied") { vm.onApplyWay(ways, way) }
            override fun onApplyDamageBuild(build: DamageBuild) = once("Spread applied") { vm.onApplyDamageBuild(build) }
            override fun onGoalsSet(side: CalcSide, set: Side) = once("Set changed") { vm.onTeamSet(side, set) }
            override fun onClearHistory() = vm.clearHistory { cleared ->
                appScope.launch {
                    val r = snackbar.showSnackbar("Recent calcs cleared", actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed && !vm.undoClearHistory(cleared)) snackbar.showSnackbar(SAVE_CALC_FAILED)
                }
            }
            override fun onClearField() {
                val before = vm.clearFieldForUndo() ?: return
                offerUndo("Field cleared") { vm.undoClearField(before) }
            }
        }
    }
    // The pickers' shares: the same per-Pokémon usage the slot editor reads, for the calc's own format. A Mega's sets are its base form's.
    val usageNow by container.usageInputs.collectAsStateWithLifecycle(UsageInputs.NONE)
    val doubles = state?.inputs?.field?.doubles ?: true
    val slotUsage = remember(usageNow, doubles, data) {
        val lookup = SlotUsageLookup(usageNow, doubles, data);
        { s: Species -> lookup(calcBaseForm(data, s).id) ?: lookup(s.id) }
    }
    var goalsFor by rememberSaveable { mutableStateOf<CalcSide?>(null) }
    goalsFor?.let { side ->
        val now = state?.inputs?.let { if (side == CalcSide.ATTACKER) it.attacker else it.defender }
        if (now != null) LoneGoalsSheet(data, "Starts from the set in the calc", "Now", { b -> calcGoalsStart(b, now) }, { set ->
            goalsFor = null
            calcSideWithGoals(data, set, now)?.let { undoable.onGoalsSet(side, it) }
        }, { goalsFor = null }, now)
    }
    Column(modifier.fillMaxSize()) {
      if (PRO_MODE_READY) ProSwitchBar(Routes.CALC, onProGo) // P11
      state?.let {
        CalcContent(
            // Pro mode: Tiers opens the way the switch bar does, so Calc and Tiers stay separate tools with their own state.
            it, undoable, Modifier.weight(1f), onSpeedTiers = if (LocalProMode.current) ({ onProGo(Routes.SPEED) }) else onSpeedTiers, onCounters = onCounters, saved = saved, history = history,
            onOpenTool = onOpenTool, prepReady = PREP_READY,
            onGoals = { goalsFor = it },
            teamPicks = teamPicks, scrollToTop = scrollToTop,
            slotUsage = slotUsage, foeCount = foeCount, onFoeCount = { n -> appScope.launch { container.preferences.setTeamFoeCount(n) } },
            onRenameSaved = { row, name -> vm.renameSaved(row.id, name) },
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

private enum class Picker { ATTACKER, DEFENDER, MOVE, FOE2, ALLY, HELPER }

/** The result line stands under the tabs from the moment the number has scrolled under them. Pro never pins (Q30). */
internal fun pinned(scrollPx: Int, numberBottomPx: Int, pro: Boolean): Boolean = !pro && scrollPx >= numberBottomPx

/** The same line stands at the bottom while the number is still under the fold, so a change shows what it does at once. */
internal fun pinnedBelow(scrollPx: Int, viewportPx: Int, numberBottomPx: Int, pro: Boolean): Boolean =
    !pro && viewportPx > 0 && numberBottomPx != Int.MAX_VALUE && numberBottomPx > scrollPx + viewportPx

/** From this width Damage has two panes: the answer and its inputs, and what to try next. */
internal val TWO_PANES_FROM = 960.dp
private val LEFT_PANE = 520.dp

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
    onRenameSaved: (SavedCalcRow, String) -> Unit = { _, _ -> },
    initialTool: CalcTool = CalcTool.DAMAGE,
    initialSide: CalcSide? = null,               // whose set stands open; none at first
    onOpenTool: (String) -> Unit = {},           // a pro tool's route
    prepReady: Boolean = PREP_READY,             // the prep tools (Style and goals, Vs the meta, KO odds) show in the Pro tools sheet
    onGoals: ((CalcSide) -> Unit)? = null,       // "Style and goals" for one side's Pokémon; null hides it
    teamPicks: Map<CalcSide, List<Pair<TeamPick, Side>>> = emptyMap(), // the Pokémon pickers' "From your teams" (item 30)
    scrollToTop: Flow<Unit> = emptyFlow(),       // item 24: the Calc tab tapped again
    foeCount: Int = TEAM_FOE_COUNT_DEFAULT,       // Optimize vs meta's Top N (the team page's saved choice)
    onFoeCount: (Int) -> Unit = {},
    slotUsage: (Species) -> SlotUsage? = { null }, // what players run on a Pokémon: the item, ability and nature pickers' shares
    openAtStart: Set<CalcPart> = emptySet(),      // for pictures: the parts that are open on arrival
    startHits: Int = 1,                           // for pictures: Reverse's number of hits
) {
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    var openSet by rememberSaveable { mutableStateOf(initialSide) }
    val tabMotion = rememberTabMotion(tool.ordinal)
    // The guide's lesson speaks about the first tab, wherever the page was left.
    LaunchedEffect(Unit) { snapshotFlow { TourSpots.wanted }.collect { if (it in CALC_SPOTS) tool = CalcTool.DAMAGE } }
    val scroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    ScrollToTopOn(scrollToTop, scroll)
    val pro = LocalProMode.current // spec 8.10: result as one row with the rolls, a stats table, the item strip as a table
    val reduced = rememberReducedMotion()
    // A new tool starts at its top with the sets closed, not wherever the last one was scrolled to.
    fun open(t: CalcTool) {
        if (t != tool) { openSet = null; scope.launch { scroll.scrollTo(0) } }
        tool = t
    }
    var proOpen by rememberSaveable { mutableStateOf(false) }
    // The bottom edge of the big number, in the scrolling column's own pixels; far away until it is placed.
    var numberBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val page = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val pin by remember(pro) { derivedStateOf { pinned(scroll.value, numberBottom, pro) } }
    val pinBelow by remember(pro) { derivedStateOf { pinnedBelow(scroll.value, scroll.viewportSize, numberBottom, pro) } }
    val scrolled by remember { derivedStateOf { scroll.value > 0 } }
    val toAnswer: () -> Unit = {
        val to = (numberBottom - scroll.viewportSize / 3).coerceIn(0, scroll.maxValue)
        scope.launch { if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to, tween(Motion.glideMs)) }
    }
    val entry = EntryActions({ picker = if (it == CalcSide.ATTACKER) Picker.ATTACKER else Picker.DEFENDER }, { picker = Picker.MOVE }, { openSet = it }, { picker = Picker.HELPER })
    val sections = rememberCalcSections()
    CompositionLocalProvider(LocalCalcSections provides sections) { BoxWithConstraints(modifier.fillMaxSize()) {
        val two = maxWidth >= TWO_PANES_FROM && tool == CalcTool.DAMAGE && !pro
        val pad = if (two) 24.dp else screenPadding()
        val card = Modifier.tabContent(tabMotion).padding(horizontal = pad)
        // Everything that is worked out for the hit and can be tried on it (C1's second half, the right pane on a tablet).
        val more: @Composable (Modifier) -> Unit = { m ->
            Suggestions(state, actions, m, two, foeCount, onFoeCount, openAtStart, fieldOpen) { picker = if (it == Partner.FOE2) Picker.FOE2 else Picker.ALLY }
        }
        val finish: @Composable (Modifier) -> Unit = { m ->
            if (!state.noMove) CalcActionRow(state, actions, saved, m)
            // The one credit, at the end of the tab: live (linked, dated), Smogon or Sample; nothing without usage.
            HeroSource(state, m)
        }
        val left: @Composable BoxScope.() -> Unit = {
            Column(
                Modifier.fillMaxSize().swipeTabs(CalcTool.entries.size, tool.ordinal, { open(CalcTool.entries[it]) }, motion = tabMotion).verticalScroll(scroll)
                    .onPlaced { page[0] = it }.padding(bottom = if (two) 24.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (tool) {
                    CalcTool.REVERSE -> ReverseTab(state, actions, openSet, entry, card, startHits, onGoals, slotUsage, openAtStart)
                    CalcTool.SAVED -> SavedTab(saved, history, { actions.onLoad(it.inputs); open(CalcTool.DAMAGE) }, onDeleteSaved, actions::onClearHistory, card, onRenameSaved, { open(CalcTool.DAMAGE) })
                    CalcTool.DAMAGE -> {
                        // What the calc doesn't count sits behind the top bar's "?", after the tool's and Compare's topics.
                        HelpInTopBar(CALC_FOOTNOTE_HELP, order = 2)
                        CalcEntry(state, actions, null, openSet, entry, card, slotUsage, CalcPart.Conditions in openAtStart)
                        if (pro) {
                            ProResultCard(state, card)
                            ProStatsTable(state, card)
                        }
                        val onNumber: (LayoutCoordinates) -> Unit = { number ->
                            page[0]?.takeIf { it.isAttached && number.isAttached }?.let { numberBottom = it.localPositionOf(number, Offset.Zero).y.roundToInt() + number.size.height }
                        }
                        // Compare takes the result's place; a set without an attack has nothing to compare.
                        if (state.inputs.compare != null && !state.noMove) CompareCard(state, actions, card, CalcPart.Different in openAtStart, onNumber)
                        else if (!pro) ResultCard(state, card.tourSpot(TourSpot.CalcResult), rollsOpen = CalcPart.Rolls in openAtStart, onNumberPlaced = onNumber)
                        if (!two && !pro) more(card)
                        if (pro) ProItemTable(state.itemStrip, state.inputs.attacker.item, itemSwapsCaption(CalcSide.ATTACKER, displayName(state.attacker.species), state.move.name)) { actions.onItem(CalcSide.ATTACKER, it) }
                        if (pro) more(card)
                        if (!two) finish(card)
                    }
                }
            }
            // The result as one line over the page. A drag that starts on it still scrolls the page under it.
            if (tool == CalcTool.DAMAGE && !state.noMove) {
                val drag = Modifier.scrollable(scroll, Orientation.Vertical, reverseDirection = true)
                if (pin) PinnedVerdict(state, toAnswer, drag)
                else if (pinBelow) PinnedVerdict(state, toAnswer, drag.align(Alignment.BottomCenter), atBottom = true)
            }
        }
        val tools: @Composable () -> Unit = {
            // The row keeps its 56dp; its 4dp above and below show once the page moves under it.
            ToolsRow(tool, ::open, { proOpen = true }, Modifier.padding(start = pad, end = if (two) 0.dp else pad, bottom = 8.dp).offset(y = if (scrolled) 4.dp else 0.dp), prepReady)
        }
        if (!two) Column(Modifier.onePane()) {
            tools()
            Box(Modifier.weight(1f)) { left() }
        } else Row(Modifier.fillMaxSize()) {
            // The two panes scroll on their own, so the answer stays beside what is tried on it.
            Column(Modifier.width(LEFT_PANE + 48.dp)) {
                Box(Modifier.padding(end = 24.dp)) { tools() }
                Box(Modifier.weight(1f)) { left() }
            }
            PixelVerticalDivider(Modifier.padding(bottom = 24.dp))
            Column(Modifier.weight(1f).verticalScroll(rightScroll).padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                more(Modifier)
                finish(Modifier)
            }
        }
    } }
    if (proOpen) ProToolsSheet(prepReady, { target -> proOpen = false; routeProTool(target, onSpeedTiers, onCounters, onOpenTool) { onGoals?.invoke(CalcSide.ATTACKER) } }) { proOpen = false }
    when (picker) {
        Picker.ATTACKER, Picker.DEFENDER -> {
            val side = if (picker == Picker.ATTACKER) CalcSide.ATTACKER else CalcSide.DEFENDER
            val roster = if (side == CalcSide.ATTACKER) state.attackerRoster else state.roster
            val picks = teamPicks[side].orEmpty()
            SpeciesPickerSheet(
                roster, { actions.onSpecies(side, it); picker = null }, { picker = null },
                fromTeams = picks.map { it.first }, onPickTeam = { t -> picks.firstOrNull { it.first.key == t.key }?.let { actions.onTeamSet(side, it.second) }; picker = null },
                title = if (side == CalcSide.ATTACKER) "Choose attacker" else "Choose defender", usage = state.usage?.format, source = state.usage?.label,
            )
        }
        Picker.MOVE -> MovePickerSheet(
            state.moves, { actions.onMove(it); picker = null }, { picker = null }, doubles = state.inputs.field.doubles, setMoves = state.inputs.attacker.setMoves,
            current = state.move.id.takeIf { !state.noMove }, damages = { actions.moveDamages(state.inputs) },
        )
        Picker.FOE2 -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.FOE2, it); picker = null }, { picker = null }, usage = state.usage?.format, source = state.usage?.label)
        Picker.ALLY -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.ALLY, it); picker = null }, { picker = null }, usage = state.usage?.format, source = state.usage?.label)
        Picker.HELPER -> SpeciesPickerSheet(state.roster, { actions.onAddHelper(it); picker = null }, { picker = null }, title = "Choose a helper", usage = state.usage?.format, source = state.usage?.label)
        null -> {}
    }
}

private val CALC_SPOTS = setOf(TourSpot.CalcAttacker, TourSpot.CalcMove, TourSpot.CalcDefender, TourSpot.CalcResult, TourSpot.CalcReverse)

/** What can stand open when the screen is drawn for a picture. */
enum class CalcPart { Rolls, Different, Conditions, OtherWays, MaxDamage, HitBack, BothHits }

/**
 * What can be added once the answer is there, one line each: the field, a spread hit's targets, and everything that would do more damage
 * behind one row (open on a tablet, which has the room). A set without an attack has only the field.
 */
@Composable
private fun Suggestions(
    state: CalcUiState, actions: CalcActions, modifier: Modifier, tablet: Boolean, foeCount: Int, onFoeCount: (Int) -> Unit, openAtStart: Set<CalcPart>, fieldOpen: Boolean,
    onPickPartner: (Partner) -> Unit,
) {
    val works = !state.noMove && !state.immune
    val asked = CalcPart.OtherWays in openAtStart || CalcPart.MaxDamage in openAtStart
    var open by rememberSection("more", tablet || asked)
    Column(modifier.fillMaxWidth()) {
        if (!tablet) PixelDivider()
        FieldPanel(state.inputs, actions, initiallyOpen = fieldOpen, title = "Weather and field")
        PixelDivider()
        if (!state.noMove && state.spread != null) {
            SpreadCard(state, onPickPartner, { actions.onPartner(it, null) }, { actions.onField(withOneTarget(state.inputs.field, it)) })
            PixelDivider()
        }
        if (!works) return@Column
        ExpandRow(MORE_DAMAGE, open, { open = !open }, MORE_DAMAGE.lowercase())
        if (open) {
            if (!LocalProMode.current) ItemSwaps(state, { actions.onSwapItem(it.id, it.name) }, spaceAbove = 0.dp)
            DamageWaysSection(state, actions, initiallyOpen = tablet || CalcPart.OtherWays in openAtStart)
            PixelDivider()
            MaxDamageSection(state, actions, foeCount, onFoeCount, initiallyOpen = CalcPart.MaxDamage in openAtStart)
        }
        PixelDivider()
    }
}

internal const val MORE_DAMAGE = "Ways to do more damage"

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
