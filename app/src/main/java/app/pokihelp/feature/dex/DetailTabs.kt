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
import androidx.compose.foundation.layout.Spacer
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
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.width(STAT_NAME_WIDTH))
            OneLineText("Base", Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
            OneLineText("Level 50 · Champions", Modifier.weight(1f), style = t.caption, color = ink)
            OneLineText("Lv 50", Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
        }
        state.stats.forEach { StatLine(it) }
        StatLegend(statLegendKinds(state.stats))
        Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().heightIn(min = 35.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OneLineText("Total", Modifier.width(STAT_NAME_WIDTH), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                OneLineText("${state.bst}", Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End)
                OneLineText("Base stat total", Modifier.weight(1f), style = t.caption, color = ink)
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
                    Text(spCaption(state.spLeft, state.maxSpTotal), Modifier.weight(1f), style = t.body, color = ink)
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

private val STAT_NAME_WIDTH = 48.dp
private val STAT_NUMBER_WIDTH = 52.dp

/** The bars' key: only the parts that apply, one line (shrinks to a floor, then ends in an ellipsis), squares in the bar colours. */
@Composable
private fun StatLegend(kinds: List<BarSegmentKind>) {
    if (kinds.isEmpty()) return
    val p = MaterialTheme.pokiColors
    val err = MaterialTheme.colorScheme.error
    val text = buildAnnotatedString {
        kinds.forEachIndexed { i, k ->
            if (i > 0) append("  ")
            val (color, label) = when (k) {
                BarSegmentKind.BASE -> p.value to "Stat"
                BarSegmentKind.SP -> p.success to "Stat Points"
                BarSegmentKind.NATURE_UP -> p.accentStep to "Nature +10%"
                else -> err to "Nature \u221210%"
            }
            withStyle(SpanStyle(color = color)) { append("\u25A0") }
            append(" $label")
        }
    }
    OneLineText(text, Modifier.fillMaxWidth().heightIn(min = 20.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatLine(row: StatRow) {
    val raised = row.value > row.withSp
    val lowered = row.value < row.withSp
    val t = MaterialTheme.pokiType
    val numberColor = when {
        raised -> MaterialTheme.pokiColors.warning // amber, text-safe in both modes: the same "nature gain" meaning as the gold bar part
        lowered -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val note = (if (row.value > row.zeroSp) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") +
        (if (raised) ", nature raises it" else if (lowered) ", nature lowers it" else "")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp).clearAndSetSemantics { contentDescription = "${statName(row.stat)} ${row.value}, base ${row.base}$note" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneLineText(row.stat.short, Modifier.width(STAT_NAME_WIDTH), style = t.body)
        OneLineText("${row.base}", Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        StatBar(row.segments(), Modifier.weight(1f))
        val shown = buildAnnotatedString {
            if (raised || lowered) withStyle(SpanStyle(fontSize = t.numberDense.fontSize * 0.7f)) { append(if (raised) "\u25B2" else "\u25BC") }
            append("${row.value}")
        }
        OneLineText(shown, Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense.copy(fontWeight = FontWeight.Bold), color = numberColor, textAlign = TextAlign.End)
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
