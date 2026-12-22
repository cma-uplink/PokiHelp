package app.pokihelp.feature.meta

import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.components.firstFitting
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.BoxWithConstraints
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
fun ShareBar(fraction: Double, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 8.dp) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier.width(width).height(height)) {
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

/** How a list's usage rows look, read once from its width: [style] for every row, and whether they end in a sparkline. */
data class UsageRowPlan(val style: UsageRowStyle = UsageRowStyle.FULL, val spark: Boolean = false)

fun usageRowPlan(contentDp: Float, fontScale: Float) =
    UsageRowPlan(usageRowStyle(contentDp, fontScale), usageRowSpark(contentDp, fontScale))

/**
 * One usage row (spec 8.2) in columns: rank, sprite, the name over its share bar, and the percent over the trend at the
 * right edge. [plan] is the list's, so every row has the same columns and height. The whole row is one 48dp button that
 * reads as one sentence. [showRank] false leaves the usage rank out, for a list in another order.
 */
@Composable
fun UsageRowItem(row: UsageRow, scale: Double, plan: UsageRowPlan, onClick: () -> Unit, modifier: Modifier = Modifier, showRank: Boolean = true) {
    val dense = LocalDenseTokens.current
    val t = MaterialTheme.pokiType
    val stacked = plan.style == UsageRowStyle.STACKED
    val density = LocalDensity.current
    // A rank-only row has no share to draw, so no bar: "#3" at the right says it all.
    val bar = if (row.rankOnly) 0.dp else when (plan.style) { UsageRowStyle.FULL -> 8.dp; UsageRowStyle.COMPACT -> 4.dp; UsageRowStyle.STACKED -> 0.dp }
    // Two name lines and the bar set the height, so a wrapped name never makes its row taller than the others.
    val tallest = with(density) { (t.body.lineHeight * 2).toDp() } + bar + ROW_AIR * 3
    val value: @Composable () -> Unit = {
        if (row.rankOnly) Text(usageValueText(row.mon, rankOnly = true), style = t.numberDense) else PercentText(row.mon.usage)
        row.mover?.let { TrendWord(it.kind, it.delta, places = it.places) } // the arrow form is short enough for every style
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = maxOf(dense.spriteRowMin, tallest)).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = if (showRank) row.spoken else row.spoken.substringAfter(", ") }.padding(vertical = ROW_AIR),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (showRank && !row.rankOnly) Text( // a rank-only row's number is already its rank
            "${row.mon.rank}", Modifier.widthIn(min = with(density) { RANK_WIDTH.toDp() }), style = t.numberDense,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
        )
        SpriteSlot(row.species.spriteId, row.species.types.first(), dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(
                glueShortTail(breakAfterHyphen(row.name)), Modifier.realName(row.name), style = t.body, fontWeight = FontWeight.SemiBold,
                maxLines = if (stacked) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
            )
            if (!stacked && !row.rankOnly) ShareBar(if (scale > 0) row.mon.usage / scale else 0.0, Modifier.padding(top = ROW_AIR), width = 72.dp, height = bar)
            if (stacked) value()
        }
        if (plan.spark) Sparkline(row.mon.trend)
        // One width on every row: the longest usual trend word, so the sparklines line up too.
        if (!stacked) Column(
            if (plan.spark) Modifier.widthIn(min = 20.dp + with(density) { TREND_WIDTH.toDp() }) else Modifier, horizontalAlignment = Alignment.End,
        ) { value() }
    }
}

/** Display-only: "Mega Charizard Y" wraps before "Charizard", so the last letter never stands alone. */
internal fun glueShortTail(name: String): String {
    val i = name.lastIndexOf(' ')
    return if (i > 0 && name.length - i <= 2) name.replaceRange(i, i + 1, "\u00A0") else name
}

/** Above, below and between a row's name and bar; the text's own line height adds the rest. */
private val ROW_AIR = 2.dp

/** Two digits and "Down 0.6" in the 14sp table style (0.6em a character). */
private val RANK_WIDTH = 17.sp
private val TREND_WIDTH = 67.5.sp

/** One option and its share: an optional sprite, the name (wraps by words), a bar and the percent. */
@Composable
fun ShareLineRow(label: String, p: Double, modifier: Modifier = Modifier, spriteId: String? = null, type: String? = null, scale: Double = 1.0) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = "$label, ${app.pokihelp.feature.pro.percentText(p).replace("<", "under ")}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (spriteId != null) SpriteSlot(spriteId, type ?: "normal", Sprites.inline, contentDescription = null)
        Text(breakAfterHyphen(label), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        ShareBar(if (scale > 0) p / scale else 0.0, width = 48.dp)
        PercentText(p, Modifier.widthIn(min = 52.dp))
    }
}

/** The first of [shorts] (longest first) whose width fits [roomPx], else the shortest, which then ends in an ellipsis. */
internal fun pickSource(shorts: List<String>, widthsPx: List<Int>, roomPx: Int): String = shorts.getOrElse(firstFitting(widthsPx, roomPx)) { shorts.last() }

/**
 * The source header, one line: info glyph, the first of [shorts] (longest first) that fits, and a chevron. The whole line
 * opens the details: the [full] source (battles), the [notes] (not in-game ranked, the regulation gap), the update date, the
 * source's link and the check for new data.
 */
@Composable
fun MetaHeader(
    label: String, shorts: List<String>, full: String, url: String?, updated: String?, notes: List<String>, checking: Boolean, onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(label, shorts.first()) { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val link = safeLink(url)
    val c = MaterialTheme.colorScheme
    val body = MaterialTheme.pokiType.body
    val measurer = rememberTextMeasurer()
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open }
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Details shown" else "Details hidden" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (label == SAMPLE_LABEL) StatusTag(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
            else PixelIcon(PixelIcons.info, null, size = Dense.glyph, tint = c.onSurfaceVariant)
            BoxWithConstraints(Modifier.weight(1f)) {
                val text = remember(shorts, body, constraints.maxWidth, measurer) {
                    pickSource(shorts, shorts.map { measurer.measure(it, body, softWrap = false, maxLines = 1).size.width }, constraints.maxWidth)
                }
                // While a check runs the line says so, open or closed.
                Text(if (checking) "Checking…" else text, Modifier.semantics { contentDescription = if (checking) "Checking for new meta data" else shorts.first() }, style = body, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, size = Dense.glyph, tint = c.onSurfaceVariant)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(bottom = Rhythm.item), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            Text(full, style = body, color = c.onSurfaceVariant)
            notes.forEach { Text(it, style = body, color = c.onSurfaceVariant) }
            if (updated != null) Text("Updated $updated", style = body, color = c.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton(
                    if (checking) "Checking" else "Check now", onCheck, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, enabled = !checking,
                    spokenText = if (checking) "Checking for new meta data" else "Check for new meta data",
                )
                if (link != null) PixelButton("Source", { runCatching { uri.openUri(link) } }, style = PixelButtonStyle.Secondary, spokenText = "Open the source: $label")
            }
        }
        DashedDivider()
    }
}

/**
 * The header over live ladder data. [credit] shows in full without a tap, wrapped (it has no short form: their API rules ask
 * for it), and the whole line opens [url] ([linkLabel] for TalkBack). It spans the width with nothing beside it, so it fits
 * two lines on a 360dp phone at 1.3x text (LiveUsageScreensTest). Under it, a toggle opens the [notes] and the check.
 */
@Composable
fun LiveSourceHeader(
    credit: String, url: String, linkLabel: String, notes: List<String>, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(credit) { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val link = safeLink(url)
    val c = MaterialTheme.colorScheme
    val body = MaterialTheme.pokiType.body
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (link != null) Modifier.clickable(role = Role.Button, onClickLabel = linkLabel) { runCatching { uri.openUri(link) } } else Modifier),
            contentAlignment = Alignment.CenterStart,
        ) { Text(credit, style = MaterialTheme.pokiType.caption, color = c.primary, textDecoration = TextDecoration.Underline) }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open }
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Details shown" else "Details hidden" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PixelIcon(PixelIcons.info, null, size = Dense.glyph, tint = c.onSurfaceVariant)
            Text(
                if (checking) "Checking…" else "About this data", Modifier.weight(1f).semantics { if (checking) contentDescription = "Checking for new meta data" },
                style = body, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, size = Dense.glyph, tint = c.onSurfaceVariant)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(bottom = Rhythm.item), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            notes.forEach { Text(it, style = body, color = c.onSurfaceVariant) }
            PixelButton(
                if (checking) "Checking" else "Check now", onCheck, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, enabled = !checking,
                spokenText = if (checking) "Checking for new meta data" else "Check for new meta data",
            )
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
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = teamSpoken(team, data) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(ordinal(team.placing), style = MaterialTheme.pokiType.cardTitle)
                Text(recordText(team), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                mons.forEach { (sp, _) -> SpriteSlot(sp.spriteId, sp.types.first(), Sprites.inline, contentDescription = null) }
            }
        }
        if (onCopy != null) PixelIconButton(PixelIcons.copy, copySpoken(t, team), onCopy, enabled = copyEnabled)
    }
}

@Composable
private fun UsageRowsPreview() = PokiHelpTheme(darkTheme = false) {
    Surface {
        BoxWithConstraints(Modifier.padding(horizontal = screenPadding())) {
            val plan = usageRowPlan(maxWidth.value, LocalDensity.current.fontScale)
            val chomp = app.pokihelp.feature.dex.previewDetailData.speciesById.getValue("garchomp")
            val mega = app.pokihelp.feature.dex.previewDetailData.speciesById.getValue("garchompmega")
            Column {
                listOf(
                    UsageRow(UsageMon("garchomp", 1, 0.414, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList()), chomp, "Garchomp", null),
                    UsageRow(UsageMon("garchompmega", 12, 0.163, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList()), mega, "Mega Garchomp Z", null),
                ).forEach { UsageRowItem(it, 0.414, plan, {}) }
            }
        }
    }
}

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun UsageRows320() =
    CompositionLocalProvider(LocalNarrowWindow provides true) { UsageRowsPreview() }
@Preview(widthDp = 360) @Composable private fun UsageRows360() = UsageRowsPreview()
@Preview(widthDp = 411) @Composable private fun UsageRows411() = UsageRowsPreview()
