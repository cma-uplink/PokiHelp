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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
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
fun CalcScreen(data: GameData, attackerRequests: Flow<String>, attackerSets: Flow<Side>, onMessage: (String) -> Unit, modifier: Modifier = Modifier, onSpeedTiers: () -> Unit = {}) {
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
    state?.let { CalcContent(it, vm, onMessage, modifier, onSpeedTiers = onSpeedTiers) }
}

private val TOOLS = listOf("Damage", "SP Optimizer", "Stat tiers", "Threat matrix", "Benchmarks")
/** Each tool's voxel identity, in the nav icon family. */
private val TOOL_ICONS = listOf(VoxelIcons.calc, VoxelIcons.tiers, VoxelIcons.meta, VoxelIcons.shield, VoxelIcons.data)
private val TOOL_VOXEL = 20.dp

@Composable
internal fun ToolsRow(onMessage: (String) -> Unit, onSpeedTiers: () -> Unit = {}) {
    // One scrolling row: the end padding lets the next chip peek. The selected chip (Damage) is the first, so it is already in view.
    LazyRow(contentPadding = PaddingValues(horizontal = screenPadding()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(TOOLS) { i, name ->
            FilterChip(
                selected = i == 0,
                onClick = { if (name == "Stat tiers") onSpeedTiers() else if (i > 0) onMessage("$name is coming soon") },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoxelIcon(TOOL_ICONS[i], null, size = TOOL_VOXEL)
                        Text(name, maxLines = 1, softWrap = false)
                    }
                },
                leadingIcon = if (i == 0) ({ PixelIcon(PixelIcons.check, null) }) else null,
            )
        }
    }
}

private enum class Picker { ATTACKER, DEFENDER, MOVE }

@Composable
fun CalcContent(state: CalcUiState, actions: CalcActions, onMessage: (String) -> Unit, modifier: Modifier = Modifier, fieldOpen: Boolean = false, onSpeedTiers: () -> Unit = {}) {
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val card = Modifier.padding(horizontal = screenPadding())
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ToolsRow(onMessage, onSpeedTiers)
        ResultCard(state, card)
        ItemStrip(state.itemStrip, state.inputs.attacker.item) { actions.onItem(CalcSide.ATTACKER, it) }
        Column(card, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AttackerCard(state, actions, onPickSpecies = { picker = Picker.ATTACKER }, onPickMove = { picker = Picker.MOVE })
            SwapButton(state.canSwap, actions::onSwap)
            DefenderCard(state, actions, onPickSpecies = { picker = Picker.DEFENDER })
        }
        FieldPanel(state.inputs.field, state.inputs.tailwind, actions::onField, actions::onTailwind, card, initiallyOpen = fieldOpen)
        Row(card, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Placeholders until combo calcs and saved benchmarks exist.
            // Each label is the longest wording that fits on one line, so a word never breaks ("Save benchmark" -> "Save").
            PixelButton("Combo", { onMessage("Combo calcs are coming soon") }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton("Save benchmark", { onMessage("Saved benchmarks are coming with Teams") }, Modifier.weight(1f), shorter = listOf("Save"))
        }
        Text(
            "Not modelled yet: damage assumes full HP; abilities other than Intimidate are not applied; Levitate and Air Balloon are not applied. Moves with special rules (multi-hit, Foul Play, Body Press, Weather Ball and similar) are not supported yet; Knock Off, Hex and Acrobatics ignore their bonus conditions.",
            card.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
@Preview(showBackground = true, heightDp = 3000) @Composable private fun CalcFieldOpenLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, fieldOpen = true) } }
@Preview(showBackground = true, heightDp = 3000, backgroundColor = 0xFF1B1B1F) @Composable private fun CalcFieldOpenDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CalcContent(previewCalcState, object : CalcActions {}, {}, fieldOpen = true) } }
