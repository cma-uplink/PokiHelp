package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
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
import app.pokihelp.core.designsystem.Dense
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.PokiTypography
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density

/** Gap between the sprite, the text column and the value. */
private val ROW_GAP = 10.dp

/**
 * 56dp row in three columns: 40dp sprite tile; small muted dex number, Inter 600 name and small type chips; and the value at
 * the end, right-aligned. The value never wraps under the name: when the row is narrow for its text size, its label goes
 * under the number instead ([valueStacks]), on every row of the list alike.
 */
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
    owned: Boolean = false, // My Pokémon: the gold check badge, and ", owned" in the spoken row
    note: (@Composable () -> Unit)? = null, // a line under the types, spoken with the row ("Not in Champions yet")
    trailingIcon: ImageVector? = null, // a glyph before [trailingValue] when the value is a status word ("Hidden")
    shortNumbers: Boolean = false, // every value of the list is a three-digit number with a three-letter label ("525 BST"): more room for type symbols
) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val styles = remember(t) { rowStyles(t) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = valueStacks(maxWidth.value, density.fontScale)
        val style = remember(name, number, trailingValue, trailingLabel, t, density, measurer, constraints.maxWidth) {
            rowStyleIndex(
                rowMeasure(name, number, trailingValue, trailingLabel, t, density, measurer, if (trailingIcon == null) 0.dp else TRAILING_ICON, stacked),
                constraints.maxWidth, density,
            )
        }
        val symbols = rowShowsSymbols(constraints.maxWidth, with(density) { valueRoom(shortNumbers, stacked, fontScale).roundToPx() }, widestPairPx(), density)
        Box(
            Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            Box {
                SpriteSlot(spriteId, types.firstOrNull() ?: "normal", Dense.listSprite, spriteModifier, contentDescription = null)
                if (owned) OwnedBadge(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(number.toString(), Modifier.alignByBaseline(), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen .
                    Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).alignByBaseline().realName(name), style = styles[style], textAlign = TextAlign.Start)
                }
                // A second type wraps to its own line instead of being ellipsized.
                TypeChipFlow { types.forEach { TypeChip(it, size = ChipSize.Sm, symbol = symbols) } }
                note?.invoke()
            }
            if (trailingValue != null) TrailingValue(trailingValue, trailingLabel, trailingIcon, stacked)
        }
        // Last in the merged row, so TalkBack reads "..., owned".
        if (owned) Box(Modifier.matchParentSize().semantics { text = AnnotatedString("owned") })
        }
    }
}

/** 20dp gold square, ink outline, stepped corners, 14dp ink check (spec 6.3). The row speaks "owned". */
@Composable
private fun OwnedBadge(modifier: Modifier) = Box(
    modifier.size(20.dp).background(OWNED_GOLD, PixelShapes.c2).pixelBorder(color = VoxelIcons.INK, shape = PixelShapes.c2),
    contentAlignment = Alignment.Center,
) { PixelIcon(PixelIcons.check, null, size = 14.dp, tint = VoxelIcons.INK) }

private val OWNED_GOLD = Color(0xFFFFC83D)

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
internal fun rowTextPx(rowPx: Int, trailingPx: Int, density: Density): Int = with(density) {
    rowPx - (Dense.listSprite + ROW_GAP).roundToPx() - if (trailingPx > 0) trailingPx + ROW_GAP.roundToPx() else 0
}

/**
 * The most a list's value column takes, whatever one row holds: "525 BST" for [shortNumbers], else "12.3% SETS", or "Hidden" after
 * its glyph when [stacked]. The label stops growing before the number does, so scaling it all is an upper bound.
 */
internal fun valueRoom(shortNumbers: Boolean, stacked: Boolean, fontScale: Float): Dp = when {
    shortNumbers -> if (stacked) 26.dp else 56.dp
    else -> if (stacked) 72.dp else 81.dp
} * fontScale

/**
 * Whether the rows of a list show type symbols: only when the widest pair of chips keeps one line with them ([widestPairPx]) beside
 * the widest value ([valuePx]). Never from a row's own words, so every row of a list agrees, and the symbols give way to the layout.
 */
internal fun rowShowsSymbols(rowPx: Int, valuePx: Int, widestPairPx: Int, density: Density): Boolean = widestPairPx <= rowTextPx(rowPx, valuePx, density)

/** Room for the name: the text column less the number and the 8dp after it. */
internal fun rowNamePx(rowPx: Int, m: RowMeasure, density: Density): Int = rowTextPx(rowPx, m.trailingPx, density) - m.numberPx - with(density) { 8.dp.roundToPx() }

/** The biggest style that keeps the whole name on one line; else the biggest whose words all fit, and the name takes two lines. */
internal fun rowStyleIndex(m: RowMeasure, rowPx: Int, density: Density): Int {
    val room = rowNamePx(rowPx, m, density)
    return firstFitting(m.full, room).takeIf { it >= 0 } ?: firstFitting(m.widest, room).takeIf { it >= 0 } ?: m.widest.lastIndex
}

@Composable
internal fun PokemonRowSamples() = Column(Modifier.padding(16.dp)) {
    PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), null, trailingValue = "600", trailingLabel = "BST", onClick = {}, shortNumbers = true)
    DashedDivider()
    PokemonListRow(980, "Tatsugiri-Stretchy-Mega", listOf("Dragon", "Water"), null, trailingValue = "575", trailingLabel = "BST", onClick = {}, shortNumbers = true)
    DashedDivider()
    PokemonListRow(727, "Incineroar", listOf("Fire", "Dark"), null, onClick = {}, owned = true)
    DashedDivider()
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun RowNarrowLargeText() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
