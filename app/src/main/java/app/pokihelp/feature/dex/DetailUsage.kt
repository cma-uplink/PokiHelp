package app.pokihelp.feature.dex

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TrendChart
import app.pokihelp.core.designsystem.components.cardLook
import app.pokihelp.core.designsystem.components.drawValueBar
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.meta.LADDER_NOTE
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.trendPoints
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText

/** A flat card with its own padding (the shared card pads one amount on every side). */
@Composable
internal fun DexCard(modifier: Modifier = Modifier, padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c8, color = MaterialTheme.pokiColors.cardFill, contentColor = c.onSurface,
        border = c.outlineVariant, depth = cardLook(CardKind.Flat).depth,
    ) { Column(Modifier.fillMaxWidth().padding(padding), content = content) }
}

/** A card whose first line is its eyebrow header, at least 32 dp tall. */
@Composable
internal fun EyebrowCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    DexCard(modifier, PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
        Box32 { Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }

@Composable
private fun Box32(content: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) { content() }

/** How a row of a usage card looks: the first (top) row of a card is bigger and bold. */
internal data class ShareRowStyle(val minHeight: Dp, val bar: Dp, val bold: Boolean)

internal fun shareRowStyle(top: Boolean): ShareRowStyle = if (top) ShareRowStyle(48.dp, 12.dp, true) else ShareRowStyle(36.dp, 8.dp, false)

/** Usage tab (pro spec 8.2/10): real ladder numbers for the app's format, sets and teammates, the trend, and tournament use. */
@Composable
internal fun UsageTab(usage: UsageView?, name: String, loading: Boolean = false) {
    if (loading) {
        SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(200.dp))
        return
    }
    if (usage == null) {
        EmptyState(BittoPose.Sleeping, "No usage stats yet", "Meta data hasn't loaded. Open the Meta tab and tap Check now.")
        return
    }
    val e = usage.entry
    var source by rememberSaveable { mutableIntStateOf(0) }
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // The honesty note says what the shares mean; with the live list it is the live wording.
    val note = (if (usage.notInLiveList) listOfNotNull(usage.regulationNote) // no shares follow, so no note about them
    else if (usage.rankOnly) listOfNotNull(LIVE_SHARES_NOTE, usage.regulationNote)
    else listOfNotNull(LADDER_NOTE, usage.regulationNote, "Updated ${dateText(usage.updated)}.")).joinToString(" ")
    if (e == null) {
        Column(Modifier.fillMaxWidth().padding(screenPadding())) {
            EmptyState(
                BittoPose.Thinking, "No usage data yet",
                if (usage.notInLiveList) NOT_IN_LIVE_LIST else "$name isn't in the ${usage.formatName} numbers. It may be new in this regulation or rarely used.",
            )
            Spacer(Modifier.height(8.dp))
            PixelDivider()
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SourceLine(usage.label, usage.source, usage.url)
                HonestyNote(note)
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
        // (2) Ladder or Tournament
        SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth())
        // (3) the source, (4) what the numbers mean
        SourceLine(usage.label, usage.source, usage.url)
        HonestyNote(note)
        if (source == 1) {
            TournamentUse(usage.tour, name)
            return@Column
        }
        // (5) the cards, in the one order the design gives; each cut to its cap
        fun <T> List<T>.capped(card: UsageCard): List<T> = usageCap(card)?.let { take(it) } ?: this
        usageCardOrder().forEach { card ->
            when (card) {
                UsageCard.ITEMS -> ShareCard("Items", e.items.capped(card), e.otherItems.takeIf { it > 0.001 }?.let { "Other items" to it })
                UsageCard.ABILITIES -> ShareCard("Abilities", e.abilities.capped(card))
                UsageCard.MOVES -> ShareCard("Moves", e.moves.capped(card))
                UsageCard.TREND -> UsageTrend(e)
                UsageCard.SPREADS -> ShareCard("Spreads", e.spreads.capped(card), e.otherSpreads.takeIf { it > 0.001 }?.let { "Other spreads" to it })
                UsageCard.TEAMMATES -> ShareCard("Teammates", e.teammates.capped(card), sprites = true)
            }
        }
    }
}

/** "Rank 1 on the ladder · last month 35.6% · lead share 8.0%". */
internal fun usageSummary(e: UsageEntry): String = listOfNotNull(
    "Rank ${e.rank} on the ladder",
    e.prevUsage?.let { "last month ${percentText(it)}" } ?: "not used last month",
    e.lead?.let { "lead share ${percentText(it)}" },
).joinToString(" · ")

@Composable
private fun UsageTrend(e: UsageEntry) {
    val points = trendPoints(e.trend) ?: return
    val months = e.months.takeLast(points.size)
    val max = points.max().takeIf { it > 0 } ?: return
    val from = months.firstOrNull()?.let(::monthText).orEmpty()
    val to = months.lastOrNull()?.let(::monthText).orEmpty()
    EyebrowCard("Usage trend") {
        TrendChart(points.map { (it / max * 0.9).toFloat() }, "Usage trend: ${percentText(points.first())} in $from, ${percentText(points.last())} in $to")
        Text(
            "$from to $to · high ${percentText(max)} · now ${percentText(points.last())}",
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val changed = e.regChanges.filter { it in months && it != months.first() }
        if (changed.isNotEmpty()) HonestyNote("The regulation changed in ${changed.joinToString(", ") { monthText(it) }}.")
    }
}

@Composable
private fun ShareCard(title: String, lines: List<ShareLine>, other: Pair<String, Double>? = null, sprites: Boolean = false) {
    if (lines.isEmpty()) return
    EyebrowCard(title) {
        lines.forEachIndexed { i, l -> UsageShareRow(l.label, l.p, top = i == 0, spriteId = l.spriteId.takeIf { sprites }, type = l.type) }
        other?.let { (label, p) -> UsageShareRow(label, p, top = false) }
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
        Row(Modifier.width(132.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (spriteId != null) SpriteSlot(spriteId, type ?: "normal", Sprites.inline, contentDescription = null)
            Text(label, Modifier.weight(1f), style = if (top) t.cardTitle else t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Canvas(Modifier.weight(1f).height(style.bar)) {
            val f = p.toFloat().coerceIn(0f, 1f)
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
    EyebrowCard("Top teams") {
        Text(
            if (tour.teams == 0) "$name isn't on any of the ${tour.ofTeams} top teams in the latest tournaments."
            else "On ${tour.teams} of ${tour.ofTeams} top teams, in ${tour.events} ${if (tour.events == 1) "event" else "events"}.",
            style = MaterialTheme.pokiType.body,
        )
        tour.best.forEach { Text(it, style = MaterialTheme.pokiType.body) }
        HonestyNote("From Limitless tournament results. The Meta tab's Teams list has every team.")
    }
}
