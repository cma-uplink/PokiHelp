package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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

/** 56dp row: sprite tile with pedestal, Departure Mono number, Inter Bold name, type chips, optional value (e.g. BST). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
    forceTrailingBelow: Boolean = false,
) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first: the card title, then a 14sp bold body step.
    val styles = remember(t) { listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.Bold)) }
    val m = remember(name, number, trailingValue, trailingLabel, types, t, density, measurer) { rowMeasure(name, number, types, trailingValue, trailingLabel, t, density, measurer) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val placement = rowPlacement(m, constraints.maxWidth, density, forceTrailingBelow)
        val trailingBelow = placement.below && trailingValue != null
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpriteSlot(spriteId, types.firstOrNull() ?: "normal", Dense.listSprite, spriteModifier, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(number.toString(), Modifier.alignByBaseline(), style = t.number22, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen .
                    Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).alignByBaseline().realName(name), style = styles[placement.styleIndex], textAlign = TextAlign.Start)
                }
                // FlowRow: a second type wraps to its own line instead of being ellipsized.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { types.forEach { TypeChip(it, size = ChipSize.Sm) } }
                if (trailingBelow) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    Text(trailingValue!!, style = t.number22)
                    if (trailingLabel != null) Text(trailingLabel.uppercase(), style = t.pixel16, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (trailingValue != null && !trailingBelow) Column(horizontalAlignment = Alignment.End) {
                Text(trailingValue, style = t.number22)
                if (trailingLabel != null) Text(trailingLabel.uppercase(), style = t.pixel16, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal class RowMeasure(val widest: List<Int>, val numberPx: Int, val trailingPx: Int, val chipsPx: Int)

internal fun rowStyles(t: PokiTypography) = listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.Bold))

internal fun rowMeasure(
    name: String, number: Int, types: List<String>, trailingValue: String?, trailingLabel: String?,
    t: PokiTypography, density: Density, measurer: TextMeasurer,
): RowMeasure {
    val widest = rowStyles(t).map { st -> nameWords(name).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
    val numberPx = measurer.measure(number.toString(), t.number22, softWrap = false, maxLines = 1).size.width
    val trailingPx = if (trailingValue == null) 0 else maxOf(
        measurer.measure(trailingValue, t.number22, softWrap = false, maxLines = 1).size.width,
        trailingLabel?.let { measurer.measure(it.uppercase(), t.pixel16, softWrap = false, maxLines = 1).size.width } ?: 0,
    )
    // Chip: uppercase pixel label plus 6dp padding and a 2dp border each side (an honest upper bound); 6dp between chips.
    val chipsPx = with(density) {
        types.sumOf { measurer.measure(it.uppercase(), t.pixel16, softWrap = false, maxLines = 1).size.width + 16.dp.toPx().toInt() } + 6.dp.toPx().toInt() * (types.size - 1).coerceAtLeast(0)
    }
    return RowMeasure(widest, numberPx, trailingPx, chipsPx)
}

/** Where the name and the value go in a row [rowPx] wide. [forceBelow] drops the value under the name for every row of a list. */
internal fun rowPlacement(m: RowMeasure, rowPx: Int, density: Density, forceBelow: Boolean = false): NamePlacement {
    // sprite 48 + gap 12 before the text column, gap 12 before the trailing column, gap 8 after the number.
    val spritePx = with(density) { (Dense.listSprite + 12.dp).toPx() }.toInt()
    val gapPx = with(density) { 12.dp.toPx() }.toInt()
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
}

@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
