package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.segmentRowSizes
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

/** How the six level-stat cells lay out: [cols] per row (6, else 3+3) and the value style index (biggest first). */
internal data class StatGridFit(val cols: Int, val styleIndex: Int)

/** [cellPx] = widest cell per style, biggest first. Six columns in the biggest style that fits, else 3+3 likewise, else 3+3 smallest. */
internal fun statGridFit(cellPx: List<Int>, availablePx: Int, gapPx: Int): StatGridFit {
    for (cols in intArrayOf(6, 3)) {
        val i = cellPx.indexOfFirst { cols * it + (cols - 1) * gapPx <= availablePx }
        if (i >= 0) return StatGridFit(cols, i)
    }
    return StatGridFit(3, cellPx.lastIndex.coerceAtLeast(0))
}

/** The six final stats, label over value; the label [nature] raises is green and the one it lowers red, which TalkBack says in words. [sp] adds each stat's Stat Points under it. */
@Composable
internal fun StatGrid(stats: Stats, nature: Nature, sp: Stats? = null) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // One size: the label above each value ("SpA+", "252 SP") is at least as wide as the value, so a smaller value never narrowed a cell.
    val numberStyles = remember(t) { listOf(t.numberDense.copy(fontWeight = FontWeight.SemiBold)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val availablePx = with(density) { maxWidth.roundToPx() }
        val gapPx = with(density) { Spacing.xs.roundToPx() }
        // Widest cell (label over value) per style, measured with the styles they render in.
        val fit = remember(stats, sp, numberStyles, availablePx, gapPx, density, measurer) {
            val small = Stat.entries.map { it.short } + Stat.entries.mapNotNull { st -> sp?.let { "${it[st]} SP" } }
            val labelPx = small.maxOf { measurer.measure(it, t.caption, softWrap = false, maxLines = 1).size.width }
            statGridFit(
                numberStyles.map { st -> maxOf(labelPx, Stat.entries.maxOf { measurer.measure(stats[it].toString(), st, softWrap = false, maxLines = 1).size.width }) },
                availablePx, gapPx,
            )
        }
        val all = Stat.entries.toList()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            var next = 0
            segmentRowSizes(all.size, fit.cols).forEach { n ->
                val rowStats = all.subList(next, next + n).also { next += n }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    rowStats.forEach { stat ->
                        val mark = when (stat) { nature.plus -> "+"; nature.minus -> "−"; else -> "" }
                        Column(
                            Modifier.weight(1f).semantics(mergeDescendants = true) {
                                contentDescription = "${stat.short} ${stats[stat]}" + when (mark) { "+" -> ", raised by nature"; "−" -> ", lowered by nature"; else -> "" } +
                                    sp?.let { ", ${it[stat]} Stat Points" }.orEmpty()
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stat.short, style = t.caption, color = when (mark) { "+" -> MaterialTheme.pokiColors.success; "−" -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant }, maxLines = 1, softWrap = false)
                            Text(stats[stat].toString(), style = numberStyles[fit.styleIndex], maxLines = 1, softWrap = false)
                            if (sp != null) Text("${sp[stat]} SP", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
