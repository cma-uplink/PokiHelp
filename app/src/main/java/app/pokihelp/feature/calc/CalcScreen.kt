package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.components.HelpInTopBar
import androidx.compose.animation.AnimatedVisibility
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.components.PixelButtonStyle

import app.pokihelp.core.designsystem.components.PixelButton



import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.components.PixelFilterChip
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.feature.promode.PRO_MODE_READY
import app.pokihelp.feature.promode.ProItemTable
import app.pokihelp.feature.promode.ProResultCard
import app.pokihelp.feature.promode.ProStatsTable
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.ui.Routes
import kotlinx.coroutines.channels.ReceiveChannel

@Composable
fun CalcScreen(
    data: GameData, attackerRequests: Flow<String>, attackerSets: Flow<Side>, snackbar: SnackbarHostState, onMessage: (String) -> Unit,
    appScope: CoroutineScope, // outlives this screen, so Undo still works after leaving Calc
    modifier: Modifier = Modifier, onSpeedTiers: () -> Unit = {}, onCounters: () -> Unit = {},
    matchups: ReceiveChannel<CalcInputs>? = null, // Vs the meta's "Open in calc": a whole matchup
    onOpenTool: (String) -> Unit = {},            // a pro tool's route
    onProGo: (String) -> Unit = {},               // the pro switch bar's route
) {
    val container = LocalAppContainer.current
    val vm: CalcViewModel = viewModel(
        key = "calc-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val p = container.preferences
                // Meta sets and "Outspeeds X% of the top 50" read live sets once the top 50 are held, else the Smogon file.
                CalcViewModel(
                    data, p.format, p.lastCalc, p::setLastCalc, p.savedCalcs, p::updateSavedCalcs, p.calcHistory, p::updateCalcHistory,
                    usage = container.meta.bestUsageFlow(data, META_SPEED_TOP),
                    loadSets = { d -> loadWhenRanked(container.meta, container.appScope, data, d, META_SPEED_TOP) },
                )
            }
        },
    )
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
    Column(modifier.fillMaxSize()) {
      if (PRO_MODE_READY) ProSwitchBar(Routes.CALC, onProGo) // P11
      state?.let {
        CalcContent(
            // Pro mode: Tiers opens the way the switch bar does, so Calc and Tiers stay separate tools with their own state.
            it, vm, Modifier.weight(1f), onSpeedTiers = if (LocalProMode.current) ({ onProGo(Routes.SPEED) }) else onSpeedTiers, onCounters = onCounters, saved = saved, history = history,
            proTools = if (PREP_READY) ({ CalcProTools(onOpenTool) }) else null,
            onOpenOptimizer = if (PREP_READY) ({ onOpenTool(Routes.optimizer()) }) else null,
            onDeleteSaved = { row ->
                vm.deleteSaved(row.id) { entry, index ->
                    appScope.launch {
                        val r = snackbar.showSnackbar("Saved calc deleted", actionLabel = "Undo", duration = SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed && !vm.restoreSaved(entry, index)) snackbar.showSnackbar(SAVE_CALC_FAILED)
                    }
                }
            },
        )
      }
    }
}

/** The pro prep tools, behind one button: three wide buttons in a row would crowd the calc (house rule). */
@Composable
private fun CalcProTools(onOpenTool: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = screenPadding())) {
        PixelButton("Pro tools", { open = true }, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.AllTools), spokenText = "Pro tools: optimize, vs the meta, KO odds")
    }
    if (open) ActionSheet(
        "Pro tools",
        listOf(
            SheetAction("Optimize SP", IconMeaning.Optimizer, "Stat Points that meet your goals") { onOpenTool(Routes.optimizer()) },
            SheetAction("Vs the meta", IconMeaning.VsMeta, "This attacker against the top threats") { onOpenTool(Routes.massCalc()) },
            SheetAction("KO odds", IconMeaning.KoOdds, "KO chances over two turns") { onOpenTool(Routes.KO_ODDS) },
        ),
    ) { open = false }
}

/** Spec ruling 2. Stat tiers and Counters open their own screens; the others are tabs here. */
// "Reverse", not "Reverse calc": Damage, Reverse and Saved must fit beside "?" on a phone (it was clipped to "Sa…").
enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Reverse"), SAVED("Saved"), TIERS("Stat tiers"), COUNTERS("Counters") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit) {
    HelpInTopBar(helpFor(selected)) // the top bar's "?"; the tab row ends with its last chip
    // Density pass: one scrolling row, like the Field presets (was a FlowRow that took two rows on phones). The tabs that stay
    // here (Damage, Reverse, Saved) come first, so the selected chip is always in view.
    Row(Modifier.fillMaxWidth().padding(end = screenPadding()), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(start = screenPadding(), end = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            CalcTool.entries.forEach { t ->
                // Labels only (spec F5): the icons doubled other meanings, and the selected tab shows by fill and border, not a check.
                PixelFilterChip(t.label, t == selected, { onSelect(t) })
            }
        }
    }
}

private enum class Picker { ATTACKER, DEFENDER, MOVE, FOE2, ALLY }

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
    proTools: (@Composable () -> Unit)? = null, // under the tools row; null hides it
    onOpenOptimizer: (() -> Unit)? = null,       // Reverse calc's "Open Spread optimizer"; null hides it
) {
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    val card = Modifier.padding(horizontal = screenPadding())
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val pro = LocalProMode.current // spec 8.10: result as one row with the rolls, a stats table, the item strip as a table
    // A new tool starts at its top, not wherever the last one was scrolled to.
    fun open(t: CalcTool) {
        if (t != tool) scope.launch { scroll.scrollTo(0) }
        tool = t
    }
    Column(
        modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(if (pro) Spacing.sm else Spacing.md),
    ) {
        ToolsRow(tool) { t ->
            when (t) {
                CalcTool.TIERS -> onSpeedTiers()
                CalcTool.COUNTERS -> onCounters()
                else -> open(t)
            }
        }
        proTools?.invoke()
        when (tool) {
            CalcTool.REVERSE -> ReverseTab(state, actions, card, onOpenOptimizer)
            CalcTool.SAVED -> SavedTab(saved, history, { actions.onLoad(it.inputs); open(CalcTool.DAMAGE) }, onDeleteSaved, actions::onClearHistory, card)
            else -> {
                CompareCard(state, actions, card)
                if (pro) {
                    ProResultCard(state, card)
                    ProStatsTable(state, card)
                } else ResultCard(state, card)
                SpreadCard(
                    state, { picker = if (it == Partner.FOE2) Picker.FOE2 else Picker.ALLY }, { actions.onPartner(it, null) },
                    { actions.onField(withOneTarget(state.inputs.field, it)) }, card,
                )
                if (pro) ProItemTable(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
                else ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
                Column(card, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AttackerCard(state, actions, onPickSpecies = { picker = Picker.ATTACKER }, onPickMove = { picker = Picker.MOVE })
                    SwapButton(state.canSwap, actions::onSwap)
                    DefenderCard(state, actions, onPickSpecies = { picker = Picker.DEFENDER })
                }
                FieldPanel(state.inputs, actions, card, initiallyOpen = fieldOpen)
                // Density pass: both at their own width (were two half-screen tiles), Save stays the primary look.
                Row(card, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // On: the selected look (gold, check); a tap closes Compare.
                    val comparing = state.inputs.compare != null
                    PixelButton(
                        "Compare", actions::onCompare, Modifier.semantics { selected = comparing },
                        style = if (comparing) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
                        icon = if (comparing) PixelIcons.check else PixelIcons.compare,
                    )
                    // A lasting sign that this calc is saved (the snackbar goes): "Saved" with a filled star until an input changes.
                    val savedNow = isSaved(saved, state.inputs)
                    PixelButton(
                        if (savedNow) "Saved" else "Save", actions::onSave, Modifier.semantics { selected = savedNow },
                        style = if (savedNow) PixelButtonStyle.Secondary else PixelButtonStyle.Primary,
                        icon = if (savedNow) PixelIcons.starFilled else PixelIcons.star,
                    )
                    ShareCalcButton(actions)
                }
                CalcFootnote(card)
            }
        }
    }
    when (picker) {
        Picker.ATTACKER -> SpeciesPickerSheet(state.attackerRoster, { actions.onSpecies(CalcSide.ATTACKER, it); picker = null }, { picker = null })
        Picker.DEFENDER -> SpeciesPickerSheet(state.roster, { actions.onSpecies(CalcSide.DEFENDER, it); picker = null }, { picker = null })
        Picker.MOVE -> MovePickerSheet(state.moves, { actions.onMove(it); picker = null }, { picker = null }, doubles = state.inputs.field.doubles, setMoves = state.inputs.attacker.setMoves)
        Picker.FOE2 -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.FOE2, it); picker = null }, { picker = null })
        Picker.ALLY -> SpeciesPickerSheet(state.roster, { actions.onPartner(Partner.ALLY, it); picker = null }, { picker = null })
        null -> {}
    }
}

/** The long "not modelled" note, folded into one row that opens on tap. */
@Composable
private fun CalcFootnote(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        ExpandRow(FOOTNOTE_TITLE, open, { open = !open }, "what the calc doesn't count")
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            Text(CALC_FOOTNOTE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview(showBackground = true, heightDp = 2800) @Composable private fun CalcLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } }
@Preview(showBackground = true, heightDp = 2800, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}) } }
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
