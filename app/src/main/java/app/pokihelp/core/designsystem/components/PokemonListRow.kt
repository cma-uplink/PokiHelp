package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.pixelBorder
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.Dense
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.PokiTypography
import androidx.compose.ui.unit.Density

/** Between the type symbols after a name. */
private val SYMBOL_GAP = 4.dp

/** Between the number, the name and the symbols after it. */
internal val NAME_GAP = 8.dp

/** What [count] type symbols take beside the name: each [iconPx] wide, [gapPx] apart, and [nameGapPx] after the name. 0 for none. */
internal fun symbolsRoomPx(count: Int, iconPx: Int, gapPx: Int, nameGapPx: Int): Int =
    if (count == 0) 0 else nameGapPx + count * iconPx + (count - 1) * gapPx

/** Gap between the sprite, the text column and the value. */
internal val ROW_GAP = 10.dp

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
    trailingSpoken: String? = null, // what TalkBack reads for the value when its label is not printed ("BST 525")
    rowPeek: Boolean = true, // item 22: a long press anywhere on a tappable row peeks; false where the row's long press means something else
) {
    val t = MaterialTheme.pokiType
    val density = LocalDensity.current
    val metrics = rowMetrics()
    val styles = remember(t) { rowStyles(t) }
    // The name gives up this much for the symbols after it.
    val symbolsPx = with(density) { symbolsRoomPx(types.size, typeIconSide(ChipSize.Symbol.symbol).roundToPx(), SYMBOL_GAP.roundToPx(), NAME_GAP.roundToPx()) }
    // The types are in the row's spoken label, so their symbols stay silent.
    val symbols: @Composable () -> Unit = { Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(SYMBOL_GAP)) { types.forEach { TypeChip(it, size = ChipSize.Symbol) } } }
    // Wave 3 follow-up: one label for TalkBack, name first ("Garchomp, number 445, Dragon and Ground"); the row merges it with its value and note.
    val spoken = rowSpokenParts(name, number, types, shiny)
    val sprite: @Composable () -> Unit = {
        Box {
            SpriteSlot(spriteId, types.firstOrNull() ?: "normal", size.sprite, spriteModifier, shiny = shiny, contentDescription = null)
            if (owned) OwnedBadge(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
        }
    }
    // A plain Box, not BoxWithConstraints: no subcomposition per row. What the width decides is decided in [FitRowLayout]'s measure.
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = size.height).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick).peekOnRow(spriteId.takeIf { rowPeek }, shiny) else Modifier)
                .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
        if (numberColumn) {
            // One line with an ellipsis: nothing depends on the width, so the plain rows do.
            val numberCell = rememberDexNumberCellWidth()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NAME_GAP)) {
                sprite()
                Text("#$number", Modifier.width(numberCell).clearAndSetSemantics {}, style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(NAME_GAP), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f, fill = false).spokenParts(spoken), style = styles[1], maxLines = 1, overflow = TextOverflow.Ellipsis)
                        symbols()
                    }
                    note?.invoke()
                }
                if (trailingValue != null) TrailingValue(trailingValue, trailingLabel, trailingIcon, stacked = false, spoken = trailingSpoken)
            }
        } else {
            val fit = remember(name, number, trailingValue, trailingLabel, t, density, metrics, symbolsPx, size, trailingIcon == null) {
                RowFitCache { rowPx ->
                    val stacked = valueStacks(rowPx / density.density, density.fontScale)
                    val m = rowMeasure(name, number, trailingValue, trailingLabel, t, density, metrics, if (trailingIcon == null) 0.dp else TRAILING_ICON, stacked)
                    val below = symbolsBelow(m, rowPx, density, size.sprite, symbolsPx)
                    RowFit(stacked, rowStyleIndex(m, rowPx, density, size.sprite, if (below) 0 else symbolsPx), below)
                }
            }
            val shown = remember(name) { breakAfterHyphen(name) }
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            FitRowLayout(
                fit,
                sprite = sprite,
                number = { Text(number.toString(), Modifier.clearAndSetSemantics {}, style = t.numberDense, color = muted) },
                // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen .
                // Both sizes are composed and only the chosen one is measured; the name is spoken once, from [nameSpoken].
                names = { styles.forEach { Text(shown, Modifier.clearAndSetSemantics {}, style = it, textAlign = TextAlign.Start) } },
                nameSpoken = { Box(Modifier.spokenParts(spoken)) },
                symbols = symbols,
                note = { note?.invoke() },
                icon = { if (trailingValue != null && trailingIcon != null) PixelIcon(trailingIcon, null, size = TRAILING_ICON) },
                value = { if (trailingValue != null) Text(trailingValue, style = t.numberDense, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) },
                label = { if (trailingValue != null && trailingLabel != null) Text(trailingLabel, style = t.label, color = muted, maxLines = 1, softWrap = false) },
            )
        }
        // Last in the merged row, so TalkBack reads "..., owned".
        if (owned) Box(Modifier.matchParentSize().semantics { text = AnnotatedString("owned") })
        }
    }
}

/** What a row's width decides: the label under the value, the name style (index into [rowStyles]), the symbols under the name. */
internal data class RowFit(val stacked: Boolean, val style: Int, val symbolsBelow: Boolean)

/** [decide] once per row width: a relayout at the same width (a press, a scroll) reuses the answer. */
internal class RowFitCache(private val decide: (rowPx: Int) -> RowFit) {
    private var lastPx = -1
    private var last: RowFit? = null

    fun at(rowPx: Int): RowFit = last?.takeIf { lastPx == rowPx } ?: decide(rowPx).also { lastPx = rowPx; last = it }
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
private fun TrailingValue(value: String, label: String?, icon: ImageVector?, stacked: Boolean, spoken: String? = null) {
    val t = MaterialTheme.pokiType
    val number: @Composable (Modifier) -> Unit = { Text(value, if (spoken != null) it.clearAndSetSemantics { contentDescription = spoken } else it, style = t.numberDense, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) }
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

/** The Dex row's number cell: 34dp, or wider when "#" and four digits of the number style need more at this text size (B7: "#3", muted). */
internal fun dexNumberCellWidth(fourDigitsPx: Int, density: Density): Dp = with(density) { maxOf(34.dp, fourDigitsPx.toDp()) }

/** One width for the Dex rows' number cells and the "No." head, measured from the widest number ("#0000"). */
@Composable
fun rememberDexNumberCellWidth(): Dp {
    val t = MaterialTheme.pokiType
    val metrics = rowMetrics()
    val density = LocalDensity.current
    // The shared metrics measure "0000" once for the whole list; each row only looks it up.
    return remember(t, metrics, density) { dexNumberCellWidth(metrics.width("#0000", t.numberDense.copy(fontWeight = FontWeight.Normal), density), density) }
}

internal val TRAILING_ICON = 16.dp
internal val TRAILING_GAP = 4.dp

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

internal fun rowMeasure(
    name: String, number: Int, trailingValue: String?, trailingLabel: String?,
    t: PokiTypography, density: Density, metrics: RowMetrics, icon: Dp, stacked: Boolean,
): RowMeasure {
    fun width(s: String, st: TextStyle) = metrics.width(s, st, density)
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

/**
 * Wave 3 follow-up: what TalkBack reads for a [PokemonListRow], name first: "Garchomp", "number 445", "Dragon and Ground"
 * ("Garchomp, shiny" for a shiny one), read as "Garchomp, number 445, Dragon and Ground". The name stays a whole text of its
 * own, so finding the row by its name still works. The row's value, note and "owned" follow in the merged row.
 */
internal fun rowSpokenParts(name: String, number: Int, types: List<String>, shiny: Boolean = false): List<String> =
    listOfNotNull(if (shiny) "$name, shiny" else name, "number $number", types.joinToString(" and ").ifEmpty { null })

/** The row's spoken parts as one line, as TalkBack joins them. */
internal fun rowSpokenLabel(name: String, number: Int, types: List<String>, shiny: Boolean = false): String =
    rowSpokenParts(name, number, types, shiny).joinToString(", ")

/** Puts [parts] on this node as its only texts, in order (the visible name, number and symbols are silent). */
private fun Modifier.spokenParts(parts: List<String>): Modifier = clearAndSetSemantics { this[SemanticsProperties.Text] = parts.map { AnnotatedString(it) } }
