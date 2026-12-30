package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LoadProblem
import app.pokihelp.core.designsystem.components.LoadProblemState
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TrendChart
import app.pokihelp.core.designsystem.components.UsageBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberOnline
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.meta.trendPoints
import app.pokihelp.feature.pro.trendSpoken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** One section of the Usage tab: 16dp above its label, [caption] beside it, and [showAll] at the end of the line while rows are hidden. */
@Composable
private fun UsageSection(title: String, caption: String, showAll: Pair<String, () -> Unit>? = null, content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = Spacing.lg)) {
    SectionLabel(title, caption = caption, trailing = showAll?.let { (text, open) -> { TextLink(text, open, spoken = "$text ${title.lowercase()}") } })
    content()
}

/** Usage tab: how often the app's format sees it, then its sets and teammates from the ladder or from the latest tournaments, and the trend. */
@Composable
internal fun UsageTab(usage: UsageView?, name: String, loading: Boolean = false, speciesId: String? = null) {
    if (loading) {
        SkeletonCard(Modifier.padding(screenPadding()), lines = 5)
        return
    }
    if (usage == null) {
        NoMetaData()
        return
    }
    val e = usage.entry
    val tour = usage.tour
    if (e == null && (tour == null || tour.teams == 0)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = detailPad())) { NoLadderUse(usage); UsageFooter(usage, null) }
        return
    }
    var source by rememberSaveable { mutableIntStateOf(0) }
    val cup = source == 1
    Column(Modifier.fillMaxWidth().padding(start = detailPad(), end = detailPad(), top = 12.dp)) {
        when {
            cup && tour != null -> HeadLines("On ${tour.teams} of ${tour.ofTeams} top teams") { HeadCaption(lastTournaments(tour.latest)) }
            e == null -> {} // the reason stands in the lists' place
            // Only places moved here: a change in share points would be a percentage after all.
            usage.rankOnly -> HeadLines("Rank ${e.rank} on the ladder") { HeadCaption("Percentages are not available"); RankMoved(e.mover?.takeIf { it.places }) }
            else -> HeadLines("Used on ${percentText(e.usage)} of ${usage.formatName} teams") { HeadCaption("Rank ${e.rank} on the ladder"); RankMoved(e.mover) }
        }
        SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth().padding(top = 12.dp))
        if (cup) TournamentUse(tour, name) else if (e == null) NoLadderUse(usage) else LadderUse(e, usage, speciesId)
        if (!cup) UsageFooter(usage, null) else if (tour != null) UsageFooter(usage, tour)
    }
}

/** No list is on the phone at all: no connection (Z2) or a file that can't be read (Z3), with a try of its own. */
@Composable
private fun NoMetaData() {
    val load = LocalLoadMeta.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    LoadProblemState(if (rememberOnline()) LoadProblem.Unreadable else LoadProblem.Offline, { if (!busy) { busy = true; scope.launch { try { load() } finally { busy = false } } } }, busy = busy)
}

/** Asks for the meta files again, and the live ranks within their limits; provided by the app shell. */
val LocalLoadMeta = staticCompositionLocalOf<suspend () -> Unit> { {} }

@Composable
private fun NoLadderUse(usage: UsageView) =
    EmptyState(BittoPose.NoResults, "No usage data yet", noUsageReason(usage))

/** Why a Pokémon has no ladder numbers: not in the game yet, not in the live top list (Megas never are), or on too few teams for the usage file. */
internal fun noUsageReason(usage: UsageView): String = when {
    usage.upcoming -> "It isn't in Champions yet"
    usage.notInLiveList -> NOT_IN_LIVE_LIST
    else -> "Too few teams use it"
}

internal const val NOT_IN_LIVE_LIST = "Not in the live top list."

@Composable
private fun HeadLines(title: String, under: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
    Text(title, style = MaterialTheme.pokiType.cardTitle)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { under() }
}

@Composable
private fun HeadCaption(text: String) = Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)

/** How far it moved since the last numbers, after a dot: share points, places on the live ladder, or "New". */
@Composable
private fun RankMoved(m: MoverRow?) {
    if (m == null) return
    HeadCaption("·")
    val up = when (m.kind) { Mover.RISING -> true; Mover.FALLING -> false; Mover.NEW -> null }
    ChangeNumber(
        rankMoveText(m), up,
        Modifier.clearAndSetSemantics { contentDescription = trendSpoken(m.kind, m.delta, places = m.places) }, MaterialTheme.pokiType.body,
    )
}

/** Whether the numbers under the lists are a share or only an order. */
private const val MOST_USED_FIRST = "most used first"
private const val OF_SETS = "share of its sets"
private const val OF_TEAMS = "share of its teams"

@Composable
private fun LadderUse(e: UsageEntry, usage: UsageView, speciesId: String?) {
    // Live data gives ranks and places only: the lists keep their order and say no percent.
    val ranked = usage.rankOnly
    ShareSection("Items", e.items, OF_SETS, ranked, e.otherItems.takeIf { it > 0.001 }?.let { "Other items" to it })
    ShareSection("Abilities", e.abilities, OF_SETS, ranked)
    ShareSection("Moves", e.moves, OF_SETS, ranked)
    ShareSection("Natures and spreads", e.spreads, OF_SETS, ranked, e.otherSpreads.takeIf { it > 0.001 }?.let { "Other spreads" to it })
    ShareSection("Teammates", e.teammates, OF_TEAMS, ranked, sprites = true)
    if (ranked) LiveRankTrend(speciesId, usage, e.rank) else UsageTrend(e)
}

/** The same lists from the latest tournaments' top teams, only those with data, and its best places. */
@Composable
private fun TournamentUse(tour: TourPresence?, name: String) {
    if (tour == null) {
        EmptyState(BittoPose.Sleeping, "No tournament numbers here", "Tournament teams are Doubles only. Switch to Doubles at the top to see them.")
        return
    }
    if (tour.teams == 0) {
        EmptyState(BittoPose.Thinking, null, "$name isn't on a top team in the latest tournaments.")
        return
    }
    ShareSection("Items", tour.items, OF_TEAMS, false)
    ShareSection("Abilities", tour.abilities, OF_TEAMS, false)
    ShareSection("Moves", tour.moves, OF_TEAMS, false)
    ShareSection("Teammates", tour.teammates, OF_TEAMS, false, sprites = true)
    UsageSection("Best places", if (tour.events == 1) "in 1 tournament" else "in ${tour.events} tournaments") {
        tour.best.forEach { UsageLine { Text(it, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
    }
}

/** "Last 4 tournaments", "Last tournament". */
internal fun lastTournaments(n: Int): String = if (n == 1) "Last tournament" else "Last $n tournaments"

/** One list: its first [USAGE_TOP_ROWS] rows, then "Show all 12" at the end of the label opens the rest in place, with what the list left out, and "Show less" closes it again. */
@Composable
private fun ShareSection(title: String, lines: List<ShareLine>, caption: String, ranked: Boolean, other: Pair<String, Double>? = null, sprites: Boolean = false) {
    if (lines.isEmpty()) return
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val cut = lines.size > USAGE_TOP_ROWS && !open
    UsageSection(title, if (ranked) MOST_USED_FIRST else caption, if (lines.size > USAGE_TOP_ROWS) (if (open) "Show less" else "Show all ${lines.size}") to { open = !open } else null) {
        usageRowsShown(lines, open).forEachIndexed { i, l -> if (ranked) RankedLine(i + 1, l) else UsageShareRow(l, sprites) }
        if (!cut && !ranked && other != null) UsageShareRow(ShareLine("", other.first, other.second), false)
    }
}

@Composable
private fun UsageLine(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)

/** One option where no share is known: its place in the order. */
@Composable
private fun RankedLine(place: Int, l: ShareLine) = UsageLine(Modifier.clearAndSetSemantics { contentDescription = "$place, ${l.label}" }) {
    Text("$place", Modifier.width(16.dp), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    if (l.spriteId != null) SpriteSlot(l.spriteId, l.type ?: "normal", Sprites.inline, contentDescription = null)
    Text(l.shown, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** One option and its share: the shared usage row, with a teammate's sprite before the name. The full name and share are spoken. */
@Composable
internal fun UsageShareRow(l: ShareLine, sprite: Boolean) = UsageBar(
    l.shown, l.p.toFloat(), shareText(l.p), "${l.label}, ${shareText(l.p).replace("<", "under ")}", if (sprite) Modifier.heightIn(min = 40.dp) else Modifier,
    leading = if (sprite && l.spriteId != null) ({ SpriteSlot(l.spriteId, l.type ?: "normal", Sprites.inline, contentDescription = null) }) else null,
)

/** The live rank over the days this phone kept ([LocalRankHistory]): ranks only, never a share. No history (under two days), no reader or no id: nothing at all. */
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
    UsageSection("Rank trend", "place on the ladder") {
        TrendChart(rankChartPoints(trend), rankTrendSpoken(trend, usage.formatName))
        val (first, last) = trend.points.first() to trend.points.last()
        TrendEnds("#${first.rank}", dayShort(first.day), dayShort(last.day), "#${last.rank}")
    }
}

/** The monthly share of all teams, from Smogon's files. */
@Composable
private fun UsageTrend(e: UsageEntry) {
    val points = trendPoints(e.trend) ?: return
    val months = e.months.takeLast(points.size)
    val max = points.max().takeIf { it > 0 } ?: return
    val from = months.firstOrNull()?.let(::monthText).orEmpty()
    val to = months.lastOrNull()?.let(::monthText).orEmpty()
    UsageSection("Usage trend", "share of all teams") {
        TrendChart(points.map { (it / max).toFloat() }, "Usage trend: ${percentText(points.first())} in $from, ${percentText(points.last())} in $to")
        TrendEnds(percentText(points.first()), from, to, percentText(points.last()))
        val changed = e.regChanges.filter { it in months && it != months.first() }
        if (changed.isNotEmpty()) Text(
            "The regulation changed in ${changed.joinToString(", ") { monthText(it) }}.", Modifier.padding(top = 4.dp),
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Under a trend line: the first value with its date, and the date with the last value. The chart speaks both. */
@Composable
private fun TrendEnds(first: String, from: String, to: String, last: String) = Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    val t = MaterialTheme.pokiType.caption
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(first, style = t, fontWeight = FontWeight.SemiBold, maxLines = 1)
    Text(from, style = t, color = soft, maxLines = 1)
    Spacer(Modifier.weight(1f))
    Text(to, style = t, color = soft, maxLines = 1)
    Text(last, style = t, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

/** Where the numbers shown come from: the ladder's source, or with [cup] the tournament file's. What they mean opens from the line itself, or from a "?" beside it where the line has no details (live, Sample). */
@Composable
private fun UsageFooter(usage: UsageView, cup: TourPresence?) {
    if (cup != null) {
        SourceLine(cup.label, cup.source, cup.url, Modifier.padding(top = Spacing.lg), details = listOf(TOUR_NOTE))
        return
    }
    val notes = usageNotes(usage)
    val inLine = notesInSourceLine(usage)
    Row(Modifier.padding(top = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        SourceLine(usage.label, usage.source, usage.url, Modifier.weight(1f), details = if (inLine) notes else emptyList())
        if (!inLine && notes.isNotEmpty()) HelpButton(HelpTopic("About these numbers", notes), boxed = false)
    }
}

/** Where the Tournament view's numbers come from: in the footer's details. */
internal const val TOUR_NOTE = "From Limitless tournament results. The Meta tab's Teams list has every team."
