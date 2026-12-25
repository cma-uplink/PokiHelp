package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.ExpandedLineSheet
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.WideMark
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.teams.page.speedTicks
import kotlin.math.floor

/** The set a threat is judged by, in one line: "Adamant · Choice Band · Intimidate"; what it lacks is left out. */
internal fun vsMetaSetWords(data: GameData, slot: TeamSlot): String = listOfNotNull(
    slot.nature.displayName,
    slot.item?.let { data.itemsById[it]?.name ?: it },
    slot.ability?.let { data.abilitiesById[it]?.name ?: it },
).joinToString(" · ")

/** What TalkBack reads for a threat on the expanded damage line: "Garchomp, up to 87%". */
internal fun vsMetaMarkSpoken(label: String, maxPercent: Double): String = "$label, up to ${floor(maxPercent + 0.5).toLong()}%"

/** The threats the line shows: those the chosen side's best hit reaches, in list order. */
internal fun vsMetaLineRows(rows: List<MassRow>, take: Boolean): List<MassRow> =
    rows.filter { r -> (if (take) r.theirHit else r.myHit)?.maxPercent?.let { it.isFinite() && it > 0.0 } == true }

private val VS_META_LINE_HELP = HelpTopic(
    "Damage line",
    listOf(
        "Each threat sits at the most one hit does: from your best move into it, or with What you take, from its best move into you, " +
            "as a share of the target's HP. Past 100% is a KO in one hit. Scroll sideways, use − and + to spread it out, and tap a sprite to see the move and how many hits it takes.",
    ),
)

/**
 * The damage ruler opened big: every threat of [rows] that the side reaches ([take]: what you take, else what you deal) in its own
 * lane at its best hit's max %, the KO zone past 100% shaded, opening on the KO mark. A tapped sprite says the move, the range, the
 * hits to KO, its set and who moves first; "Show its card" closes the sheet and scrolls to its row ([onShowRow]).
 */
@Composable
internal fun VsMetaLineSheet(data: GameData, rows: List<MassRow>, take: Boolean, rankOnly: Boolean, onShowRow: (MassRow) -> Unit, onDismiss: () -> Unit) {
    val shown = remember(rows, take) { vsMetaLineRows(rows, take) }
    fun cellOf(r: MassRow): CalcCell = (if (take) r.theirHit else r.myHit)!!
    val marks = remember(shown, data) {
        shown.map { r ->
            val species = data.speciesById[r.threat.slot.speciesId]
            WideMark(cellOf(r).maxPercent, true, species?.spriteId, species?.types?.firstOrNull() ?: "normal", vsMetaMarkSpoken(r.threat.label, cellOf(r).maxPercent))
        }
    }
    val order = remember(shown) { shown.indices.sortedByDescending { cellOf(shown[it]).maxPercent } }
    ExpandedLineSheet(
        title = if (take) "What you take" else "What you deal",
        help = VS_META_LINE_HELP,
        marks = marks,
        reversed = false,
        caption = if (take) "Each threat's best hit into you" else "Your best hit into each threat",
        direction = "Hits harder",
        ticks = { lo, hi, n -> speedTicks(kotlin.math.ceil(lo).toInt(), floor(hi).toInt(), n).map { it.toDouble() } },
        tickLabel = { "${it.toInt()}%" },
        listOrder = order,
        onDismiss = onDismiss,
        focusValue = 100.0,
        zoneFrom = 100.0,
        detail = { i ->
            val r = shown[i]
            val cell = cellOf(r)
            val t = MaterialTheme.pokiType
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            val species = data.speciesById[r.threat.slot.speciesId]
            val move = data.movesById[cell.moveId]?.name ?: cell.moveId
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                species?.let { SpriteSlot(it.spriteId, it.types.first(), Dense.listSprite, contentDescription = null) }
                Text(r.threat.label, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(rowRange(cell.minPercent, cell.maxPercent), style = t.numberMid, maxLines = 1, softWrap = false)
            }
            Text(if (take) "Its $move into you" else "Your $move into it", style = t.body)
            Text(koWords(cell), style = t.body)
            Text(vsMetaSetWords(data, r.threat.slot), style = t.body, color = dim)
            Text(if (rankOnly) "Most common on the ladder · rank ${r.threat.mon.rank}" else "Most common on the ladder · ${percentText(r.threat.mon.usage)} usage", style = t.body, color = dim)
            Text(speedWords(r.speed), style = t.body, color = dim)
            PixelButton("Show its card", { onDismiss(); onShowRow(r) }, maxLines = 1)
        },
        listRow = { i, onTap -> VsMetaLineRow(data, shown[i], cellOf(shown[i]), onTap) },
    )
}

/** One threat in the expanded line's list: sprite, name and move, then the range and the hits to KO. A tap explains it above. */
@Composable
private fun VsMetaLineRow(data: GameData, r: MassRow, cell: CalcCell, onTap: () -> Unit) {
    val t = MaterialTheme.pokiType
    val species = data.speciesById[r.threat.slot.speciesId]
    val move = data.movesById[cell.moveId]?.name ?: cell.moveId
    val range = rowRange(cell.minPercent, cell.maxPercent)
    Row(
        Modifier.fillMaxWidth().pixelClickable(onClick = onTap)
            .clearAndSetSemantics {
                contentDescription = "${r.threat.label}, $move, $range, ${koWords(cell)}"
                role = Role.Button; onClick("Explain ${r.threat.label}") { onTap(); true }
            }
            .heightIn(min = 56.dp).padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, contentDescription = null) }
        Column(Modifier.weight(1f)) {
            Text(r.threat.label, style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(move, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(range, style = t.body, maxLines = 1, softWrap = false)
            Text(koShort(cell), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}
