package app.pokihelp.feature.meta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.drawBlockBar
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.PercentText
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.TrendWord
import kotlin.math.round

/** A share as a short block bar; [fraction] 0..1 of the bar's width (the list scales so its top entry fills it). */
@Composable
fun ShareBar(fraction: Double, modifier: Modifier = Modifier, width: Dp = 56.dp) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier.width(width).height(8.dp)) {
        val f = fraction.toFloat().coerceIn(0f, 1f)
        drawBlockBar(f, f, c.primary, c.primary, c.surfaceContainerHighest, c.outline)
    }
}

/** A tiny stepped line of monthly shares (oldest first); missing months leave a gap. Decorative: rows speak their trend. */
@Composable
fun Sparkline(points: List<Double?>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val known = points.filterNotNull()
    if (known.size < 2) return
    val max = known.max().takeIf { it > 0 } ?: return
    val min = known.min()
    Canvas(modifier.size(48.dp, 24.dp)) {
        val line = round(2.dp.toPx())
        drawRect(grid, Offset(0f, size.height - line), Size(size.width, round(1.dp.toPx()).coerceAtLeast(1f)))
        val step = size.width / points.size
        // Scaled between the lowest and highest month so small moves still show; a flat line sits in the middle.
        fun y(p: Double) = round(if (max == min) size.height / 2 else ((size.height - line) * (1 - (p - min) / (max - min))).toFloat())
        var prev: Float? = null
        points.forEachIndexed { i, p ->
            if (p == null) { prev = null; return@forEachIndexed }
            val x = round(i * step)
            val yy = y(p)
            drawRect(color, Offset(x, yy), Size(round(step) + line, line))
            prev?.let { py -> drawRect(color, Offset(x, minOf(py, yy)), Size(line, kotlin.math.abs(py - yy) + line)) }
            prev = yy
        }
    }
}

/**
 * One usage row (spec 8.2): rank, sprite, name, a share bar with the percent and the trend word; a sparkline at the end
 * when the row is wide enough. The whole row is one 48dp button that reads as one sentence.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageRowItem(row: UsageRow, scale: Double, onClick: () -> Unit, modifier: Modifier = Modifier, rank: Boolean = true) {
    val dense = LocalDenseTokens.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val spark = maxWidth >= 360.dp
        Row(
            Modifier.fillMaxWidth().heightIn(min = dense.spriteRowMin).clickable(role = Role.Button, onClick = onClick)
                .clearAndSetSemantics { contentDescription = row.spoken }.padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (rank) Text("${row.mon.rank}", Modifier.widthIn(min = 30.dp), style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            SpriteSlot(row.species.spriteId, row.species.types.first(), dense.listSprite, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(breakAfterHyphen(row.name), Modifier.realName(row.name), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    ShareBar(if (scale > 0) row.mon.usage / scale else 0.0)
                    PercentText(row.mon.usage)
                    row.mover?.let { TrendWord(it.kind, it.delta) }
                }
            }
            if (spark) Sparkline(row.mon.trend)
        }
    }
}

/** One option and its share: an optional sprite, the name (wraps by words), a bar and the percent. */
@Composable
fun ShareLineRow(label: String, p: Double, modifier: Modifier = Modifier, spriteId: String? = null, type: String? = null, scale: Double = 1.0) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = "$label, ${app.pokihelp.feature.pro.percentText(p).replace("<", "under ")}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (spriteId != null) SpriteSlot(spriteId, type ?: "normal", 32.dp, contentDescription = null)
        Text(breakAfterHyphen(label), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        ShareBar(if (scale > 0) p / scale else 0.0, width = 48.dp)
        PercentText(p, Modifier.widthIn(min = 52.dp))
    }
}

/**
 * The header card (spec 8.2): where the numbers come from and when, what they are not, the regulation gap, and Check now.
 * [extra] lines are always visible (HonestyNote).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetaHeader(label: String, source: String, url: String?, updated: String?, notes: List<String>, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier) {
    PixelCard(modifier) {
        SourceLine(label, source, url)
        notes.forEach { HonestyNote(it) }
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (updated != null) Text("Updated $updated", Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PixelButton(
                if (checking) "Checking" else "Check now", onCheck, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, enabled = !checking,
                spokenText = if (checking) "Checking for new meta data" else "Check for new meta data now",
            )
        }
    }
}

/** A tournament team as one row: placing and record, then six 32dp sprites; [onCopy] adds a 48dp copy button at the end. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourTeamRow(team: TourTeam, data: GameData, onCopy: (() -> Unit)?, modifier: Modifier = Modifier) {
    val mons = teamSpecies(team, data)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = teamSpoken(team, data) }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(ordinal(team.placing), style = MaterialTheme.pokiType.cardTitle)
                Text(recordText(team), style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                mons.forEach { (sp, _) -> SpriteSlot(sp.spriteId, sp.types.first(), 32.dp, contentDescription = null) }
            }
        }
        if (onCopy != null) PixelIconButton(PixelIcons.copy, "Copy the ${ordinal(team.placing)} place team to My teams", onCopy)
    }
}
