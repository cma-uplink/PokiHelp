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
import app.pokihelp.core.designsystem.components.pickNamePlacement
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.data.Species
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density

/** Gap between the sprite, the text column and the value. */
private val ROW_GAP = 10.dp

/** The widest pair of types, and the room the widest value ("12.3% SETS") takes beside it at font scale 1. */
private val WIDEST_TYPES = listOf(listOf("Electric", "Fighting"))
private val VALUE_ROOM = 80.dp

/** 56dp row: 40dp sprite tile, small muted dex number, Inter 600 name, small type chips, optional inline value ("600 BST"). */
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
    forceTrailingBelow: Boolean = false,
    owned: Boolean = false, // My Pokémon: the gold check badge, and ", owned" in the spoken row
    note: (@Composable () -> Unit)? = null, // a line under the types, spoken with the row ("Not in Champions yet")
    trailingIcon: ImageVector? = null, // a glyph before [trailingValue] when the value is a status word ("Hidden")
) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first: the card title, then a 14sp bold body step.
    val styles = remember(t) { listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.SemiBold)) }
    val m = remember(name, number, trailingValue, trailingLabel, types, t, density, measurer) {
        rowMeasure(name, number, types, trailingValue, trailingLabel, t, density, measurer, if (trailingIcon == null) 0 else with(density) { (TRAILING_ICON + 4.dp).roundToPx() })
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val placement = rowPlacement(m, constraints.maxWidth, density, forceTrailingBelow)
        val trailingBelow = placement.below && trailingValue != null
        // From the list's width and font scale only, never this row's own words: every row of a list shows type symbols, or none does.
        val symbols = groupsShowSymbols(WIDEST_TYPES, maxWidth - Dense.listSprite - ROW_GAP * 2 - VALUE_ROOM * density.fontScale)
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
                    Text(number.toString(), Modifier.alignByBaseline(), style = t.table14, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen .
                    Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).alignByBaseline().realName(name), style = styles[placement.styleIndex], textAlign = TextAlign.Start)
                }
                // A second type wraps to its own line instead of being ellipsized.
                TypeChipFlow { types.forEach { TypeChip(it, size = ChipSize.Sm, symbol = symbols) } }
                note?.invoke()
                if (trailingBelow) TrailingValue(trailingValue!!, trailingLabel, trailingIcon)
            }
            if (trailingValue != null && !trailingBelow) TrailingValue(trailingValue, trailingLabel, trailingIcon)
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

/** "600 BST" on one baseline: a small tabular value and its muted pixel label. */
@Composable
private fun TrailingValue(value: String, label: String?, icon: ImageVector?) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) PixelIcon(icon, null, size = TRAILING_ICON)
        Text(value, Modifier.alignByBaseline(), style = t.table14, fontWeight = FontWeight.Medium)
        if (label != null) Text(label, Modifier.alignByBaseline(), style = t.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val TRAILING_ICON = 16.dp

internal class RowMeasure(val widest: List<Int>, val numberPx: Int, val trailingPx: Int, val chipsPx: Int)

internal fun rowStyles(t: PokiTypography) = listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.SemiBold))

internal fun rowMeasure(
    name: String, number: Int, types: List<String>, trailingValue: String?, trailingLabel: String?,
    t: PokiTypography, density: Density, measurer: TextMeasurer, trailingIconPx: Int = 0,
): RowMeasure {
    val widest = rowStyles(t).map { st -> nameWords(name).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
    val numberPx = measurer.measure(number.toString(), t.table14, softWrap = false, maxLines = 1).size.width
    // Value and label sit side by side, 4dp apart.
    val trailingPx = if (trailingValue == null) 0 else trailingIconPx + measurer.measure(trailingValue, t.table14.copy(fontWeight = FontWeight.Medium), softWrap = false, maxLines = 1).size.width +
        (trailingLabel?.let { measurer.measure(it, t.label, softWrap = false, maxLines = 1).size.width + with(density) { 4.dp.toPx() }.toInt() } ?: 0)
    // Chip: uppercase pixel label plus 6dp padding, a 1dp border and 1dp spare each side (an honest upper bound); 6dp between chips.
    val chipsPx = with(density) {
        types.sumOf { measurer.measure(it.uppercase(), t.label, softWrap = false, maxLines = 1).size.width + 16.dp.toPx().toInt() } + 6.dp.toPx().toInt() * (types.size - 1).coerceAtLeast(0)
    }
    return RowMeasure(widest, numberPx, trailingPx, chipsPx)
}

/** Where the name and the value go in a row [rowPx] wide. [forceBelow] drops the value under the name for every row of a list. */
internal fun rowPlacement(m: RowMeasure, rowPx: Int, density: Density, forceBelow: Boolean = false): NamePlacement {
    // sprite + gap before the text column, gap before the trailing column, 8dp after the number.
    val spritePx = with(density) { (Dense.listSprite + ROW_GAP).toPx() }.toInt()
    val gapPx = with(density) { ROW_GAP.toPx() }.toInt()
    val textPx = rowPx - spritePx
    val numberGapPx = m.numberPx + with(density) { 8.dp.toPx() }.toInt()
    val besideTextPx = textPx - m.trailingPx - gapPx
    // The value drops under the name when the name or the chip row would not fit beside it.
    return if (m.trailingPx > 0 && (forceBelow || m.chipsPx > besideTextPx)) pickNamePlacement(m.widest, -1, textPx - numberGapPx)
    else pickNamePlacement(m.widest, besideTextPx - numberGapPx, textPx - numberGapPx)
}

/**
 * Whether the value goes under the name on any of the few rows most likely to need it (longest words, most type letters),
 * so a whole list can pick one placement from its widest rows instead of mixing both.
 */
internal fun listNeedsTrailingBelow(
    rows: List<Species>, rowPx: Int, trailingLabel: String, t: PokiTypography, density: Density, measurer: TextMeasurer, trailingValue: (Species) -> String,
): Boolean {
    fun longestWord(s: Species) = nameWords(s.name).maxOf { it.length }
    fun typeChars(s: Species) = s.types.sumOf { it.length }
    val candidates = (rows.sortedByDescending(::longestWord).take(8) + rows.sortedByDescending(::typeChars).take(8) +
        rows.sortedByDescending { it.name.length }.take(8)).distinctBy { it.id }
    return candidates.any {
        rowPlacement(rowMeasure(it.name, it.num, it.types, trailingValue(it), trailingLabel, t, density, measurer), rowPx, density).below
    }
}

@Composable
internal fun PokemonRowSamples() = Column(Modifier.padding(16.dp)) {
    PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), null, trailingValue = "600", trailingLabel = "BST", onClick = {})
    DashedDivider()
    PokemonListRow(727, "Incineroar", listOf("Fire", "Dark"), null, onClick = {}, owned = true)
    DashedDivider()
}

@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
