package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.spSummary

/** Each member's final stats, what its nature changes and its Stat Points. A card opens that Pokémon. */
@Composable
internal fun SpeedTab(part: SpeedPart, updating: Boolean, level: Int, onEdit: (slot: Int) -> Unit) {
    UpdatingText(updating)
    if (part.members.isEmpty()) PixelCard { Text("Add Pokémon to see their stats.", style = MaterialTheme.pokiType.body) }
    part.members.sortedByDescending { it.stats.spe }.forEach { m ->
        PixelCard(onClick = { onEdit(m.slot) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(m.species.spriteId, m.species.types.first(), Dense.listSprite, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(breakAfterHyphen(m.species.name), Modifier.realName(m.species.name), style = MaterialTheme.pokiType.cardTitle)
                    Text("${m.build.nature.displayName}, level $level", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatGrid(m.stats, m.build.nature)
            Text(spSummary(m.build.sp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
