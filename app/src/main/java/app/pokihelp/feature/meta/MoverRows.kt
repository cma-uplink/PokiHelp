package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.trendSpoken
import kotlin.math.abs
import kotlin.math.roundToLong
import java.util.Locale

internal enum class MoverLayout { COLUMNS, END, UNDER }
internal data class MoverRowFit(val layout: MoverLayout, val spark: Boolean)

/**
 * How a mover row [contentDp] wide (inside its card) is laid out. 70 = sprite 40 and three 10dp gaps; the number is 46 sp and the
 * change 56 sp; the name keeps 102 sp; [showRank] adds the rank column (26 sp and a gap). The trend line (56 and a gap) joins when it fits.
 */
internal fun moverRowFit(contentDp: Float, fontScale: Float, showRank: Boolean): MoverRowFit {
    val r = if (showRank) 10 + 26 * fontScale else 0f
    val columns = contentDp >= 70 + r + (102 + 102) * fontScale
    val layout = when {
        columns -> MoverLayout.COLUMNS
        contentDp >= 60 + r + (56 + 102) * fontScale -> MoverLayout.END
        else -> MoverLayout.UNDER
    }
    return MoverRowFit(layout, columns && contentDp >= 136 + r + 204 * fontScale)
}

/** What the name gets in a row [contentDp] wide. */
internal fun moverNameRoom(contentDp: Float, fontScale: Float, showRank: Boolean): Float {
    val fit = moverRowFit(contentDp, fontScale, showRank)
    val r = if (showRank) 10 + 26 * fontScale else 0f
    return when (fit.layout) {
        MoverLayout.COLUMNS -> contentDp - 70 - r - 102 * fontScale - (if (fit.spark) 66 else 0)
        MoverLayout.END -> contentDp - 60 - r - 56 * fontScale
        MoverLayout.UNDER -> contentDp - 50 - r
    }
}

/** The top riser as the page's hero, and the sections without it (it is never repeated in the list). */
internal data class MoverHero(val row: UsageRow, val rest: MoverSections)

/** Null when nothing rose (Q94): no hero. */
internal fun heroOf(sections: MoverSections): MoverHero? =
    sections.rising.firstOrNull()?.let { MoverHero(it, sections.copy(rising = sections.rising.drop(1))) }

/** The live hero's line: "#4 · ▲ 6 places" (the phone has only rank snapshots, so no percent). */
internal fun liveHeroLine(row: UsageRow): String {
    val n = abs(row.mover!!.delta).roundToLong()
    return "#${row.mon.rank} · ▲ $n ${if (n == 1L) "place" else "places"}"
}

/** The hero's trend line (sprite 56, line 84, three 12dp gaps; the name 112 and the big percent 60 sp) needs this much room. */
internal fun heroSparkFits(innerDp: Float, fontScale: Float): Boolean = innerDp >= 176 + 172 * fontScale

/** "Oct" for "2026-10": a trend label's short month. Anything [monthText] can't read stays as it is. */
internal fun shortMonth(month: String): String = monthText(month).substringBefore(' ')

/**
 * UI wave B33: the first and last month a trend line draws ([trendPoints] starts at the first month used), as short months
 * ("Jun" to "Nov"); null when no line is drawn or [months] doesn't match the trend.
 */
internal fun sparkMonths(trend: List<Double?>, months: List<String>): Pair<String, String>? {
    if (trendPoints(trend) == null || months.size != trend.size) return null
    val first = trend.indexOfFirst { it != null }
    return shortMonth(months[first]) to shortMonth(months.last())
}

/** A Movers card's trend column heading, "Jun–Nov": only when every row's line covers the same months (else the label would lie for some). */
internal fun sectionSparkRange(rows: List<UsageRow>, months: List<String>): String? {
    val ranges = rows.map { sparkMonths(it.mon.trend, months) ?: return null }.distinct()
    return ranges.singleOrNull()?.let { "${it.first}–${it.second}" }
}

/** The Smogon top riser's line: "33.5% usage · ▲ +6.8 pts vs Oct" ([delta] in share, 0.068 = 6.8 points); no month, no "vs". */
internal fun heroUsageLine(usage: Double, delta: Double, prevMonth: String?): Pair<String, String> {
    val pts = String.format(Locale.ROOT, "%.1f", abs(delta) * 100)
    val change = (if (delta >= 0) "▲ +" else "▼ −") + "$pts pts" + (prevMonth?.let { " vs ${shortMonth(it)}" } ?: "")
    return "${percentText(usage)} usage · " to change
}

/** One row of a Movers card (frame 51): rank (New only), sprite, name, trend line, number and change; the numbers move under the name when tight. */
@Composable
internal fun MoverRowItem(row: UsageRow, fit: MoverRowFit, showRank: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dense = LocalDenseTokens.current
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val number = if (row.rankOnly) usageValueText(row.mon, rankOnly = true) else percentText(row.mon.usage)
    val change: @Composable () -> Unit = { row.mover?.let { TrendWord(it.kind, it.delta, places = it.places) } }
    Column(modifier.fillMaxWidth()) {
        PixelDivider()
        Row(
            // Owner rule (2026-12-26): a one-line row (COLUMNS) is 48 dp (the 40 dp sprite fits); two lines keep the sprite row's height.
            Modifier.fillMaxWidth().heightIn(min = if (fit.layout == MoverLayout.COLUMNS) dense.rowMin else dense.spriteRowMin)
                .pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick)
                .peekOnRow(row.species.spriteId).clearAndSetSemantics { contentDescription = row.spoken },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showRank) Text(
                "${row.mon.rank}", Modifier.width(with(density) { 26.sp.toDp() }), style = t.body, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
            SpriteSlot(row.species.spriteId, row.species.types.first(), dense.listSprite, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(breakAfterHyphen(glueShortTail(row.name)), Modifier.realName(row.name), style = t.body, fontWeight = FontWeight.SemiBold)
                when (fit.layout) {
                    MoverLayout.COLUMNS -> {}
                    MoverLayout.END -> Text(number, style = t.numberDense, color = muted, maxLines = 1, softWrap = false)
                    MoverLayout.UNDER -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(number, style = t.numberDense, color = muted, maxLines = 1, softWrap = false)
                        change()
                    }
                }
            }
            if (fit.layout == MoverLayout.COLUMNS) {
                if (fit.spark) TrendLine(row.mon.trend)
                Text(number, Modifier.width(with(density) { 46.sp.toDp() }), style = t.numberDense, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            // A minimum, not a fixed width: "▲ +5.8" was cut to "▲ +5." at 360 dp x 1.3 (the arrow and minus are wider glyphs).
            if (fit.layout != MoverLayout.UNDER) Row(Modifier.widthIn(min = with(density) { 56.sp.toDp() }), horizontalArrangement = Arrangement.End) { change() }
        }
    }
}

/**
 * The page's top riser (Q92–Q94): Smogon shows its change, trend line and share; live shows its rank and places only. UI wave B33:
 * the Smogon line reads "33.5% usage · ▲ +6.8 pts vs Oct" and the trend line names its first and last month ([months]: the file's).
 */
@Composable
internal fun TopRiserHero(row: UsageRow, live: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, months: List<String> = emptyList()) {
    val t = MaterialTheme.pokiType
    val fontScale = LocalDensity.current.fontScale
    val spoken = if (live) "Top riser, ${row.name}, Rank ${row.mon.rank}, " + trendSpoken(row.mover!!.kind, row.mover.delta, places = true) else "Top riser, ${row.spoken}"
    PixelCard(modifier, kind = CardKind.Hero, band = MaterialTheme.pokiColors.success, onClick = onClick) {
        BoxWithConstraints(Modifier.clearAndSetSemantics { contentDescription = spoken }) { // under the card, so its tap stays
            val inner = maxWidth.value
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpriteSlot(row.species.spriteId, row.species.types.first(), 56.dp, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text("Top riser", style = t.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(breakAfterHyphen(glueShortTail(row.name)), Modifier.realName(row.name), style = t.cardTitle)
                    // Wave 3 item 8: the stat line stays one line, shrinking to the floor, then "…".
                    if (live) OneLineText(liveHeroLine(row), style = t.numberDense.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.pokiColors.success)
                    else {
                        val (usage, change) = heroUsageLine(row.mon.usage, row.mover!!.delta, months.dropLast(1).lastOrNull())
                        val up = MaterialTheme.pokiColors.success
                        val down = MaterialTheme.colorScheme.error
                        OneLineText(
                            buildAnnotatedString {
                                append(usage)
                                withStyle(SpanStyle(color = if (row.mover.delta >= 0) up else down, fontWeight = FontWeight.SemiBold)) { append(change.substringBefore(" vs ")) }
                                if (" vs " in change) append(" vs " + change.substringAfter(" vs "))
                            },
                            style = t.numberDense,
                        )
                    }
                }
                if (!live && heroSparkFits(inner, fontScale)) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TrendLine(row.mon.trend, width = 84.dp, height = 36.dp)
                    sparkMonths(row.mon.trend, months)?.let { (from, to) ->
                        Row(Modifier.width(84.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(from, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                            Text(to, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

/** One Movers card: its title, the column labels in COLUMNS layout, then [rows]. [none] null with no rows draws nothing (the hero emptied it). */
internal fun LazyListScope.moverSection(
    key: String, title: String, rows: List<UsageRow>, live: Boolean, showRank: Boolean, none: String?, contentDp: Float, fontScale: Float, onOpen: (String) -> Unit,
    months: List<String> = emptyList(), // UI wave B33: the trend column says which months its lines cover
) {
    if (rows.isEmpty() && none == null) return
    item(key = key) {
        val fit = moverRowFit(contentDp, fontScale, showRank)
        val density = LocalDensity.current
        val t = MaterialTheme.pokiType
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        MetaBox(Capped, vertical = 2.dp) {
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, Modifier.weight(1f), style = t.eyebrow, color = muted)
                if (rows.isNotEmpty() && fit.layout == MoverLayout.COLUMNS) {
                    if (fit.spark) sectionSparkRange(rows, months)?.let { range ->
                        Text(range, Modifier.width(56.dp), style = t.caption, color = muted, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    Text(if (live) "Rank" else "Usage", Modifier.width(with(density) { 46.sp.toDp() }), style = t.caption, color = muted, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text("Change", Modifier.width(with(density) { 56.sp.toDp() }), style = t.caption, color = muted, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            if (rows.isEmpty()) Body(none!!, Modifier.heightIn(min = 32.dp))
            rows.forEach { r -> MoverRowItem(r, fit, showRank, { onOpen(r.id) }) }
        }
    }
}
