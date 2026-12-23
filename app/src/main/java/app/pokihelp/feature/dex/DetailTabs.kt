package app.pokihelp.feature.dex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.NatureGrid
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.natureButtonLabel
import app.pokihelp.core.designsystem.components.statMark
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.groupsShowSymbols
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

/** "Weak", "Resists" or "Immune": the word beside a multiplier badge. */
internal fun multiplierWord(m: Double): String = weaknessLabel(m).second

/** Stats tab: level-50 values with bars, base column, BST, the SP card, and the abilities (D9) under them. */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, onOpenAbility: (String) -> Unit) {
    var info by rememberSaveable { mutableStateOf(false) }
    var natureOpen by rememberSaveable { mutableStateOf(false) }
    val selected = state.stats.first { it.stat == state.inputs.spStat }
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Level 50 · Champions", Modifier.weight(1f), style = t.caption, color = ink)
            Text("Base", style = t.caption, color = ink)
        }
        state.stats.forEach { StatLine(it) }
        Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().heightIn(min = 35.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Base stat total", Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                Text("${state.bst}", style = t.numberDense.copy(fontWeight = FontWeight.Bold))
            }
        }
        PixelCard(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp), contentGap = 0.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Stat Points", Modifier.weight(1f), style = t.eyebrowNow, color = ink)
                    Text(spHeader(selected), style = t.numberDense)
                }
                // A compact segmented row; it splits into rows on its own when the width is short.
                SegmentedControl(
                    Stat.entries.map { it.short + statMark(it, state.inputs.plus, state.inputs.minus) }, state.inputs.spStat.ordinal, { actions.onSpStat(Stat.entries[it]) }, Modifier.fillMaxWidth(),
                    contentDescriptions = Stat.entries.map(::statName),
                )
                SpSlider("SP", state.inputs.sp[state.inputs.spStat], actions::onSp, Modifier.heightIn(min = 48.dp), max = state.maxSpPerStat)
                val current = state.inputs.picked ?: state.nature ?: Nature.HARDY
                PixelButton(
                    natureButtonLabel(current), { natureOpen = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
                    shorter = listOf(natureButtonLabel(current).removePrefix("Nature: "), current.displayName),
                    spokenText = "Choose nature. " + natureButtonLabel(current),
                )
                Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(spCaption(state.spLeft, state.maxSpTotal, state.nature), Modifier.weight(1f), style = t.body, color = ink)
                    PixelIconButton(PixelIcons.info, if (info) "Hide what SP means" else "About Stat Points", { info = !info })
                }
                if (info) Text(spInfo(state.maxSpPerStat, state.maxSpTotal), style = t.body)
            }
        }
        AbilitiesTab(state.abilities, state.megaNotes, onOpenAbility)
    }
    if (natureOpen) PixelBottomSheet({ natureOpen = false }, title = "Nature") {
        NatureGrid(
            state.inputs.picked ?: state.nature ?: Nature.HARDY, { actions.onNature(it); natureOpen = false },
            Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        )
    }
}

private fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"
    Stat.SPA -> "Special Attack"; Stat.SPD -> "Special Defense"; Stat.SPE -> "Speed"
}

@Composable
private fun StatLine(row: StatRow) {
    val raised = row.value > row.zeroSp
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp).clearAndSetSemantics { contentDescription = "${statName(row.stat)} ${row.value}, base ${row.base}" + (if (raised) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(row.stat.short, Modifier.widthIn(min = 32.dp), style = t.body)
        Text(
            "${row.value}", Modifier.widthIn(min = 30.dp), style = t.numberDense.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End,
            color = if (raised) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        StatBar(row.zeroSp, row.value, Modifier.weight(1f))
        Text("${row.base}", Modifier.widthIn(min = 30.dp), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Spec 6.2 matchups; abilities count only when every ability the species can have does it ([ABILITY_RULE_NOTE]). */
@Composable
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // Measured outside the rows: every group shows symbols or none does (the chips get what the badge and word leave).
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        val symbols = groupsShowSymbols(groups.map { it.second }, maxWidth - MATCHUP_CHIPS_INSET)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelCard(contentPadding = PaddingValues(horizontal = 12.dp), contentGap = 0.dp) {
                Text("Damage taken by $name", Modifier.fillMaxWidth().heightIn(min = 36.dp), style = t.cardTitle)
                groups.forEach { (m, types) -> MatchupRow(m, types, symbols) }
                val neutral = ALL_TYPES.size - groups.sumOf { it.second.size }
                Text("Neutral (×1) from the other $neutral types. $ABILITY_RULE_NOTE", Modifier.padding(vertical = 8.dp), style = t.body, color = ink)
            }
            PixelCard(contentPadding = PaddingValues(12.dp), contentGap = 0.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        BittoImage(BittoPose.Thinking, 56.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Who beats $name?", style = t.cardTitle)
                            Text("The counter finder runs $name against your team, counting abilities, items and Speed.", style = t.body, color = ink)
                        }
                    }
                    PixelButton("Find counters", onOpenCounters, Modifier.fillMaxWidth(), icon = appIconVector(IconMeaning.Counters), spokenText = "Open counter finder")
                }
            }
        }
    }
}

/** What the badge, the word and the gaps take from a matchup row's width: 24 dp card padding, badge 40, word 52, two 12 dp gaps. */
private val MATCHUP_CHIPS_INSET = 140.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupRow(m: Double, types: List<String>, symbols: Boolean) {
    val t = MaterialTheme.pokiType
    val step = MaterialTheme.scales.multiplier.getValue(m)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = "${multiplierWord(m)}, ${multiplierSpoken(m)}: ${types.joinToString(", ").ifEmpty { "none" }}"
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp).clearAndSetSemantics { contentDescription = spoken },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                weaknessLabel(m).first, Modifier.widthIn(min = 40.dp).background(step.fill, PixelShapes.c2).padding(horizontal = 6.dp, vertical = 4.dp),
                style = t.label, color = step.ink, textAlign = TextAlign.Center,
            )
            Text(multiplierWord(m), Modifier.widthIn(min = 52.dp), style = t.body, color = ink)
            if (types.isEmpty()) Text("None", Modifier.weight(1f), style = t.body, color = ink)
            else FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { TypeChip(it, symbol = symbols) }
            }
        }
        PixelDivider()
    }
}
