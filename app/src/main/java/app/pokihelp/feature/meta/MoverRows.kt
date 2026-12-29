package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.trendSpoken
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.ui.openBesideMark

const val COMPARED_LAST_MONTH = "Compared with last month"
const val NO_BIG_CHANGES = "No big changes since last month."
const val LIVE_NO_BIG_CHANGES = "No big changes on the ladder since then."
const val TOO_EARLY_TITLE = "Not enough days yet"
const val TOO_EARLY_BODY = "Changes need two updates"

/** The top riser as the page's hero, and the sections without it (it is never repeated in the list). */
internal data class MoverHero(val row: UsageRow, val rest: MoverSections)

/** Null when nothing rose (Q94): no hero. */
internal fun heroOf(sections: MoverSections): MoverHero? =
    sections.rising.firstOrNull()?.let { MoverHero(it, sections.copy(rising = sections.rising.drop(1))) }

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

/** The Movers tab's numbers can't be worked out yet: live ranks without a week of history and no month of Smogon's to stand in, or only one month. */
internal fun moversTooEarly(s: MetaState): Boolean = s.liveMovers == null && (s.format == null || compareMonth(s.format) == null)

/** The day or month a list compares with, and whether it is the live ladder. */
internal fun moversCompare(s: MetaState): String = s.liveMovers?.let { liveCompareText(it.since) } ?: COMPARED_LAST_MONTH

/**
 * The Movers tab (M3): what it compares with, Share and the "?", the top riser on one line (never repeated below), then Rising and
 * Falling as tables, and New and the trend lines behind an arrow. Live ranks compare places over at least 7 days; Smogon's list
 * compares last month's shares. An amber line says when the months are an older regulation than the app's [appRegulation].
 */
@Composable
internal fun MoversTab(s: MetaState, list: LazyListState, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit, appRegulation: String = "") {
    val week = remember(s.liveMovers, s.movers, s.file, s.format, s.doubles) { metaWeekOf(s) } // what Share draws; null: nothing moved
    var sharing by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var newOpen by rememberSaveable { mutableStateOf(false) }
    var trendsOpen by rememberSaveable { mutableStateOf(false) }
    val live = s.liveMovers
    val m = live?.sections ?: s.movers
    val tooEarly = moversTooEarly(s)
    val hero = remember(m) { heroOf(m) }
    val rest = hero?.rest ?: m
    val f = s.format
    val info = live?.let { liveInfo(it.updated, s.doubles, it.since) }
        ?: usageInfo(s, listOfNotNull(f?.let(::compareMonth)?.let { "$it." }, f?.let(::compareNote), SMOGON_MOVERS_NOTE.takeIf { s.live != null }))
        ?: s.live?.let { liveInfo(it.updated, s.doubles, null) }
    val older = if (live == null && f != null) olderMoversNotice(f.regulation, appRegulation, live = s.live != null) else null
    MetaList(list, gap = 0.dp) {
        older?.let { text -> item(key = "older") { AmberNotice(text, Capped.padding(bottom = Spacing.xs)) } }
        item(key = "top") {
            Row(Capped.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(moversCompare(s), Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (week != null && !tooEarly) PixelIconButton(Glyphs.picture.icon, "Share as image", { sharing = true }, boxed = false)
                MetaHelp { about = true }
            }
        }
        when {
            tooEarly -> item(key = "early") { EmptyState(BittoPose.Idle, TOO_EARLY_TITLE, TOO_EARLY_BODY, Capped) }
            m.isEmpty -> item(key = "flat") {
                MetaStatusLine(if (live != null) LIVE_NO_BIG_CHANGES else NO_BIG_CHANGES, Capped, Glyphs.minus, StatusTone.NEUTRAL, MaterialTheme.pokiType.cardTitle)
            }
            else -> {
                hero?.let { h -> item(key = "hero") { TopRiserRow(h.row, { onOpen(h.row.id) }, Capped.openBesideMark(h.row.id)) } }
                moverTable("rising", "Rising", rest.rising, if (hero != null) null else noneText(live != null), onOpen)
                moverTable("falling", "Falling", rest.falling, noneText(live != null), onOpen)
                if (rest.new.isNotEmpty()) moverTable("new", "New", rest.new, null, onOpen, newOpen) { newOpen = !newOpen }
                val lines = if (live != null || f == null) emptyList() else (listOfNotNull(hero?.row) + rest.rising + rest.falling).filter { trendPoints(it.mon.trend) != null }
                if (lines.isNotEmpty()) item(key = "trends") {
                    Column(Capped.padding(top = 12.dp)) {
                        SectionLabel(trendsTitle(lines, f!!.months), open = trendsOpen, onToggle = { trendsOpen = !trendsOpen })
                        if (trendsOpen) lines.forEach { r -> TrendRow(r) { onOpen(r.id) } }
                    }
                }
            }
        }
        val words = if (tooEarly) null else live?.let { liveWords(it.updated) } ?: s.file?.takeIf { f != null }?.let { fileWords(it.label, it.generatedAt) } ?: s.live?.let { liveWords(it.updated) }
        words?.let { w -> item(key = "credit") { MetaSourceLine(w.text, { about = true }, Capped.padding(top = if (m.isEmpty) 0.dp else 12.dp), w.spoken) } }
    }
    if (sharing && week != null) MetaWeekSheet(week) { sharing = false }
    if (about && info != null) SourceInfoSheet(info, checking, onCheck) { about = false }
}

private fun noneText(live: Boolean) = if (live) "None since then." else "None this month."

/** "Trend lines, Jun–Nov"; without the months when the lines cover different ones. */
internal fun trendsTitle(rows: List<UsageRow>, months: List<String>): String = "Trend lines" + (sectionSparkRange(rows, months)?.let { ", $it" } ?: "")

/** The top riser on one line between two lines: its share and the points it gained, or its live rank and the places. */
@Composable
private fun TopRiserRow(row: UsageRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val spoken = if (row.rankOnly) "Rank ${row.mon.rank}, ${row.name}, " + trendSpoken(row.mover!!.kind, row.mover.delta, places = true) else row.spoken
    Column(modifier) {
        PixelDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick).peekOnRow(row.species.spriteId)
                .clearAndSetSemantics { contentDescription = "Top riser, $spoken" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SpriteSlot(row.species.spriteId, row.species.types.first(), 32.dp, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text("Top riser", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(row.name, style = t.cardTitle, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
            Text(usageValueText(row.mon, row.rankOnly), style = t.numberMid, maxLines = 1, softWrap = false)
            row.mover?.let { MoverChange(it, style = t.label) }
        }
        PixelDivider()
    }
}

/** A table's two number columns: at least the design's width, wider with large text, so the heads and the numbers share one edge. */
@Composable
private fun NumberCell(design: Int, content: @Composable () -> Unit) =
    Box(Modifier.widthIn(min = with(LocalDensity.current) { design.sp.toDp() }), contentAlignment = Alignment.CenterEnd) { content() }

/** Rising, Falling or New: a head with the columns' names, then one 36dp line each. [none] null with no rows draws nothing; [onToggle] folds the table. */
private fun LazyListScope.moverTable(
    key: String, title: String, rows: List<UsageRow>, none: String?, onOpen: (String) -> Unit, open: Boolean = true, onToggle: (() -> Unit)? = null,
) {
    if (rows.isEmpty() && none == null) return
    item(key = key) {
        val caption = MaterialTheme.pokiType.caption
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Column(Capped.padding(top = if (onToggle != null) 12.dp else 9.dp)) {
            if (onToggle != null) SectionLabel(title, open = open, onToggle = onToggle)
            else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(title, Modifier.weight(1f).offset(y = 2.dp)) // on the line of the column names
                if (rows.isNotEmpty()) {
                    NumberCell(USAGE_COLUMN) { Text(if (rows.first().rankOnly) "Rank" else "Usage", style = caption, color = soft, textAlign = TextAlign.End) }
                    NumberCell(CHANGE_COLUMN) { Text("Change", style = caption, color = soft, textAlign = TextAlign.End) }
                }
            }
            if (rows.isEmpty()) Body(none!!, Modifier.heightIn(min = 32.dp))
            if (open) rows.forEach { r -> MoverRowItem(r) { onOpen(r.id) } }
        }
    }
}

private const val USAGE_COLUMN = 52
private const val CHANGE_COLUMN = 56

@Composable
private fun MoverRowItem(row: UsageRow, onClick: () -> Unit) = MoverLine(row, onClick) {
    NumberCell(USAGE_COLUMN) { Text(usageValueText(row.mon, row.rankOnly), style = MaterialTheme.pokiType.numberDense, maxLines = 1, softWrap = false) }
    NumberCell(CHANGE_COLUMN) { row.mover?.let { MoverChange(it) } }
}

@Composable
private fun TrendRow(row: UsageRow, onClick: () -> Unit) = MoverLine(row, onClick) { TrendLine(row.mon.trend) }

/** One line of a table: sprite, name, and what its columns hold; the whole line opens the Pokémon. */
@Composable
private fun MoverLine(row: UsageRow, onClick: () -> Unit, columns: @Composable () -> Unit) = Column(Modifier.openBesideMark(row.id)) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick).peekOnRow(row.species.spriteId)
            .clearAndSetSemantics { contentDescription = row.spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SpriteSlot(row.species.spriteId, row.species.types.first(), 28.dp, contentDescription = null)
        Text(row.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
        columns()
    }
    PixelDivider()
}

/** An amber line when what a tab shows is not what the format pill says. Icon and words, never colour alone. */
@Composable
internal fun AmberNotice(text: String, modifier: Modifier = Modifier) {
    val x = MaterialTheme.pokiColors
    Row(
        modifier.pixelSurface(shape = PixelShapes.c4, fill = x.warningContainer).padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        PixelIcon(Glyphs.watch.icon, null, Modifier.padding(top = 2.dp), size = Dense.glyph, tint = x.onWarningContainer)
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = x.onWarningContainer)
    }
}

/** The Meta this week card in the share sheet, drawn in the app's theme. */
@Composable
private fun MetaWeekSheet(week: MetaWeek, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val spoken = remember(week) { week.title + ": " + week.sections.joinToString("; ") { sec -> sec.title + " " + sec.entries.joinToString(", ") { it.name } } }
    CardShareSheet(
        week.shareLabel, spoken, week, { dark -> renderMetaWeekCard(context, week, dark) }, week.title, "Share meta picture", "meta-week-card.png",
        // The tab's snackbar sits under the sheet: a failed share shows as a note in the sheet.
        onMessage = null, onDismiss = onDismiss, aspect = 0.72f,
    )
}
