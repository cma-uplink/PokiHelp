package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.ranked.OneLineText

/**
 * The level-50 stat block shared by the Pokémon page and the team editor: Base on the left, the bar (base, Stat Points, nature up,
 * nature down), the level-50 value on the right with ▲/▼, then the key for the parts that apply.
 */
@Composable
internal fun StatBlock(rows: List<StatRow>, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.width(STAT_NAME_WIDTH))
            val (base, bar, level) = STAT_BLOCK_HEAD
            OneLineText(base, Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
            OneLineText(bar, Modifier.weight(1f), style = t.caption, color = ink)
            OneLineText(level, Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
        }
        rows.forEach { StatLine(it) }
        StatLegend(statLegendKinds(rows))
    }
}

/** The block's column heads: the base, the bar (Champions' stats), the level-50 value. "Level 50" is said once, by the last. */
internal val STAT_BLOCK_HEAD = listOf("Base", "Champions", "Lv 50")

/** The Pokémon page's Total row aloud: it shows only "Total" and the number, so "Base stat total" is said here. */
internal fun totalSpoken(bst: Int): String = "Base stat total $bst"

internal fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"
    Stat.SPA -> "Special Attack"; Stat.SPD -> "Special Defense"; Stat.SPE -> "Speed"
}

internal val STAT_NAME_WIDTH = 48.dp
internal val STAT_NUMBER_WIDTH = 52.dp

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
