package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.drawnSize
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Stat

/** A column of the stat tables: 32dp, 40 with large text. */
@Composable
internal fun statColumn(): Dp = if (isLargeText()) 40.dp else 32.dp

/** The stat table: name, base, bar and the level-50 value without Stat Points, then the base stat total. */
@Composable
internal fun StatBlock(rows: List<StatRow>, total: Int, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val large = isLargeText()
    StatTableRow(20.dp) {
        Spacer(Modifier.width(statColumn()))
        StatCell(STAT_BLOCK_HEAD.first, t.caption, soft = true)
        Spacer(Modifier.weight(1f))
        Text(STAT_BLOCK_HEAD.second, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
    rows.forEach { row ->
        StatTableRow(if (large) 28.dp else 24.dp, Modifier.clearAndSetSemantics { contentDescription = "${statName(row.stat)}, base ${row.base}, ${row.zeroSp} at level 50" }) {
            StatNameCell(row.stat.short)
            StatCell("${row.base}", t.numberDense)
            StatBar(row.base, Modifier.weight(1f))
            StatCell("${row.zeroSp}", t.numberDense.copy(fontWeight = FontWeight.SemiBold))
        }
    }
    StatTableRow(if (LocalWideDetail.current) 32.dp else 28.dp, Modifier.clearAndSetSemantics { contentDescription = totalSpoken(total) }) {
        StatNameCell("Total")
        StatCell("$total", t.numberDense.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun StatTableRow(height: Dp, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = height), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content,
)

@Composable
private fun StatNameCell(name: String) = Text(name, Modifier.width(statColumn()), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)

@Composable
internal fun StatCell(text: String, style: TextStyle, soft: Boolean = false, color: Color = Color.Unspecified) = Text(
    text, Modifier.width(statColumn()), style = style, color = if (soft) MaterialTheme.colorScheme.onSurfaceVariant else color, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
)

/**
 * The Stat Points of one Pokémon: how many are spent, then for each stat a slider, a number box and the level-50 value, green when the
 * nature raises it and red when it lowers it. [onSp] keeps the limits (66 in all, 32 in one stat).
 */
@Composable
internal fun SpRows(rows: List<StatRow>, sp: Stats, maxPerStat: Int, maxTotal: Int, onSp: (Stat, Int) -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 20.dp), horizontalArrangement = Arrangement.spacedBy(SP_GAP), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(spSpent(sp.total, maxTotal), style = t.caption, color = soft, maxLines = 1, softWrap = false)
            HelpButton(spHelp(maxPerStat, maxTotal), Modifier.drawnSize(32.dp, 20.dp), boxed = false)
        }
        Text("SP", Modifier.width(SP_BOX), style = t.caption, color = soft, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        StatCell(STAT_BLOCK_HEAD.second, t.caption, soft = true)
    }
    rows.forEach { row ->
        SpSlider(
            row.stat.short, sp[row.stat], { onSp(row.stat, it) }, Modifier.heightIn(min = 48.dp), max = maxPerStat, boxWidth = SP_BOX, spoken = statName(row.stat),
            end = {
                val colour = when { row.value > row.withSp -> MaterialTheme.pokiColors.success; row.value < row.withSp -> MaterialTheme.colorScheme.error; else -> Color.Unspecified }
                Text(
                    "${row.value}", Modifier.width(statColumn()).clearAndSetSemantics { contentDescription = spValueSpoken(row) }, style = t.numberDense, fontWeight = FontWeight.SemiBold,
                    color = colour, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                )
            },
        )
    }
}

/** What TalkBack says for a value made of Stat Points and a nature: "Speed 169 at level 50, raised by the nature". */
internal fun spValueSpoken(row: StatRow): String =
    "${statName(row.stat)} ${row.value} at level 50" + when { row.value > row.withSp -> ", raised by the nature"; row.value < row.withSp -> ", lowered by the nature"; else -> "" }

private val SP_GAP = 12.dp
private val SP_BOX = 44.dp

/** The table's column heads: the base stat and the level-50 value. */
internal val STAT_BLOCK_HEAD = "Base" to "Lv 50"

/** The Pokémon page's Total row aloud: it shows only "Total" and the number, so "Base stat total" is said here. */
internal fun totalSpoken(bst: Int): String = "Base stat total $bst"

internal fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"
    Stat.SPA -> "Special Attack"; Stat.SPD -> "Special Defense"; Stat.SPE -> "Speed"
}
