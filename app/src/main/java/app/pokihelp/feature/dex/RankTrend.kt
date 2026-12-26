package app.pokihelp.feature.dex

import androidx.compose.runtime.staticCompositionLocalOf
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.feature.meta.dateText

/**
 * Reads the phone's own daily live rank snapshots for a format (MetaRepository.rankSnapshots, the history the live Movers and
 * rank arrows use); the app root provides it. Null (previews, tests) shows no rank trend.
 */
val LocalRankHistory = staticCompositionLocalOf<(suspend (doubles: Boolean) -> List<RankSnapshot>)?> { null }

/** One day on the live ladder: [day] "2026-12-22" and the rank that day. */
data class RankPoint(val day: String, val rank: Int)

/** A Pokémon's live ranks over the kept days, oldest first; [best] is its highest place (the smallest number). */
data class RankTrend(val points: List<RankPoint>) {
    val best: Int get() = points.minOf { it.rank }
    val worst: Int get() = points.maxOf { it.rank }
}

/**
 * [id]'s live ranks from [snapshots] (days it was not ranked are left out), plus [current] (today's live rank) when its day is not
 * kept yet; one point per day, oldest first. Null under two points: no history, so the page shows nothing. Ranks only: live data
 * has no usage share.
 */
fun rankTrend(snapshots: List<RankSnapshot>, id: String, current: RankPoint? = null): RankTrend? {
    val byDay = LinkedHashMap<String, Int>()
    snapshots.sortedBy { it.day }.forEach { s -> s.ranks[id]?.takeIf { it > 0 }?.let { byDay[s.day] = it } }
    if (current != null && current.rank > 0 && current.day.isNotBlank() && current.day !in byDay) byDay[current.day] = current.rank
    val points = byDay.entries.sortedBy { it.key }.map { RankPoint(it.key, it.value) }
    return points.takeIf { it.size >= 2 }?.let(::RankTrend)
}

/**
 * The chart's heights, 0..1 with higher meaning a better place (rank 1 at the top): the best rank kept draws at 0.9 and the worst
 * at 0.1, so the line never touches the edges. All one rank draws flat in the middle.
 */
fun rankChartPoints(t: RankTrend): List<Float> {
    val best = t.best
    val worst = t.worst
    if (best == worst) return t.points.map { 0.5f }
    return t.points.map { 0.1f + 0.8f * (worst - it.rank).toFloat() / (worst - best) }
}

/** The line under the chart: "#12 on 1 Dec to #8 on 26 Dec · best #6". */
fun rankTrendLine(t: RankTrend): String {
    val first = t.points.first()
    val last = t.points.last()
    return "#${first.rank} on ${dayShort(first.day)} to #${last.rank} on ${dayShort(last.day)} · best #${t.best}"
}

/** What TalkBack hears for the chart. */
fun rankTrendSpoken(t: RankTrend, formatName: String): String {
    val first = t.points.first()
    val last = t.points.last()
    return "$formatName ladder rank over ${t.points.size} days: rank ${first.rank} on ${dayShort(first.day)}, rank ${last.rank} on ${dayShort(last.day)}, best rank ${t.best}"
}

/** "26 Dec" from "2026-12-26" (the year is left out: the history is at most 30 days). */
private fun dayShort(day: String): String = dateText(day).substringBeforeLast(' ').takeIf { it.isNotBlank() && it != day } ?: dateText(day)

/** The rank trend's header tag: what it is and where from, "ladder rank · live 26 Dec". */
fun rankTrendTag(shortSource: String): String = "ladder rank" + shortSource.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

/** The Smogon usage trend's header tag (A10): the percents are a share of all teams that month, "share of all teams · Smogon Nov 2026". */
fun usageTrendTag(shortSource: String): String = "share of all teams" + shortSource.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
