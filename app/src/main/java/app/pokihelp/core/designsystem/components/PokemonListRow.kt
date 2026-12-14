package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteSlot(spriteId, types.firstOrNull() ?: "normal", 56.dp, spriteModifier, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(number.toString(), style = t.number22, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(breakAfterHyphen(name), Modifier.weight(1f, fill = false).realName(name), style = t.cardTitle, textAlign = androidx.compose.ui.text.style.TextAlign.Start, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // FlowRow: a second type wraps to its own line instead of being ellipsized.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { types.forEach { TypeChip(it, size = ChipSize.Sm) } }
        }
        if (trailingValue != null) Column(horizontalAlignment = Alignment.End) {
            Text(trailingValue, style = t.number22)
            if (trailingLabel != null) Text(trailingLabel.uppercase(), style = t.pixel16, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
