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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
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
import kotlin.math.ceil

/**
 * Md is the 24dp handoff chip; Sm (density pass) is a 20dp chip with an 11sp label for list rows and dense cards. [symbol] is
 * the box its [TypeIcon] is picked for: it draws 11-16dp tall in Sm and up to 18dp in Md, inside the chip's border.
 */
enum class ChipSize(val height: Dp, val symbol: Dp) { Sm(20.dp, 14.dp), Md(24.dp, 16.dp) }

/** Between a type's symbol and its name. */
private val SYMBOL_GAP = 3.dp

/** Marks a chip for [TypeChipFlow]: its least width is the name alone, its full width adds the symbol. */
internal const val CHIP_ID = "type-chip"

/** Letters in the longest type names ("Electric", "Fighting"). */
internal val LONGEST_TYPE = ALL_TYPES.maxOf { it.length }

/** One letter of the label font in em: Departure Mono's 7/11 plus the label's 0.01 tracking. */
internal const val LABEL_LETTER_EM = 7f / 11f + 0.01f

/**
 * Always shows the type name, so color is never the only signal. 2dp bottom bevel in the type's rim color. The type's symbol
 * goes before the name; it is dropped where the longest type name would not fit beside it (so chips in equally wide columns
 * agree), or when [symbol] is false. Put chips that share a line in a [TypeChipFlow]; rows of a list decide once, with
 * [rowShowsSymbols], and cards with [groupsShowSymbols].
 */
@Composable
fun TypeChip(type: String, modifier: Modifier = Modifier, size: ChipSize = ChipSize.Md, symbol: Boolean = true) {
    val c = LocalPokiTypeColors.current[type]
    val ext = MaterialTheme.pokiColors
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier.layoutId(CHIP_ID).height(size.height).pixelSurface(
            shape = PixelShapes.c2, fill = c.chip, borderColor = outline, shadowColor = ext.shadow, shadowOffset = 2.dp,
            bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = SlabDepth.Low, ramp = SlabRamp(ext.bevelHi, c.accent, c.rim, outline),
        ).padding(horizontal = chipPad(size)),
        contentAlignment = Alignment.Center,
    ) {
        val label = MaterialTheme.pokiType.label
        SymbolAndName(type, size.symbol, symbol) {
            PixelText(
                type.uppercase(), color = c.onChip, spokenText = type.replaceFirstChar { it.uppercase() },
                style = if (size == ChipSize.Sm) label.scaledBy(SM_LABEL) else label,
            )
        }
    }
}

private const val SM_LABEL = 11f / LabelSp

@Composable
private fun chipPad(size: ChipSize): Dp = if (size == ChipSize.Sm) narrowPad(6.dp, 4.dp) else narrowPad(8.dp, 6.dp)

/**
 * A chip with a small [mark] after it ("immune thanks to an ability"), as one item of a [TypeChipFlow]. The mark keeps its size;
 * the chip gives up its symbol first.
 */
@Composable
internal fun MarkedTypeChip(type: String, mark: @Composable () -> Unit) =
    Layout({ TypeChip(type); mark() }, Modifier.layoutId(CHIP_ID), MarkedChipPolicy)

internal object MarkedChipPolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val marks = measurables.drop(1).map { it.measure(Constraints()) }
        val gap = MARK_GAP.roundToPx()
        val chip = measurables[0].measure(Constraints(maxWidth = constraints.maxWidth).offset(horizontal = -marks.sumOf { it.width + gap }))
        val height = (marks + chip).maxOf { it.height }
        return layout(constraints.constrainWidth(chip.width + marks.sumOf { it.width + gap }), constraints.constrainHeight(height)) {
            var x = 0
            (listOf(chip) + marks).forEach { it.placeRelative(x, (height - it.height) / 2); x += it.width + gap }
        }
    }
}

private val MARK_GAP = 4.dp

/** The width a chip's symbol and its gap add at [size]. */
@Composable
internal fun chipSymbolWidth(size: ChipSize): Dp = typeIconSide(size.symbol) + SYMBOL_GAP

/**
 * [type]'s symbol, then its one-line [name] in the label font; the symbol is left out when [symbol] is false, or when it and
 * the longest type name would not fit, so tiles of one width all show it or none do.
 */
@Composable
internal fun SymbolAndName(type: String, symbolSize: Dp, symbol: Boolean = true, name: @Composable () -> Unit) =
    Layout({ name(); if (symbol) TypeIcon(type, size = symbolSize) }, measurePolicy = remember(type) { SymbolAndNamePolicy(type.length) })

internal class SymbolAndNamePolicy(private val letters: Int) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val icon = measurables.getOrNull(1)?.measure(Constraints())
        val lead = icon?.let { it.width + SYMBOL_GAP.roundToPx() } ?: 0
        // The label font is monospaced, so this name's width gives the longest name's.
        val longest = measurables[0].maxIntrinsicWidth(Constraints.Infinity) * LONGEST_TYPE / letters
        val shown = icon?.takeIf { lead + longest <= constraints.maxWidth && it.height <= constraints.maxHeight }
        val start = if (shown == null) 0 else lead
        val name = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0).offset(horizontal = -start))
        // The name sets the height; the symbol is centred on it, so it never makes a chip or a row taller.
        return layout(constraints.constrainWidth(start + name.width), constraints.constrainHeight(name.height)) {
            shown?.placeRelative(0, (name.height - shown.height) / 2)
            name.placeRelative(start, 0)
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

/** [chipWidths] for whole [groups] of type names before they are laid out: symbols only if no group wraps to more lines with them. */
internal fun groupsFitSymbols(groups: List<List<String>>, letterPx: Float, padPx: Int, symbolPx: Int, gapPx: Int, maxPx: Int): Boolean = groups.all { g ->
    val names = g.map { ceil(it.length * letterPx).toInt() + 2 * padPx }
    val full = names.map { it + symbolPx }
    chipWidths(full, names, gapPx, maxPx) == full
}

@Composable
private fun smLetter(): TextUnit = MaterialTheme.pokiType.label.fontSize * (SM_LABEL * LABEL_LETTER_EM)

/** Two Sm chips of the longest type names with their symbols, [gapPx] apart. */
internal fun pairPx(letterPx: Float, padPx: Int, symbolPx: Int, gapPx: Int): Int = 2 * (ceil(LONGEST_TYPE * letterPx).toInt() + 2 * padPx + symbolPx) + gapPx

/** [pairPx] here and now: what a list's rows need for their chips to show symbols on one line ([rowShowsSymbols]). */
@Composable
internal fun widestPairPx(): Int {
    val letter = smLetter()
    val pad = chipPad(ChipSize.Sm)
    val symbol = chipSymbolWidth(ChipSize.Sm)
    return with(LocalDensity.current) { pairPx(letter.toPx(), pad.roundToPx(), symbol.roundToPx(), 6.dp.roundToPx()) }
}

/** One answer for a card whose Sm chips wrap in [width] on every row: all its [groups] of types show symbols, or none do. */
@Composable
internal fun groupsShowSymbols(groups: List<List<String>>, width: Dp, gap: Dp = 6.dp): Boolean {
    val letter = smLetter()
    val pad = chipPad(ChipSize.Sm)
    val symbol = chipSymbolWidth(ChipSize.Sm)
    val density = LocalDensity.current
    return remember(groups, width, gap, letter, pad, symbol, density) {
        with(density) { groupsFitSymbols(groups, letter.toPx(), pad.roundToPx(), symbol.roundToPx(), gap.roundToPx(), width.roundToPx()) }
    }
}

/**
 * A wrapping row of [TypeChip]s and whatever sits beside them, centred on each line. Either all its chips show their symbols,
 * or none do because the symbols would add a line: the row never grows taller for them.
 *
 * It asks every child for its intrinsic widths, so never put a `BoxWithConstraints`, a `SubcomposeLayout` or anything built on
 * one (`PixelButton`, lazy lists) in [content]: those throw.
 */
@Composable
fun TypeChipFlow(
    modifier: Modifier = Modifier, gap: Dp = 6.dp, lineGap: Dp = 4.dp, align: Alignment.Horizontal = Alignment.Start, content: @Composable () -> Unit,
) = Layout(content, modifier, remember(gap, lineGap, align) { ChipFlowPolicy(gap, lineGap, align) })

internal class ChipFlowPolicy(private val gap: Dp, private val lineGap: Dp, private val align: Alignment.Horizontal) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val full = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val compact = measurables.mapIndexed { i, m -> if (m.layoutId == CHIP_ID) m.minIntrinsicWidth(Constraints.Infinity) else full[i] }
        val symbols = chipWidths(full, compact, gap.roundToPx(), constraints.maxWidth) == full
        val placed = measurables.mapIndexed { i, m ->
            // A chip with its symbol is measured without a limit (it fits), one without it at exactly its name's width.
            m.measure(if (symbols && m.layoutId == CHIP_ID) Constraints() else Constraints(maxWidth = minOf(compact[i], constraints.maxWidth)))
        }
        val lines = flowLines(placed.map { it.width }, gap.roundToPx(), constraints.maxWidth)
        val lineWidths = lines.map { l -> l.sumOf { placed[it].width } + gap.roundToPx() * (l.size - 1) }
        val lineHeights = lines.map { l -> l.maxOf { placed[it].height } }
        val width = constraints.constrainWidth(lineWidths.maxOrNull() ?: 0)
        val height = lineHeights.sum() + lineGap.roundToPx() * (lines.size - 1).coerceAtLeast(0)
        return layout(width, constraints.constrainHeight(height)) {
            var y = 0
            lines.forEachIndexed { n, l ->
                // Aligned as if left to right; placeRelative then mirrors the whole line in a right-to-left layout.
                var x = align.align(lineWidths[n], width, LayoutDirection.Ltr)
                l.forEach { i -> placed[i].placeRelative(x, y + (lineHeights[n] - placed[i].height) / 2); x += placed[i].width + gap.roundToPx() }
                y += lineHeights[n] + lineGap.roundToPx()
            }
        }
    }
}

@Composable
internal fun TypeChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ALL_TYPES.forEach { TypeChip(it) }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() = PokiHelpTheme(darkTheme = false) { Surface { TypeChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TypeChipDark() = PokiHelpTheme(darkTheme = true) { Surface { TypeChipSamples() } }
