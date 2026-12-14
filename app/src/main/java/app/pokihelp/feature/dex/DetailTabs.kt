package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.LabelSp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.UsageBar
import app.pokihelp.core.designsystem.components.WeaknessGroup
import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.core.designsystem.components.firstFitting

/** Stats tab: level-50 values with bars, base column, BST, and the SP preview card. */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, accent: Color) {
    var info by rememberSaveable { mutableStateOf(false) }
    val selected = state.stats.first { it.stat == state.inputs.spStat }
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            VoxelIcon(VoxelIcons.meta, null)
            Text("Level 50 · Champions", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("BASE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // A tight table: one 24dp-ish line per stat, then the total under a rule.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { state.stats.forEach { StatLine(it, accent) } }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Base stat total", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("${state.bst}", style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.SemiBold)
        }
        SectionCard(
            "Stat Points (SP)", Modifier.padding(top = Spacing.xs), icon = VoxelIcons.tiers,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ info = !info }, shape = PixelShapes.c4) {
                        PixelIcon(PixelIcons.info, if (info) "Hide what SP means" else "What are Stat Points?", size = Dense.glyphButton)
                    }
                    Text(spHeader(selected), style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium)
                }
            },
        ) {
            if (info) Text(spInfo(state.maxSpPerStat, state.maxSpTotal), style = MaterialTheme.typography.bodyMedium)
            StatPicker(state.inputs.spStat, actions::onSpStat)
            SpSlider("SP", state.inputs.sp[state.inputs.spStat], actions::onSp, max = state.maxSpPerStat)
            if (state.inputs.spStat == Stat.HP) {
                Text("Natures never change HP.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SegmentedControl(
                    listOf("−10%", "Neutral", "+10%"), natureMod(state.inputs.plus, state.inputs.minus, state.inputs.spStat) + 1,
                    { actions.onNatureMod(it - 1) }, Modifier.fillMaxWidth(), showCheck = false,
                )
            }
            Text(spCaption(state.spLeft, state.maxSpTotal, state.nature), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"
    Stat.SPA -> "Special Attack"; Stat.SPD -> "Special Defense"; Stat.SPE -> "Speed"
}

@Composable
private fun StatLine(row: StatRow, accent: Color) {
    val raised = row.value > row.zeroSp
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${statName(row.stat)} ${row.value}, base ${row.base}" + (if (raised) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(row.stat.short, Modifier.widthIn(min = 36.dp), style = MaterialTheme.typography.bodyMedium)
        Text(
            "${row.value}", Modifier.widthIn(min = 36.dp), style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium,
            color = if (raised) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        StatBar(row.zeroSp, row.value, Modifier.weight(1f), color = accent)
        Text("${row.base}", Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Picker label sizes (sp at font 1.0), biggest first; below the last the six boxes go 3 + 3. */
private val STAT_PICKER_STEPS = listOf(13, 12)
private val STAT_PICKER_GAP = 6.dp
/** Inside each box: 1dp border and 4dp padding a side; the selected box draws its 1dp ink ring in the first 1dp of that padding. */
private val STAT_PICKER_SIDE = 5.dp

/** (label size index, columns): the biggest size whose widest label fits six across, else the biggest that fits three across. */
internal fun statPickerFit(widestPx: List<Int>, sixCellPx: Int, threeCellPx: Int): Pair<Int, Int> {
    val six = firstFitting(widestPx, sixCellPx)
    if (six >= 0) return six to 6
    return firstFitting(widestPx, threeCellPx).let { if (it >= 0) it else widestPx.lastIndex } to 3
}

/** Six equal boxes as in the mock; labels step down to stay whole, then the boxes go 3 + 3 (never a mid-word break). */
@Composable
private fun StatPicker(selected: Stat, onSelect: (Stat) -> Unit) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.labelLarge
    val styles = remember(base) { STAT_PICKER_STEPS.map { base.scaledBy(it / LabelSp) } }
    val widest = remember(styles, measurer) { styles.map { st -> Stat.entries.maxOf { measurer.measure(it.short, st, softWrap = false, maxLines = 1).size.width } } }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val (styleIndex, cols) = with(density) {
            fun cell(n: Int) = (constraints.maxWidth - STAT_PICKER_GAP.roundToPx() * (n - 1)) / n - (STAT_PICKER_SIDE * 2).roundToPx()
            statPickerFit(widest, cell(6), cell(3))
        }
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(STAT_PICKER_GAP)) {
            Stat.entries.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(STAT_PICKER_GAP)) {
                    row.forEach { s ->
                        val on = s == selected
                        Surface(
                            selected = on, onClick = { onSelect(s) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.small,
                            color = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(PixelLines.outline, MaterialTheme.colorScheme.outline),
                        ) {
                            // Selection is a second ink line inside the border, not colour alone; both states keep the same label room.
                            Box(
                                Modifier.padding(PixelLines.outline).then(if (on) Modifier.border(PixelLines.outline, MaterialTheme.colorScheme.outline) else Modifier).padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(s.short, style = styles[styleIndex], maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Usage tab: handoff §5 sample for base Garchomp only; empty states everywhere else. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsageTab(usage: UsageView?, name: String) {
    if (usage == null) {
        EmptyState(
            BittoPose.Sleeping, "No usage stats for $name yet",
            "Live ladder and tournament numbers arrive with Meta. The design's sample covers base Garchomp only.",
        )
        return
    }
    var source by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Surface(
            Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(usageHeadline(usage.ladderUsage), style = MaterialTheme.typography.titleMedium)
                Text("When brought, it wins ${formatPercent(usage.winRate)} of its games.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        SampleNote()
        Column {
            SectionHeader(usage.regulation, icon = VoxelIcons.regulation)
            SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth(), showCheck = false)
        }
        if (source == 1) {
            EmptyState(BittoPose.Sleeping, "No tournament numbers yet", "Tournament usage for $name arrives with Meta.")
        } else {
            UsageBar("Usage", usage.ladderUsage)
            UsageBar("Brought to battle when on a team", usage.brought)
            UsageBar("Win rate when brought", usage.winRate)
            SectionCard(null) {
                Text("MOST COMMON BUILD", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text("${usage.item} · ${usage.ability}", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    usage.moves.forEach { BuildMove(it) }
                }
                Text("The common SP spread isn't in the sample data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SectionCard("Usage trend") {
            EmptyState(BittoPose.Thinking, "Not enough data yet", "The trend line appears once there are a few weeks of live numbers.")
        }
        SectionCard("Common teammates") {
            EmptyState(BittoPose.NoTeams, "Teammates arrive with Meta", "Live team data will show who $name is paired with.")
        }
    }
}

@Composable
private fun SampleNote() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    PixelIcon(PixelIcons.info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Sample numbers from the design handoff, not live data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BuildMove(move: Move) {
    val dot = LocalPokiTypeColors.current[move.type].chip // decorative; the name carries the meaning
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(
            Modifier.heightIn(min = 32.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(8.dp).background(dot, RectangleShape))
            Text(move.name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** No counter data exists for any species (handoff §5 gives none), so this is always an empty state. */
@Composable
internal fun CountersTab(name: String, onSeeMatchups: () -> Unit) {
    EmptyState(
        BittoPose.Thinking, "Counters arrive with Meta data",
        "PokiHelp will rank the Pokémon that beat $name once live usage data is in. Until then, Matchups shows its type weaknesses.",
        action = { OutlinedButton(onClick = onSeeMatchups, modifier = Modifier.heightIn(min = 48.dp), shape = PixelShapes.c4) { Text("See matchups") } },
    )
}

/** Spec 6.2 matchups; abilities count only when every ability the species can have does it ([ABILITY_RULE_NOTE]). */
@Composable
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String) {
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text("Damage taken by $name", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        groups.forEach { (m, types) -> WeaknessGroup(m, types) }
        val neutral = ALL_TYPES.size - groups.sumOf { it.second.size }
        Text(
            "Neutral (×1) from the other $neutral types. $ABILITY_RULE_NOTE",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
