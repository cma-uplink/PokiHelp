package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.domain.ALL_TYPES

/**
 * Md is the 24dp handoff chip; Sm (density pass) is a 20dp chip with an 11sp label for list rows and dense cards. [symbol] is
 * the box its [TypeIcon] is picked for: it draws 11-16dp tall in Sm and up to 18dp in Md, inside the chip's border.
 */
enum class ChipSize(val height: Dp, val symbol: Dp) { Sm(20.dp, 14.dp), Md(24.dp, 16.dp) }

/** Between a type's symbol and its name. */
private val SYMBOL_GAP = 3.dp

/** Marks a chip for [TypeChipFlow]: its least width is the name alone, its full width adds the symbol. */
private const val CHIP_ID = "type-chip"

/** For a small group holding one chip ("chip + mark"), so [TypeChipFlow] treats it as the chip. */
internal fun Modifier.asTypeChip(): Modifier = layoutId(CHIP_ID)

/**
 * Always shows the type name, so color is never the only signal. 2dp bottom bevel in the type's rim color. The type's symbol
 * goes before the name; it is dropped where the name would not fit beside it, or when [symbol] is false (rows whose other
 * words need the room). Put chips that share a line in a [TypeChipFlow].
 */
@Composable
fun TypeChip(type: String, modifier: Modifier = Modifier, size: ChipSize = ChipSize.Md, symbol: Boolean = true) {
    val c = LocalPokiTypeColors.current[type]
    val ext = MaterialTheme.pokiColors
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier.asTypeChip().height(size.height).pixelSurface(
            shape = PixelShapes.c2, fill = c.chip, borderColor = outline, shadowColor = ext.shadow, shadowOffset = 2.dp,
            bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = SlabDepth.Low, ramp = SlabRamp(ext.bevelHi, c.accent, c.rim, outline),
        ).padding(horizontal = if (size == ChipSize.Sm) narrowPad(6.dp, 4.dp) else narrowPad(8.dp, 6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val label = MaterialTheme.pokiType.label
        SymbolAndName(type, size.symbol, symbol) {
            PixelText(
                type.uppercase(), color = c.onChip, spokenText = type.replaceFirstChar { it.uppercase() },
                style = if (size == ChipSize.Sm) label.scaledBy(11f / LabelSp) else label,
            )
        }
    }
}

/** The width a chip's symbol and its gap add at [size]. */
@Composable
internal fun chipSymbolWidth(size: ChipSize): Dp = typeIconSide(size.symbol) + SYMBOL_GAP

/** [type]'s symbol, then its one-line [name]; the symbol is left out when both do not fit, or when [symbol] is false. */
@Composable
internal fun SymbolAndName(type: String, symbolSize: Dp, symbol: Boolean = true, name: @Composable () -> Unit) =
    Layout({ name(); if (symbol) TypeIcon(type, size = symbolSize) }, measurePolicy = SymbolAndNamePolicy)

private object SymbolAndNamePolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val icon = measurables.getOrNull(1)?.measure(Constraints())
        val lead = icon?.let { it.width + SYMBOL_GAP.roundToPx() } ?: 0
        val shown = icon?.takeIf { lead + measurables[0].maxIntrinsicWidth(Constraints.Infinity) <= constraints.maxWidth }
        val start = if (shown == null) 0 else lead
        val name = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0).offset(horizontal = -start))
        // The name sets the height; the symbol is centred on it, so it never makes a chip or a row taller.
        return layout(constraints.constrainWidth(start + name.width), constraints.constrainHeight(name.height)) {
            shown?.place(0, (name.height - shown.height) / 2)
            name.place(start, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables[0].maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables[0].maxIntrinsicWidth(height) + (measurables.getOrNull(1)?.let { it.maxIntrinsicWidth(Constraints.Infinity) + SYMBOL_GAP.roundToPx() } ?: 0)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables[0].maxIntrinsicHeight(width)
}

/** Indices of [widths] wrapped greedily into lines of at most [max], [gap] apart. */
internal fun flowLines(widths: List<Int>, gap: Int, max: Int): List<List<Int>> {
    val lines = mutableListOf<MutableList<Int>>()
    var x = 0
    widths.forEachIndexed { i, w ->
        if (lines.isEmpty() || w > max - x - gap) { lines += mutableListOf(i); x = w } else { lines.last() += i; x += gap + w }
    }
    return lines
}

/** The widths chips take: with their symbols ([full]), unless that needs more lines than the names alone ([compact]). */
internal fun chipWidths(full: List<Int>, compact: List<Int>, gap: Int, max: Int): List<Int> =
    if (full.any { it > max } || flowLines(full, gap, max).size > flowLines(compact, gap, max).size) compact else full

/**
 * A wrapping row of [TypeChip]s and whatever sits beside them, centred on each line. Either all its chips show their symbols,
 * or none do because the symbols would add a line: the row never grows taller for them.
 */
@Composable
fun TypeChipFlow(
    modifier: Modifier = Modifier, gap: Dp = 6.dp, lineGap: Dp = 4.dp, align: Alignment.Horizontal = Alignment.Start, content: @Composable () -> Unit,
) = Layout(content, modifier) { measurables, constraints ->
    val full = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
    val compact = measurables.mapIndexed { i, m -> if (m.layoutId == CHIP_ID) m.minIntrinsicWidth(Constraints.Infinity) else full[i] }
    val widths = chipWidths(full, compact, gap.roundToPx(), constraints.maxWidth)
    val placed = measurables.mapIndexed { i, m -> m.measure(Constraints(maxWidth = minOf(widths[i], constraints.maxWidth))) }
    val lines = flowLines(placed.map { it.width }, gap.roundToPx(), constraints.maxWidth)
    val lineWidths = lines.map { l -> l.sumOf { placed[it].width } + gap.roundToPx() * (l.size - 1) }
    val lineHeights = lines.map { l -> l.maxOf { placed[it].height } }
    val width = constraints.constrainWidth(lineWidths.maxOrNull() ?: 0)
    val height = lineHeights.sum() + lineGap.roundToPx() * (lines.size - 1).coerceAtLeast(0)
    layout(width, constraints.constrainHeight(height)) {
        var y = 0
        lines.forEachIndexed { n, l ->
            var x = align.align(lineWidths[n], width, LayoutDirection.Ltr)
            l.forEach { i -> placed[i].placeRelative(x, y + (lineHeights[n] - placed[i].height) / 2); x += placed[i].width + gap.roundToPx() }
            y += lineHeights[n] + lineGap.roundToPx()
        }
    }
}

@Composable
internal fun TypeChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ALL_TYPES.forEach { TypeChip(it) }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() = PokiHelpTheme(darkTheme = false) { Surface { TypeChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TypeChipDark() = PokiHelpTheme(darkTheme = true) { Surface { TypeChipSamples() } }
