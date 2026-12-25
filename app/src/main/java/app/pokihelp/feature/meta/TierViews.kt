package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** A tier sprite: 40 dp, the List view's 64 dp rows being the full-size way in (the tile itself is 44 x 48 dp at least). */
private val TIER_SPRITE = 40.dp
private val TIER_TILE = 44.dp

/** "▲3" in green, "▼2" in red, "NEW" muted: the rank arrow under a sprite or beside a row's rank. Decorative: the row or tile says it. */
@Composable
internal fun RankArrowText(a: RankArrow, modifier: Modifier = Modifier) = Text(
    arrowText(a), modifier, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    color = when (a.kind) {
        Mover.RISING -> MaterialTheme.pokiColors.success
        Mover.FALLING -> MaterialTheme.colorScheme.error
        Mover.NEW -> MaterialTheme.colorScheme.onSurfaceVariant
    },
)

/** Wisp idea 9: one tier, its letter tile and then its sprites in rows; each sprite opens the Pokémon like a List row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TierRow(tier: Tier, data: GameData, megaTypes: Map<String, List<String>>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        TierLetter(tier.name)
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tier.rows.forEach { r -> TierTile(r, data, megaTypes) { onOpen(r.id) } }
        }
    }
}

@Composable
private fun TierLetter(name: String) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.size(TIER_SPRITE).clearAndSetSemantics { heading(); contentDescription = "$name tier, ${tierRanks(name).lowercase()}" },
        shape = PixelShapes.c2, color = c.primaryContainer, contentColor = c.onPrimaryContainer, role = null, feedback = null,
    ) {
        Text(name, Modifier.align(Alignment.Center), style = MaterialTheme.pokiType.title, color = c.onPrimaryContainer, maxLines = 1, softWrap = false)
    }
}

/** The sprite, its main item in the corner when the usage file has one, and its rank arrow under it. */
@Composable
private fun TierTile(row: UsageRow, data: GameData, megaTypes: Map<String, List<String>>, onClick: () -> Unit) {
    val item = mainItem(row.mon, data)
    Column(
        Modifier.width(TIER_TILE).heightIn(min = 48.dp)
            .pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = tileSpoken(row, data) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            SpriteSlot(row.species.spriteId, row.species.types.first(), TIER_SPRITE, contentDescription = null)
            if (item != null) PixelImage(ItemIcons.forItem(item, megaTypes[item]), 16.dp, null, Modifier.align(Alignment.BottomEnd))
        }
        shownArrow(row)?.let { RankArrowText(it) }
    }
}
