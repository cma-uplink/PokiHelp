package app.pokihelp.core.notify

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.RankSnapshot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields

/** Places among species both days list, so a data update that adds species never pushes the others down. */
const val WATCH_MIN_PLACES = 3
const val WATCH_BASE_DAYS = 2
const val WATCH_REPEAT_DAYS = 3
const val WATCH_MAX_NAMES = 3
private const val WEEKLY_HOUR = 9

/** A watched species that moved [places] (+ = up). */
data class WatchMove(val id: String, val places: Int)

/**
 * Places each species in [current] moved against [base] (+ = up), counted among the species both list: ranks are numbered
 * over the ids the app knew that day. Only species in both maps appear. Live movers and the watchlist share this rule.
 */
fun placesMoved(current: Map<String, Int>, base: Map<String, Int>): Map<String, Int> {
    val nowPlace = current.entries.filter { it.key in base }.sortedBy { it.value }.mapIndexed { i, e -> e.key to i + 1 }.toMap()
    val thenPlace = base.entries.filter { it.key in nowPlace }.sortedBy { it.value }.mapIndexed { i, e -> e.key to i + 1 }.toMap()
    return nowPlace.mapValues { (id, now) -> thenPlace.getValue(id) - now }
}

/**
 * Big moves of [watched] species since the newest snapshot at least [WATCH_BASE_DAYS] days older than [today]. Moves of at
 * least [WATCH_MIN_PLACES] places stay; a species+direction in [alreadySent] within [WATCH_REPEAT_DAYS] days is dropped.
 * Biggest first, then by id. No usable base: empty.
 */
fun dailyWatchMoves(
    current: Map<String, Int>, snapshots: List<RankSnapshot>, today: LocalDate, watched: Set<String>, alreadySent: Map<String, LocalDate>,
): List<WatchMove> {
    val base = snapshots.filter { s -> runCatching { !LocalDate.parse(s.day).isAfter(today.minusDays(WATCH_BASE_DAYS.toLong())) }.getOrDefault(false) }
        .maxByOrNull { it.day }?.takeIf { it.ranks.isNotEmpty() } ?: return emptyList()
    return placesMoved(current, base.ranks)
        .filter { (id, p) -> id in watched && kotlin.math.abs(p) >= WATCH_MIN_PLACES }
        .filter { (id, p) ->
            val sent = alreadySent["$id:${if (p > 0) "up" else "down"}"] ?: return@filter true
            ChronoUnit.DAYS.between(sent, today) >= WATCH_REPEAT_DAYS
        }
        .map { (id, p) -> WatchMove(id, p) }
        .sortedWith(compareBy({ -kotlin.math.abs(it.places) }, { it.id }))
}

/** "Garchomp up 4 places, Rillaboom down 3 and 1 more": up to [WATCH_MAX_NAMES] names. */
fun watchText(moves: List<WatchMove>, nameOf: (String) -> String): String {
    val shown = moves.take(WATCH_MAX_NAMES)
    val parts = shown.mapIndexed { i, m ->
        val way = if (m.places > 0) "up" else "down"
        "${nameOf(m.id)} $way ${kotlin.math.abs(m.places)}" + if (i == 0) " places" else ""
    }
    val more = moves.size - shown.size
    return parts.joinToString(", ") + if (more > 0) " and $more more" else ""
}

/** ISO week text such as "2026-W52", the key of the once-a-week summary. */
fun isoWeek(now: ZonedDateTime): String =
    "%d-W%02d".format(now.get(IsoFields.WEEK_BASED_YEAR), now.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

/**
 * The weekly summary is due from Monday 09:00 local, once per ISO week. [lastSentWeek] null (first run after enabling): not due,
 * the caller records the current week so the first summary comes the next week.
 */
fun weeklyDue(now: ZonedDateTime, lastSentWeek: String?): Boolean {
    if (lastSentWeek == null) return false
    if (now.dayOfWeek == DayOfWeek.MONDAY && now.hour < WEEKLY_HOUR) return false
    return isoWeek(now) > lastSentWeek
}

/** "Rising: A, B, C. Falling: D." from live mover rows (top [perKind] each); null when neither list has a row. */
fun weeklySummary(rows: List<MoverRow>, nameOf: (String) -> String, perKind: Int = 3): String? {
    fun names(kind: Mover) = rows.filter { it.kind == kind }.take(perKind).map { nameOf(it.mon.id) }
    val parts = listOf("Rising" to names(Mover.RISING), "Falling" to names(Mover.FALLING)).filter { it.second.isNotEmpty() }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" ") { (label, n) -> "$label: ${n.joinToString(", ")}." }
}

/** Favourites plus every species on a saved team. */
fun watchedSet(favourites: Set<String>, teams: List<Team>): Set<String> =
    favourites + teams.flatMap { t -> t.slots.mapNotNull { it.speciesId } }
