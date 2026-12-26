package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.peekOnRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.ItemArt
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText

/** A tier sprite: 40 dp at least, growing with the tile up to [TIER_SPRITE_MAX]; the List view's 64 dp rows are the full-size way in. */
private val TIER_SPRITE = 40.dp
private val TIER_SPRITE_MAX = 48.dp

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

/**
 * Wisp idea 9: one tier, its letter tile and then its sprites in rows; each sprite opens the Pokémon like a List row. UI wave B32:
 * the grid takes the full width ([tierColumns]: 6 columns, 5 with [names] under the sprites); a long press peeks the Pokémon.
 */
@Composable
internal fun TierRow(tier: Tier, data: GameData, megaTypes: Map<String, List<String>>, onOpen: (String) -> Unit, modifier: Modifier = Modifier, names: Boolean = false) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        TierLetter(tier.name)
        BoxWithConstraints(Modifier.weight(1f)) {
            val cols = tierColumns(maxWidth.value, names)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tier.rows.chunked(cols).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        line.forEach { r -> TierTile(r, data, megaTypes, names, Modifier.weight(1f)) { onOpen(r.id) } }
                        repeat(cols - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierLetter(name: String) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val swatch = tierSwatch(name, dark)
    PixelSurface(
        Modifier.size(TIER_SPRITE).clearAndSetSemantics { heading(); contentDescription = "$name tier, ${tierRanks(name).lowercase()}" },
        shape = PixelShapes.c2, color = swatch.fill, contentColor = swatch.ink, role = null, feedback = null,
    ) {
        Text(name, Modifier.align(Alignment.Center), style = MaterialTheme.pokiType.title, color = swatch.ink, maxLines = 1, softWrap = false)
    }
}

/** The sprite, its main item in the corner when the usage file has one, its rank arrow under it, and with [names] its name. */
@Composable
private fun TierTile(row: UsageRow, data: GameData, megaTypes: Map<String, List<String>>, names: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val item = mainItem(row.mon, data)
    BoxWithConstraints(modifier) {
        // The sprite grows with the tile, up to the List view's row size; the tile's own target stays 48 dp at least.
        val sprite = minOf(maxWidth - 4.dp, TIER_SPRITE_MAX).coerceAtLeast(TIER_SPRITE)
        Column(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick).peekOnRow(row.species.spriteId)
                .clearAndSetSemantics { contentDescription = tileSpoken(row, data) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                SpriteSlot(row.species.spriteId, row.species.types.first(), sprite, contentDescription = null)
                if (item != null) ItemArt(item, megaTypes[item], 16.dp, Modifier.align(Alignment.BottomEnd), overhang = true)
            }
            if (names) FitText(row.name, MaterialTheme.pokiType.caption.copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
            shownArrow(row)?.let { RankArrowText(it) }
        }
    }
}
