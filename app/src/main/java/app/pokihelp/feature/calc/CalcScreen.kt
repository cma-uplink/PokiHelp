package app.pokihelp.feature.calc

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.components.PixelButtonStyle

import app.pokihelp.core.designsystem.components.PixelButton

import app.pokihelp.core.designsystem.art.VoxelIcons

import app.pokihelp.core.designsystem.components.VoxelIcon

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons

@Composable
fun CalcScreen(
    data: GameData, attackerRequests: Flow<String>, attackerSets: Flow<Side>, snackbar: SnackbarHostState, onMessage: (String) -> Unit,
    modifier: Modifier = Modifier, onSpeedTiers: () -> Unit = {}, onCounters: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: CalcViewModel = viewModel(
        key = "calc-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val p = container.preferences
                CalcViewModel(data, p.format, p.lastCalc, p::setLastCalc, p.savedCalcs, p::updateSavedCalcs, p.calcHistory, p::updateCalcHistory)
            }
        },
    )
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
    LaunchedEffect(vm) { vm.messages.collect(onMessage) }
    val saved by vm.saved.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    state?.let {
        CalcContent(
            it, vm, onMessage, modifier, onSpeedTiers = onSpeedTiers, onCounters = onCounters, saved = saved, history = history,
            onDeleteSaved = { row ->
                vm.deleteSaved(row.id) { entry, index ->
                    scope.launch {
                        val r = snackbar.showSnackbar("Saved calc deleted", actionLabel = "Undo", duration = SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed) vm.restoreSaved(entry, index)
                    }
                }
            },
        )
    }
}

/** Spec ruling 2. Stat tiers and Counters open their own screens; the others are tabs here. */
enum class CalcTool(val label: String) { DAMAGE("Damage"), REVERSE("Reverse calc"), SAVED("Saved"), TIERS("Stat tiers"), COUNTERS("Counters") }

/** Each tool's voxel identity, in the nav icon family. */
private val TOOL_ICONS = mapOf(
    CalcTool.DAMAGE to VoxelIcons.calc, CalcTool.REVERSE to VoxelIcons.tiers, CalcTool.SAVED to VoxelIcons.data,
    CalcTool.TIERS to VoxelIcons.meta, CalcTool.COUNTERS to VoxelIcons.shield,
)
private val TOOL_VOXEL = 20.dp

@Composable
internal fun ToolsRow(selected: CalcTool, onSelect: (CalcTool) -> Unit) {
    // One scrolling row: the end padding lets the next chip peek.
    LazyRow(contentPadding = PaddingValues(horizontal = screenPadding()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        items(CalcTool.entries) { t ->
            FilterChip(
                selected = t == selected,
                onClick = { onSelect(t) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoxelIcon(TOOL_ICONS.getValue(t), null, size = TOOL_VOXEL)
                        Text(t.label, maxLines = 1, softWrap = false)
                    }
                },
                leadingIcon = if (t == selected) ({ PixelIcon(PixelIcons.check, null) }) else null,
            )
        }
    }
}

private enum class Picker { ATTACKER, DEFENDER, MOVE }

@Composable
fun CalcContent(
    state: CalcUiState,
    actions: CalcActions,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldOpen: Boolean = false,
    onSpeedTiers: () -> Unit = {},
    onCounters: () -> Unit = {},
    saved: List<SavedCalcRow> = emptyList(),
    history: List<SavedCalcRow> = emptyList(),
    onDeleteSaved: (SavedCalcRow) -> Unit = {},
    initialTool: CalcTool = CalcTool.DAMAGE,
) {
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    val card = Modifier.padding(horizontal = screenPadding())
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ToolsRow(tool) { t ->
            when (t) {
                CalcTool.TIERS -> onSpeedTiers()
                CalcTool.COUNTERS -> onCounters()
                else -> tool = t
            }
        }
        when (tool) {
            CalcTool.REVERSE -> ReverseTab(state, actions, card)
            CalcTool.SAVED -> SavedTab(saved, history, { actions.onLoad(it.inputs); tool = CalcTool.DAMAGE }, onDeleteSaved, actions::onClearHistory, card)
            else -> {
                state.compare?.let { CompareCard(it, actions, card) }
                ResultCard(state, card)
                ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
                Column(card, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AttackerCard(state, actions, onPickSpecies = { picker = Picker.ATTACKER }, onPickMove = { picker = Picker.MOVE })
                    SwapButton(state.canSwap, actions::onSwap)
                    DefenderCard(state, actions, onPickSpecies = { picker = Picker.DEFENDER })
                }
                FieldPanel(state.inputs, actions, card, initiallyOpen = fieldOpen)
                Row(card, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelButton("Compare", actions::onCompare, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.compare)
                    PixelButton("Save", actions::onSave, Modifier.weight(1f), icon = PixelIcons.starFilled)
                }
                Text(
                    CALC_FOOTNOTE,
                    card.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    when (picker) {
        Picker.ATTACKER -> SpeciesPickerSheet(state.attackerRoster, { actions.onSpecies(CalcSide.ATTACKER, it); picker = null }, { picker = null })
        Picker.DEFENDER -> SpeciesPickerSheet(state.roster, { actions.onSpecies(CalcSide.DEFENDER, it); picker = null }, { picker = null })
        Picker.MOVE -> MovePickerSheet(state.moves, { actions.onMove(it); picker = null }, { picker = null })
        null -> {}
    }
}

@Preview(showBackground = true, heightDp = 2800) @Composable private fun CalcLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
@Preview(showBackground = true, heightDp = 2800, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}) } }
@Preview(showBackground = true, heightDp = 1200) @Composable private fun CalcReverseLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, initialTool = CalcTool.REVERSE) } }
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcSavedDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, initialTool = CalcTool.SAVED) } }
@Preview(showBackground = true, heightDp = 3000) @Composable private fun CalcFieldOpenLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, fieldOpen = true) } }
@Preview(showBackground = true, heightDp = 3000, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcFieldOpenDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, fieldOpen = true) } }
