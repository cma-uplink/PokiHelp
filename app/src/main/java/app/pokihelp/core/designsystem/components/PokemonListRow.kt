package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.pixelBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.Dense
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.PokiTypography
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density

/** Between the type symbols after a name. */
private val SYMBOL_GAP = 4.dp

/** Between the number, the name and the symbols after it. */
private val NAME_GAP = 8.dp

/** What [count] type symbols take beside the name: each [iconPx] wide, [gapPx] apart, and [nameGapPx] after the name. 0 for none. */
internal fun symbolsRoomPx(count: Int, iconPx: Int, gapPx: Int, nameGapPx: Int): Int =
    if (count == 0) 0 else nameGapPx + count * iconPx + (count - 1) * gapPx

/** Gap between the sprite, the text column and the value. */
private val ROW_GAP = 10.dp

/** The one list row's two heights: 48dp with a 32dp sprite, or 56dp with a 40dp sprite where the picture matters more. */
enum class RowSize(val height: Dp, val sprite: Dp) { Row(48.dp, Sprites.inline), Sprite(56.dp, Sprites.row), Dex(48.dp, Sprites.row) }

/**
 * The one list row, in two columns: the sprite tile; the muted dex number, Inter 600 name and the types' symbols after it; and
 * one value slot at the end, right-aligned. The value never wraps under the name: when the row is narrow for its text size, its
 * label goes under the number instead ([valueStacks]), on every row of the list alike.
 */
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
    owned: Boolean = false, // My Pokémon: the green check badge, and ", owned" in the spoken row
    note: (@Composable () -> Unit)? = null, // a line under the types, spoken with the row ("Not in Champions yet")
    trailingIcon: ImageVector? = null, // a glyph before [trailingValue] when the value is a status word
    size: RowSize = RowSize.Row,
    shiny: Boolean = false, // own Pokémon only: the shiny sprite, and ", shiny" after the name in the spoken row
    numberColumn: Boolean = false, // Dex list: the number in its own right-aligned cell, name and symbols on one line
) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val styles = remember(t) { rowStyles(t) }
    // The name gives up this much for the symbols after it.
    val numberCell = rememberDexNumberCellWidth()
    val symbolsPx = with(density) { symbolsRoomPx(types.size, typeIconSide(ChipSize.Symbol.symbol).roundToPx(), SYMBOL_GAP.roundToPx(), NAME_GAP.roundToPx()) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = !numberColumn && valueStacks(maxWidth.value, density.fontScale)
        val (style, symbolsBelow) = remember(name, number, trailingValue, trailingLabel, t, density, measurer, constraints.maxWidth, symbolsPx, size, trailingIcon == null, numberColumn) {
            if (numberColumn) return@remember 1 to false // one line with an ellipsis: nothing to measure
            val m = rowMeasure(name, number, trailingValue, trailingLabel, t, density, measurer, if (trailingIcon == null) 0.dp else TRAILING_ICON, stacked)
            val below = symbolsBelow(m, constraints.maxWidth, density, size.sprite, symbolsPx)
            rowStyleIndex(m, constraints.maxWidth, density, size.sprite, if (below) 0 else symbolsPx) to below
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = size.height).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (numberColumn) NAME_GAP else ROW_GAP)) {
            Box {
                SpriteSlot(spriteId, types.firstOrNull() ?: "normal", size.sprite, spriteModifier, shiny = shiny, contentDescription = null)
                if (owned) OwnedBadge(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
            }
            if (numberColumn) {
                Text(number.toString().padStart(4, '0'), Modifier.width(numberCell), style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(NAME_GAP), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f, fill = false).realName(if (shiny) "$name, shiny" else name), style = styles[1], maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(SYMBOL_GAP)) { types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
                    }
                    note?.invoke()
                }
            } else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(NAME_GAP), verticalAlignment = Alignment.CenterVertically) {
                    Text(number.toString(), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen .
                    Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).realName(if (shiny) "$name, shiny" else name), style = styles[style], textAlign = TextAlign.Start)
                    if (!symbolsBelow) Row(horizontalArrangement = Arrangement.spacedBy(SYMBOL_GAP)) { types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
                }
                // No room beside the name for its longest word: the symbols sit under it instead.
                if (symbolsBelow) Row(horizontalArrangement = Arrangement.spacedBy(SYMBOL_GAP)) { types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
                note?.invoke()
            }
            if (trailingValue != null) TrailingValue(trailingValue, trailingLabel, trailingIcon, stacked)
        }
        // Last in the merged row, so TalkBack reads "..., owned".
        if (owned) Box(Modifier.matchParentSize().semantics { text = AnnotatedString("owned") })
        }
    }
}

/** 14dp green square (Q67: gold is for selection), ink outline, stepped corners, 10dp check, tucked into the sprite's top-end
 * corner so it hides little of the Pokémon (spec 6.3). The row speaks "owned". */
@Composable
private fun OwnedBadge(modifier: Modifier) = Box(
    modifier.size(14.dp).background(MaterialTheme.pokiColors.success, PixelShapes.c2).pixelBorder(color = VoxelIcons.INK, shape = PixelShapes.c2),
    contentAlignment = Alignment.Center,
) { PixelIcon(PixelIcons.check, null, size = 10.dp, tint = MaterialTheme.pokiColors.onSuccess) }

/** "600 BST" on one baseline, or the label (or the glyph) and the value on two right-aligned lines when [stacked]. */
@Composable
private fun TrailingValue(value: String, label: String?, icon: ImageVector?, stacked: Boolean) {
    val t = MaterialTheme.pokiType
    val number: @Composable (Modifier) -> Unit = { Text(value, it, style = t.numberDense, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) }
    // Stacked, the glyph stays beside the value, so a row with one is no taller than the others.
    if (stacked) Column(horizontalAlignment = Alignment.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(TRAILING_GAP), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) PixelIcon(icon, null, size = TRAILING_ICON)
            number(Modifier)
        }
        if (label != null) Text(label, style = t.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    } else Row(horizontalArrangement = Arrangement.spacedBy(TRAILING_GAP), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) PixelIcon(icon, null, size = TRAILING_ICON)
        number(Modifier.alignByBaseline())
        if (label != null) Text(label, Modifier.alignByBaseline(), style = t.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}

/** The Dex row's number cell: 34dp, or wider when four digits of the number style need more at this text size. */
internal fun dexNumberCellWidth(fourDigitsPx: Int, density: Density): Dp = with(density) { maxOf(34.dp, fourDigitsPx.toDp()) }

/** One width for the Dex rows' number cells and the "No." head, measured from the widest number ("0000"). */
@Composable
fun rememberDexNumberCellWidth(): Dp {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(t, measurer, density) {
        dexNumberCellWidth(measurer.measure("0000", t.numberDense.copy(fontWeight = FontWeight.Normal), softWrap = false, maxLines = 1).size.width, density)
    }
}

private val TRAILING_ICON = 16.dp
private val TRAILING_GAP = 4.dp

/** Under this many dp per unit of font scale, a value beside its label leaves too little room for the name and two type chips. */
private const val STACK_VALUE_DP = 260f

/**
 * Whether a list's value column puts the label under the value ("525" over "BST"). Decided from the row width and the text
 * size only, never from a row's own text, so every row of a list gets the same column.
 */
fun valueStacks(rowDp: Float, fontScale: Float): Boolean = rowDp / fontScale < STACK_VALUE_DP

/** Per name style, biggest first: [full] is the whole name on one line, [widest] its widest unbreakable piece. */
internal class RowMeasure(val full: List<Int>, val widest: List<Int>, val numberPx: Int, val trailingPx: Int)

internal fun rowStyles(t: PokiTypography) = listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.SemiBold))

private fun rowMeasure(
    name: String, number: Int, trailingValue: String?, trailingLabel: String?,
    t: PokiTypography, density: Density, measurer: TextMeasurer, icon: Dp, stacked: Boolean,
): RowMeasure {
    fun width(s: String, st: TextStyle) = measurer.measure(s, st, softWrap = false, maxLines = 1).size.width
    val styles = rowStyles(t)
    return RowMeasure(
        styles.map { width(name, it) }, styles.map { st -> nameWords(name).maxOf { width(it, st) } }, width(number.toString(), t.numberDense),
        trailingPx = trailingPx(
            with(density) { icon.roundToPx() }, trailingValue?.let { width(it, t.numberDense.copy(fontWeight = FontWeight.Medium)) },
            trailingLabel?.let { width(it, t.label) }, stacked, with(density) { TRAILING_GAP.roundToPx() },
        ),
    )
}

/** The value column's width: glyph, value and label in a row, or the label under the glyph and value when [stacked]. 0 without a value. */
internal fun trailingPx(iconPx: Int, valuePx: Int?, labelPx: Int?, stacked: Boolean, gapPx: Int): Int {
    if (valuePx == null) return 0
    val withIcon = if (iconPx > 0) iconPx + gapPx + valuePx else valuePx
    return if (stacked) maxOf(withIcon, labelPx ?: 0) else withIcon + (labelPx?.let { gapPx + it } ?: 0)
}

/** The text column's width (number, name, chips): the row less the sprite and its gap, and the value column and its gap. */
internal fun rowTextPx(rowPx: Int, trailingPx: Int, density: Density, sprite: Dp = Dense.listSprite): Int = with(density) {
    rowPx - (sprite + ROW_GAP).roundToPx() - if (trailingPx > 0) trailingPx + ROW_GAP.roundToPx() else 0
}

/** Room for the name: the text column less the number and the 8dp after it, and the [symbolsPx] of type symbols. */
internal fun rowNamePx(rowPx: Int, m: RowMeasure, density: Density, sprite: Dp = Dense.listSprite, symbolsPx: Int = 0): Int =
    rowTextPx(rowPx, m.trailingPx, density, sprite) - m.numberPx - with(density) { 8.dp.roundToPx() } - symbolsPx

/** True when even the smallest style's longest word does not fit beside [symbolsPx] of type symbols: they go under the name. */
internal fun symbolsBelow(m: RowMeasure, rowPx: Int, density: Density, sprite: Dp, symbolsPx: Int): Boolean =
    m.widest.last() > rowNamePx(rowPx, m, density, sprite, symbolsPx)

/** The biggest style that keeps the whole name on one line; else the biggest whose words all fit, and the name takes two lines. */
internal fun rowStyleIndex(m: RowMeasure, rowPx: Int, density: Density, sprite: Dp = Dense.listSprite, symbolsPx: Int = 0): Int {
    val room = rowNamePx(rowPx, m, density, sprite, symbolsPx)
    return firstFitting(m.full, room).takeIf { it >= 0 } ?: firstFitting(m.widest, room).takeIf { it >= 0 } ?: m.widest.lastIndex
}

@Composable
internal fun PokemonRowSamples() = Column(Modifier.padding(16.dp)) {
    PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), null, trailingValue = "600", trailingLabel = "BST", onClick = {})
    PixelDivider()
    PokemonListRow(980, "Tatsugiri-Stretchy-Mega", listOf("Dragon", "Water"), null, trailingValue = "575", trailingLabel = "BST", onClick = {})
    PixelDivider()
    PokemonListRow(727, "Incineroar", listOf("Fire", "Dark"), null, onClick = {}, owned = true)
    PixelDivider()
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun RowNarrowLargeText() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
