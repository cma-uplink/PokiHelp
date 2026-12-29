package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RankMove
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType

/** Places moved under a sprite or a row's rank ([RankMove]), "NEW" in soft ink for a newcomer. Decorative: the row or tile says it. */
@Composable
internal fun RankArrowText(a: RankArrow, modifier: Modifier = Modifier) = when (a.kind) {
    Mover.RISING -> RankMove(a.places, modifier)
    Mover.FALLING -> RankMove(-a.places, modifier)
    Mover.NEW -> Text("NEW", modifier, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
}

/** A tier letter's colour: the top two are good, the middle two watch, the last problem; the letter says the rest. */
internal fun tierTone(name: String): StatusTone = when (name) {
    "S", "A" -> StatusTone.GOOD
    "B", "C" -> StatusTone.WARN
    else -> StatusTone.BAD
}

/** How many lines of sprites the last tier shows before "Show all". */
internal const val TIER_LINES = 3

/**
 * One tier (M2): its letter, then its sprites in lines of as many as fit ([tierColumns]); each opens the Pokémon like a List row and a
 * long press peeks. Past [lines] lines the rest waits behind "Show all", which calls [onAll].
 */
@Composable
internal fun TierRow(
    tier: Tier, data: GameData, megaTypes: Map<String, List<String>>, onOpen: (String) -> Unit, modifier: Modifier = Modifier, names: Boolean = false,
    lines: Int = Int.MAX_VALUE, onAll: () -> Unit = {},
) = BoxWithConstraints(modifier) {
    val fontScale = LocalDensity.current.fontScale
    val cols = tierColumns(maxWidth.value - TIER_LEFT, names, fontScale)
    val rows = tier.rows.chunked(cols)
    val folded = rows.size > lines
    Column {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            GradeTile(tier.name, tierTone(tier.name), GradeSize.Small, Modifier.clearAndSetSemantics { heading(); contentDescription = "${tier.name} tier, ${tierRanks(tier.name).lowercase()}" })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (if (folded) rows.take(lines) else rows).forEach { line ->
                    Row {
                        line.forEachIndexed { i, r ->
                            // The gap belongs to the tile before it, so the touch targets meet, 48dp wide each; the last one of a line reaches into the margin.
                            TierTile(r, data, megaTypes, names, fontScale, last = i == cols - 1) { onOpen(r.id) }
                        }
                    }
                }
            }
        }
        PixelDivider()
        if (folded) Row(
            Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onAll), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Show all ${tier.rows.size}", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            PixelGlyph(Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The sprite with its main item, its name with [names], and its places moved on a line of its own height, so every line of sprites is as tall. */
@Composable
private fun TierTile(row: UsageRow, data: GameData, megaTypes: Map<String, List<String>>, names: Boolean, fontScale: Float, last: Boolean, onClick: () -> Unit) {
    val item = mainItem(row.mon, data)
    val cell = if (names) TIER_NAME_CELL * fontScale else TIER_CELL
    val gap = if (names) TIER_NAME_GAP else TIER_GAP
    Box(
        (if (last) Modifier.layout { m, _ ->
            val p = m.measure(Constraints())
            layout(cell.dp.roundToPx(), p.height) { p.placeRelative(0, 0) }
        } else Modifier).width((cell + gap).dp).pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick).peekOnRow(row.species.spriteId)
            .clearAndSetSemantics { contentDescription = tileSpoken(row, data) },
    ) {
        Column(Modifier.width(cell.dp).heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SpriteSlot(row.species.spriteId, row.species.types.first(), Dense.listSprite, contentDescription = null, itemId = item, itemMegaTypes = item?.let { megaTypes[it] })
            if (names) Text(
                row.name, style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.SemiBold, lineHeight = 13.sp), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.drawnHeight(12.dp).heightIn(min = 12.dp), contentAlignment = Alignment.Center) { shownArrow(row)?.let { RankArrowText(it) } }
        }
    }
}
