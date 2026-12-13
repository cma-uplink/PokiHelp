package app.pokihelp.feature.speed

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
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
import app.pokihelp.R

@Composable
fun SpeedScreen(data: GameData, modifier: Modifier = Modifier) {
    val vm: SpeedViewModel = viewModel(key = "speed-${data.dataVersion}", factory = viewModelFactory { initializer { SpeedViewModel(data) } })
    val state by vm.state.collectAsStateWithLifecycle()
    SpeedContent(state, vm, modifier)
}

private val STAGES = listOf(-1, 0, 1, 2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedContent(state: SpeedUiState, actions: SpeedActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false) {
    var picker by rememberSaveable { mutableStateOf(pickerOpen) }
    val i = state.inputs
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                "Speed at level 50. Columns: 0 SP, 32 SP, and 32 SP with a +Spe nature (32+). Neutral = no Speed nature.",
                style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { PixelSearchBar(i.query, actions::onQuery, "Search Pokémon") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ALL_TYPES.forEach { t -> PixelFilterChip(t, t in i.types, { actions.onToggleType(t) }) }
            }
        }
        item {
            PixelFilterChip("Trick Room (slowest first)", i.trickRoom, { actions.onTrickRoom(!i.trickRoom) })
        }
        item { ComparePanel(state, actions, onPick = { picker = true }) }
        if (state.entries.isEmpty()) item {
            EmptyState(R.drawable.ic_search, "No Pokémon match", "Try a different name or clear a type filter.")
        }
        items(state.entries, key = { if (it is SpeedEntry.Tier) it.row.species.id else "pinned" }) { e ->
            when (e) {
                is SpeedEntry.Tier -> TierRow(e)
                is SpeedEntry.Pinned -> PinnedLine(e)
            }
        }
    }
    if (picker) PickerSheet(state.roster, { actions.onPin(it); picker = false }, { picker = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComparePanel(state: SpeedUiState, actions: SpeedActions, onPick: () -> Unit) {
    val pin = state.inputs.pin
    val sp = state.pinned
    if (pin == null || sp == null) {
        PixelButton("Compare a Pokémon", onPick, Modifier.fillMaxWidth())
        return
    }
    val m = pin.mods
    PixelCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, contentDescription = null)
            Column(Modifier.weight(1f)) {
                PixelText(sp.name, Modifier.semantics { heading() }, maxLines = 2)
                Text("Speed ${state.pinnedBase} base, ${state.pinnedSpeed} with modifiers", style = MaterialTheme.pokiType.table14)
            }
        }
        SpSlider("SP", pin.sp, actions::onPinSp)
        SegmentedControl(SpeedNature.entries.map { it.label }, pin.nature.ordinal, { actions.onPinNature(SpeedNature.entries[it]) }, Modifier.fillMaxWidth())
        Text("Stage", style = MaterialTheme.pokiType.body)
        SegmentedControl(
            STAGES.map { if (it > 0) "+$it" else "$it" }, STAGES.indexOf(m.stage).coerceAtLeast(0),
            { actions.onPinMods(m.copy(stage = STAGES[it])) }, Modifier.fillMaxWidth(),
            contentDescriptions = STAGES.map { if (it == -1) "Minus 1 stage, Icy Wind" else "Stage $it" },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelFilterChip("Tailwind", m.tailwind, { actions.onPinMods(m.copy(tailwind = !m.tailwind)) })
            PixelFilterChip("Choice Scarf", m.scarf, { actions.onPinMods(m.copy(scarf = !m.scarf)) })
            PixelFilterChip("Paralysis", m.paralyzed, { actions.onPinMods(m.copy(paralyzed = !m.paralyzed)) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Change", onPick, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton("Clear", { actions.onPin(null) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
        }
    }
}

private val NUM_W = 44.dp

@Composable
private fun Num(v: Int, bold: Boolean = false) =
    Text(v.toString(), Modifier.width(NUM_W), style = MaterialTheme.pokiType.table14, textAlign = TextAlign.End, maxLines = 1,
        fontWeight = if (bold) androidx.compose.ui.text.font.FontWeight.Bold else null)

private fun orderText(o: Order) = when (o) { Order.FIRST -> "You move first"; Order.LAST -> "You move after"; Order.TIE -> "Speed tie" }

@Composable
private fun TierRow(e: SpeedEntry.Tier) {
    val r = e.row
    val s = r.species
    val verdict = e.vsPinned?.let(::orderText)
    val spoken = "${s.name}. Speed ${r.zero} at 0 SP, ${r.neutral32} at 32 SP, ${r.max} at 32 SP with a plus nature." + (verdict?.let { " $it." } ?: "")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.spriteId, s.types.first(), 48.dp, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { s.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
            if (verdict != null) Text(verdict, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Num(r.zero); Num(r.neutral32); Num(r.max, bold = true)
    }
}

@Composable
private fun PinnedLine(e: SpeedEntry.Pinned) {
    PixelSurface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, shadow = 4.dp) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp).semantics(mergeDescendants = true) { contentDescription = "Your Pokémon ${e.species.name}, speed ${e.speed}" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpriteSlot(e.species.spriteId, e.species.types.first(), 48.dp, contentDescription = null)
            Column(Modifier.weight(1f)) {
                PixelText("YOU", maxLines = 1)
                Text(e.species.name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1)
            }
            Text(e.speed.toString(), style = MaterialTheme.pokiType.table14, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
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
        LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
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
