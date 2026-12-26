package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.SkeletonCard
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TrendChart
import app.pokihelp.core.designsystem.components.drawValueBar
import app.pokihelp.core.designsystem.components.rememberBarFill
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.meta.trendPoints
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.feature.datastatus.DataStatusLink
import kotlinx.coroutines.CancellationException

/**
 * A Usage section, the team slot editor's look: a divider, then the label and its [content] (no card). Call it in a column spaced
 * by [Rhythm.block]. A10: [tag] after the label says what the percents are a share of and where they come from.
 */
@Composable
private fun UsageSection(title: String, tag: String? = null, content: @Composable ColumnScope.() -> Unit) {
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        if (tag == null) SectionLabel(title)
        else SectionLabel(title) {
            OneLineText(tag, Modifier.widthIn(max = 230.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(content = content)
    }
}

/** How a row of a usage section looks: the first (top) row of a section is bigger and bold. */
internal data class ShareRowStyle(val minHeight: Dp, val bar: Dp, val bold: Boolean)

/** Owner rule (2026-12-26, no wasted space): rows that are read, not tapped, take 40 dp (top) and 32 dp; they were 48 and 36. */
internal fun shareRowStyle(top: Boolean): ShareRowStyle = if (top) ShareRowStyle(40.dp, 12.dp, true) else ShareRowStyle(32.dp, 8.dp, false)

/** Usage tab (pro spec 8.2/10): real ladder numbers for the app's format, sets and teammates, the trend, and tournament use. */
@Composable
internal fun UsageTab(usage: UsageView?, name: String, loading: Boolean = false, speciesId: String? = null) {
    if (loading) {
        SkeletonCard(Modifier.padding(screenPadding()), lines = 5)
        return
    }
    if (usage == null) {
        // Wave 2 item 5: the data status page says what loaded and what didn't, with a Retry.
        EmptyState(BittoPose.Sleeping, "No usage stats yet", "Meta data hasn't loaded. Open the Meta tab and tap Check now.") { DataStatusLink() }
        return
    }
    val e = usage.entry
    var source by rememberSaveable { mutableIntStateOf(0) }
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // What the numbers mean: in the footer line's details (a tap opens them), or behind a "?" where that line has none (live, Sample).
    val notes = usageNotes(usage) + listOfNotNull(TOUR_NOTE.takeIf { source == 1 && usage.tour != null })
    val inLine = notesInSourceLine(usage)
    val help = HelpTopic("About these numbers", notes)
    if (e == null) {
        Column(Modifier.fillMaxWidth().padding(screenPadding())) {
            EmptyState(
                BittoPose.Thinking, "No usage data yet",
                if (usage.notInLiveList) NOT_IN_LIVE_LIST else "$name isn't in the ${usage.formatName} numbers. It may be new in this regulation or rarely used.",
            )
            Spacer(Modifier.height(8.dp))
            PixelDivider()
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceLine(usage.label, usage.source, usage.url, Modifier.weight(1f), details = if (inLine) notes else emptyList())
                if (!inLine && notes.isNotEmpty()) HelpButton(help, boxed = false)
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        // (1) the headline: a rank for live ladder data (never a made-up 0%), else today's "Used on" line
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (usage.rankOnly) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                Text("#${e.rank}", style = t.headline)
                Text("on the ${usage.formatName} ladder", Modifier.weight(1f, fill = false), style = t.body, color = ink)
            } else {
                Text("Used on ${percentText(e.usage)} of ${usage.formatName} teams", style = t.cardTitle)
                Text(usageSummary(e), style = t.body, color = ink)
                e.mover?.let { TrendWord(it.kind, it.delta, places = it.places) }
            }
        }
        // (2) Ladder or Tournament; live data's notes sit behind the "?" at its end
        Row(verticalAlignment = Alignment.CenterVertically) {
            SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.weight(1f))
            if (!inLine && notes.isNotEmpty()) HelpButton(help, boxed = false)
        }
        // (3) the sections, in the one order the design gives; each cut to its cap
        if (source == 1) TournamentUse(usage.tour, name)
        else {
            fun <T> List<T>.capped(card: UsageCard): List<T> = usageCap(card)?.let { take(it) } ?: this
            val sets = shareHeaderTag(teammates = false, usage.shortSource)
            usageCardOrder().forEach { card ->
                when (card) {
                    UsageCard.ITEMS -> ShareCard("Items", sets, e.items.capped(card), e.otherItems.takeIf { it > 0.001 }?.let { "Other items" to it })
                    UsageCard.ABILITIES -> ShareCard("Abilities", sets, e.abilities.capped(card))
                    UsageCard.MOVES -> ShareCard("Moves", sets, e.moves.capped(card))
                    // Live data: the rank over the days the phone kept (ranks only); Smogon: its monthly share, labelled.
                    UsageCard.TREND -> if (usage.rankOnly) LiveRankTrend(speciesId, usage, e.rank) else UsageTrend(e, usage.shortSource)
                    UsageCard.SPREADS -> ShareCard("Spreads", sets, e.spreads.capped(card), e.otherSpreads.takeIf { it > 0.001 }?.let { "Other spreads" to it })
                    UsageCard.TEAMMATES -> ShareCard("Teammates", shareHeaderTag(teammates = true, usage.shortSource), e.teammates.capped(card), sprites = true)
                }
            }
        }
        // (4) the footer: where the numbers come from (the live credit in full), and what they mean when the line can hold it
        PixelDivider()
        SourceLine(usage.label, usage.source, usage.url, details = if (inLine) notes else emptyList())
    }
}

/** "Rank 1 on the ladder · last month 35.6% · lead share 8.0%". */
internal fun usageSummary(e: UsageEntry): String = listOfNotNull(
    "Rank ${e.rank} on the ladder",
    e.prevUsage?.let { "last month ${percentText(it)}" } ?: "not used last month",
    e.lead?.let { "lead share ${percentText(it)}" },
).joinToString(" · ")

/**
 * Wave 2 item 6: the live rank over the days this phone kept ([LocalRankHistory]), as a small stepped line with rank 1 at the top.
 * Ranks only, never a share. No history for this Pokémon (under two days), no history reader, or no id: nothing at all.
 */
@Composable
private fun LiveRankTrend(speciesId: String?, usage: UsageView, rank: Int) {
    val load = LocalRankHistory.current ?: return
    if (speciesId == null) return
    val doubles = usage.formatName == "Doubles"
    val snapshots by produceState<List<RankSnapshot>?>(null, load, doubles) {
        value = try { load(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
    }
    val trend = remember(snapshots, speciesId, rank, usage.updated) {
        snapshots?.let { rankTrend(it, speciesId, RankPoint(usage.updated.take(10), rank)) }
    } ?: return
    UsageSection("Rank trend", rankTrendTag(usage.shortSource)) {
        TrendChart(rankChartPoints(trend), rankTrendSpoken(trend, usage.formatName))
        Text(rankTrendLine(trend), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UsageTrend(e: UsageEntry, shortSource: String) {
    val points = trendPoints(e.trend) ?: return
    val months = e.months.takeLast(points.size)
    val max = points.max().takeIf { it > 0 } ?: return
    val from = months.firstOrNull()?.let(::monthText).orEmpty()
    val to = months.lastOrNull()?.let(::monthText).orEmpty()
    UsageSection("Usage trend", usageTrendTag(shortSource)) {
        TrendChart(points.map { (it / max * 0.9).toFloat() }, "Usage trend: ${percentText(points.first())} in $from, ${percentText(points.last())} in $to")
        Text(
            "$from to $to · high ${percentText(max)} · now ${percentText(points.last())}",
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val changed = e.regChanges.filter { it in months && it != months.first() }
        if (changed.isNotEmpty()) HonestyNote("The regulation changed in ${changed.joinToString(", ") { monthText(it) }}.")
    }
}

/** One Usage section of shares. B11: the top [USAGE_TOP_ROWS] rows, then "Show all N ›" opens the rest (and the "Other" row) in place. */
@Composable
private fun ShareCard(title: String, tag: String, lines: List<ShareLine>, other: Pair<String, Double>? = null, sprites: Boolean = false) {
    if (lines.isEmpty()) return
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val total = lines.size + if (other != null) 1 else 0
    UsageSection(title, tag) {
        usageRowsShown(lines, open).forEachIndexed { i, l -> UsageShareRow(l.label, l.p, top = i == 0, spriteId = l.spriteId.takeIf { sprites }, type = l.type) }
        if (open || total <= USAGE_TOP_ROWS) other?.let { (label, p) -> UsageShareRow(label, p, top = false) }
        if (!open) showAllText(total)?.let { ShowAllRow(it, "Show all $total ${title.lowercase()}") { open = true } }
    }
}

/** B11's opener: "Show all 7 ›", a 48 dp text row. */
@Composable
private fun ShowAllRow(text: String, spoken: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = spoken; role = Role.Button },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold), color = c.onSurface, maxLines = 1)
        PixelIcon(PixelIcons.chevronRight, null, tint = c.onSurfaceVariant)
    }
}

/** One option and its share: the name (one line, 132 dp), a bar and the percent. The full name and share are spoken. */
@Composable
internal fun UsageShareRow(label: String, p: Double, top: Boolean, spriteId: String? = null, type: String? = null) {
    val style = shareRowStyle(top)
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(
        Modifier.fillMaxWidth().heightIn(min = style.minHeight).clearAndSetSemantics { contentDescription = "$label, ${percentText(p).replace("<", "under ")}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The sprite sits before the 132 dp name cell, so a teammate's name gets the full cell.
        if (spriteId != null) SpriteSlot(spriteId, type ?: "normal", Sprites.inline, contentDescription = null)
        Text(label, Modifier.width(132.dp), style = if (top) t.cardTitle else t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val shown = rememberBarFill(p.toFloat().coerceIn(0f, 1f)) // fills block by block when the tab opens (item 12)
        Canvas(Modifier.weight(1f).height(style.bar)) {
            val f = shown()
            drawValueBar(f, f, ext.value, ext.value, ext.track, c.outline)
        }
        Text(
            percentText(p), Modifier.widthIn(min = 46.dp),
            style = t.numberDense.copy(fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal), textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun TournamentUse(tour: TourPresence?, name: String) {
    if (tour == null) {
        EmptyState(BittoPose.Sleeping, "No tournament numbers here", "Tournament teams are Doubles only. Switch to Doubles at the top to see them.")
        return
    }
    UsageSection("Top teams") {
        Text(
            if (tour.teams == 0) "$name isn't on any of the ${tour.ofTeams} top teams in the latest tournaments."
            else "On ${tour.teams} of ${tour.ofTeams} top teams, in ${tour.events} ${if (tour.events == 1) "event" else "events"}.",
            style = MaterialTheme.pokiType.body,
        )
        tour.best.forEach { Text(it, style = MaterialTheme.pokiType.body) }
    }
}

/** Where the Tournament view's numbers come from: with the tab's other notes, in the footer's details or behind its "?". */
internal const val TOUR_NOTE = "From Limitless tournament results. The Meta tab's Teams list has every team."
