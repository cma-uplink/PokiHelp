package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.dex.STAT_BLOCK_HEAD
import app.pokihelp.feature.dex.STAT_NAME_WIDTH
import app.pokihelp.feature.dex.STAT_NUMBER_WIDTH
import app.pokihelp.feature.dex.StatRow
import app.pokihelp.feature.dex.segments
import app.pokihelp.feature.dex.statLegendKinds
import app.pokihelp.feature.dex.statName
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.selection

/**
 * The slot editor's stat block (B26): the Pokémon page's block (Base, the bar, the level-50 value with ▲/▼, the key) where each
 * stat row is a 48 dp target. A tap makes that row the [active] one, and [editor] (its Stat Points slider) opens right under it,
 * so the old stat tab strip is gone. The active row (with its slider) has the selection's ink edge down its start side, no tinted
 * band (wave 3, item 9: one colour for every row that marks the current one); it reads aloud as selected.
 */
@Composable
internal fun SlotStatBlock(rows: List<StatRow>, active: Stat, onActive: (Stat) -> Unit, editor: @Composable (Stat) -> Unit) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = ROW_PAD), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.width(STAT_NAME_WIDTH))
            val (base, bar, level) = STAT_BLOCK_HEAD
            OneLineText(base, Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
            OneLineText(bar, Modifier.weight(1f), style = t.caption, color = ink)
            OneLineText(level, Modifier.width(STAT_NUMBER_WIDTH), style = t.caption, color = ink, textAlign = TextAlign.End)
        }
        rows.forEach { row ->
            val on = row.stat == active
            Column(
                Modifier.fillMaxWidth().then(
                    if (on) Modifier.recommendedEdge(MaterialTheme.selection.fill, 3.dp) else Modifier,
                ),
            ) {
                ActiveStatLine(row, on) { onActive(row.stat) }
                if (on) Column(Modifier.padding(start = ROW_PAD, end = ROW_PAD, bottom = 4.dp)) { editor(row.stat) }
            }
        }
        SlotStatLegend(statLegendKinds(rows))
    }
}

/** The rows' side room: the active row's ink edge sits in it. */
private val ROW_PAD = 6.dp

/** What a stat row says: its numbers. How to edit it is the click label ([EDIT_STAT_POINTS]), not words in the description. */
internal fun statRowSpoken(row: StatRow, active: Boolean): String {
    val raised = row.value > row.withSp
    val lowered = row.value < row.withSp
    val note = (if (row.value > row.zeroSp) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") +
        (if (raised) ", nature raises it" else if (lowered) ", nature lowers it" else "")
    return "${statName(row.stat)} ${row.value}, base ${row.base}$note"
}

/** TalkBack: "double-tap to edit its Stat Points" on a stat row that is not the open one. */
internal const val EDIT_STAT_POINTS = "edit its Stat Points"

@Composable
private fun ActiveStatLine(row: StatRow, active: Boolean, onClick: () -> Unit) {
    val raised = row.value > row.withSp
    val lowered = row.value < row.withSp
    val t = MaterialTheme.pokiType
    val numberColor = when {
        raised -> MaterialTheme.pokiColors.warning
        lowered -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val spoken = statRowSpoken(row, active)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(active, role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; selected = active; role = Role.Tab; onClick(if (active) null else EDIT_STAT_POINTS) { onClick(); true } }
            .padding(horizontal = ROW_PAD),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneLineText(row.stat.short, Modifier.width(STAT_NAME_WIDTH), style = if (active) t.body.copy(fontWeight = FontWeight.SemiBold) else t.body)
        OneLineText("${row.base}", Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        StatBar(row.segments(), Modifier.weight(1f))
        val shown = buildAnnotatedString {
            if (raised || lowered) withStyle(SpanStyle(fontSize = t.numberDense.fontSize * 0.7f)) { append(if (raised) "\u25B2" else "\u25BC") }
            append("${row.value}")
        }
        OneLineText(shown, Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense.copy(fontWeight = FontWeight.Bold), color = numberColor, textAlign = TextAlign.End)
    }
}

/** The bars' key, as the Pokémon page draws it: only the parts that apply, on one line. */
@Composable
private fun SlotStatLegend(kinds: List<BarSegmentKind>) {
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
    OneLineText(text, Modifier.fillMaxWidth().heightIn(min = 20.dp).padding(top = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
