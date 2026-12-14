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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.components.pickNamePlacement
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType

/** 72dp row: sprite tile with pedestal, Departure Mono number, Inter Bold name, type chips, optional value (e.g. BST). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first: the card title, then a 14sp bold body step.
    val styles = listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.Bold))
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widest = styles.map { st -> name.split(' ', '-').maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
        val numberPx = measurer.measure(number.toString(), t.number22, softWrap = false, maxLines = 1).size.width
        val trailingPx = if (trailingValue == null) 0 else maxOf(
            measurer.measure(trailingValue, t.number22, softWrap = false, maxLines = 1).size.width,
            trailingLabel?.let { measurer.measure(it.uppercase(), t.pixel16, softWrap = false, maxLines = 1).size.width } ?: 0,
        )
        // sprite 56 + gap 12 before the text column, gap 12 before the trailing column, gap 8 after the number.
        val leftPx = with(density) { (56 + 12 + 8).dp.toPx() }.toInt() + numberPx
        val belowPx = constraints.maxWidth - leftPx
        val placement = pickNamePlacement(widest, belowPx - trailingPx - with(density) { 12.dp.toPx() }.toInt(), belowPx)
        val trailingBelow = placement.below && trailingValue != null
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpriteSlot(spriteId, types.firstOrNull() ?: "normal", 56.dp, spriteModifier, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(number.toString(), style = t.number22, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Every word fits its line by construction, so no ellipsis: a hyphenated form wraps after the hyphen (2 lines max).
                    Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).realName(name), style = styles[placement.styleIndex], textAlign = TextAlign.Start, maxLines = 2)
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

@Composable
internal fun PokemonRowSamples() = Column(Modifier.padding(16.dp)) {
    PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), null, trailingValue = "600", trailingLabel = "BST", onClick = {})
    DashedDivider()
}

@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
