package app.pokihelp.feature.meta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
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

/** A tiny stepped line of monthly shares, with the same points as the Pokémon page's chart ([trendPoints]). Decorative: rows speak their trend. */
@Composable
fun Sparkline(trend: List<Double?>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val points = trendPoints(trend) ?: return
    val max = points.max()
    val min = points.min()
    Canvas(modifier.size(48.dp, 24.dp)) {
        val line = round(2.dp.toPx())
        drawRect(grid, Offset(0f, size.height - line), Size(size.width, round(1.dp.toPx()).coerceAtLeast(1f)))
        val step = size.width / points.size
        // Scaled between the lowest and highest month so small moves still show; a flat line sits in the middle.
        fun y(p: Double) = round(if (max == min) size.height / 2 else ((size.height - line) * (1 - (p - min) / (max - min))).toFloat())
        points.forEachIndexed { i, p ->
            val x = round(i * step)
            val yy = y(p)
            drawRect(color, Offset(x, yy), Size(round(step) + line, line))
            if (i > 0) { val py = y(points[i - 1]); drawRect(color, Offset(x, minOf(py, yy)), Size(line, kotlin.math.abs(py - yy) + line)) }
        }
    }
}

/**
 * One usage row (spec 8.2): rank, sprite, name, a share bar with the percent and the trend word; a sparkline at the end
 * when [spark] (the list measures its width once). The whole row is one 48dp button that reads as one sentence.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageRowItem(row: UsageRow, scale: Double, spark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dense = LocalDenseTokens.current
    Row(
        modifier.fillMaxWidth().heightIn(min = dense.spriteRowMin).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = row.spoken }.padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text("${row.mon.rank}", Modifier.widthIn(min = 30.dp), style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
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

/** Rows show a sparkline from this content width up. */
val SPARK_MIN_WIDTH = 360.dp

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
 * The source header, one compact row (controller device check): info glyph, the short source ("Smogon · M-C · Nov 2026 ·
 * 1630+"), a Source link and a 48dp refresh button. Tapping the glyph or the text shows the details: the [full] source line
 * (battles), the [notes] (not in-game ranked, the regulation gap) and the update date.
 */
@Composable
fun MetaHeader(
    label: String, short: String, full: String, url: String?, updated: String?, notes: List<String>, checking: Boolean, onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(label, short) { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val link = safeLink(url)
    val c = MaterialTheme.colorScheme
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open }
                    .semantics(mergeDescendants = true) { stateDescription = if (open) "Details shown" else "Details hidden" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (label == SAMPLE_LABEL) StatusTag(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
                else PixelIcon(PixelIcons.info, null, size = 16.dp, tint = c.onSurfaceVariant)
                Text(short, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, size = 16.dp, tint = c.onSurfaceVariant)
            }
            if (link != null) {
                Box(
                    Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open the source: $label") { runCatching { uri.openUri(link) } },
                    contentAlignment = Alignment.Center,
                ) { Text("Source", style = MaterialTheme.pokiType.body, color = c.primary, textDecoration = TextDecoration.Underline) }
            }
            PixelIconButton(PixelIcons.refresh, if (checking) "Checking for new meta data" else "Check for new meta data", onCheck, enabled = !checking)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(start = 22.dp, bottom = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(full, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            notes.forEach { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
            if (updated != null) Text("Updated $updated", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
        }
        DashedDivider()
    }
}

/** A tournament team as one row: placing and record, then six 32dp sprites; [onCopy] adds a 48dp copy button at the end. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourTeamRow(t: Tournament, team: TourTeam, data: GameData, onCopy: (() -> Unit)?, copyEnabled: Boolean, modifier: Modifier = Modifier) {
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
        if (onCopy != null) PixelIconButton(PixelIcons.copy, copySpoken(t, team), onCopy, enabled = copyEnabled)
    }
}
