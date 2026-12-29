package app.pokihelp.feature.ranked

import app.pokihelp.core.data.pro.MatchRecord
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** A win-rate goal counts only from this many decided matches. */
const val WIN_RATE_MIN_MATCHES = 20
const val SEASON_NAME_MAX = 40
const val RANK_TEXT_MAX = 30
val SEASON_YEARS = 2000..2100
const val END_BEFORE_START = "End date must be after the start."

private fun n(v: Int) = String.format(Locale.US, "%,d", v)
private fun plural(v: Int, one: String, many: String = one + "s") = "${n(v)} ${if (v == 1) one else many}"

/** The season's matches: started from its first day 00:00 to the day after its last, local time. */
fun seasonMatches(season: Season, matches: List<MatchRecord>, zone: ZoneId): List<MatchRecord> {
    val from = season.startDate.atStartOfDay(zone).toInstant().toEpochMilli()
    val to = season.endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return matches.filter { it.at in from until to }
}

/** The season running on [today], or null. If some overlap: one with goals, ratings or its reminder on before an empty one, then the latest start. */
fun currentSeason(seasons: List<Season>, today: LocalDate): Season? =
    seasons.filter { !today.isBefore(it.startDate) && !today.isAfter(it.endDate) }.maxWithOrNull(compareBy<Season> { it.goals.isNotEmpty() || it.ratings.isNotEmpty() || it.reminder }.thenBy { it.startDate }.thenBy { it.id })

/** The newest rating: logged by hand or saved with a match in the season. */
fun latestRating(season: Season, inSeason: List<MatchRecord>): Int? =
    (season.ratings.map { it.at to it.value } + inSeason.mapNotNull { m -> m.rating?.let { m.at to it } }).maxByOrNull { it.first }?.second

/** A label that is one whole number and nothing else, but for "Top", "Rank" or "#" before it: "Top 5,000", "#500". */
private val RANK_LABEL = Regex("""(?:(?:top|rank)\s*)?(?:#\s*)?(\d{1,3}(?:,\d{3})+|\d+)""", RegexOption.IGNORE_CASE)

/** The rank a goal asks for: its number, or the number typed as its text by an older version ("Top 5,000"); null for words ("Master Ball 3", "Top 5k"). */
fun rankTarget(goal: Goal): Int? = if (goal.target > 0) goal.target
    else RANK_LABEL.matchEntire(goal.label.trim())?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()?.takeIf { it > 0 }

/** The newest place logged. */
fun latestRank(season: Season): Int? = season.ranks.maxByOrNull { it.at }?.value

/** How far the rank came from the first one logged to [target]; a lower number is better. */
fun rankFraction(ranks: List<RatingPoint>, target: Int): Float {
    val first = ranks.minByOrNull { it.at }?.value ?: return 0f
    val now = ranks.maxBy { it.at }.value
    return if (now <= target) 1f else if (first <= target) 0f else ((first - now).toFloat() / (first - target)).coerceIn(0f, 1f)
}

/** The goals in the page's order: rating, rank, wins, matches, win rate. */
fun goalsInOrder(goals: List<Goal>): List<Goal> = goals.sortedBy { it.kind.ordinal }

/** The kinds a new goal can have: one goal of each. */
fun freeGoalKinds(goals: List<Goal>): List<GoalKind> = GoalKind.entries.filter { k -> goals.none { it.kind == k } }

fun allGoalsReached(season: Season, inSeason: List<MatchRecord>): Boolean =
    season.goals.isNotEmpty() && season.goals.all { goalProgress(it, season, inSeason).done }

/** The numbers a goal of [kind] can be. */
fun goalRange(kind: GoalKind): IntRange = when (kind) { GoalKind.WIN_RATE -> 1..100; GoalKind.RANK -> 1..999_999; else -> 1..99_999 }

/**
 * [text] is the whole goal in words, [fraction] fills its bar, and [toGo] is what is left ("12 wins to go"), null when done. [value]
 * ("1612") and [target] ("of 1700") stand at the end of the goal's row.
 */
data class GoalProgress(val text: String, val fraction: Float, val done: Boolean, val toGo: String?, val value: String = "", val target: String = "")

private const val NONE_YET = "–"

fun goalProgress(goal: Goal, season: Season, inSeason: List<MatchRecord>): GoalProgress {
    fun of(have: Int, target: Int) = if (target <= 0) 1f else (have.toFloat() / target).coerceIn(0f, 1f)
    return when (goal.kind) {
        GoalKind.RATING -> {
            val r = latestRating(season, inSeason)
            val done = r != null && r >= goal.target
            GoalProgress(
                "Rating ${r?.let(::n) ?: "not logged"} of ${n(goal.target)}", of(r ?: 0, goal.target), done,
                if (done) null else if (r == null) "rating ${n(goal.target)} to reach" else "${plural(goal.target - r, "point")} to go",
                "${r ?: NONE_YET}", "of ${goal.target}",
            )
        }
        GoalKind.RANK -> {
            val target = rankTarget(goal)
            if (target == null) GoalProgress("Rank ${goal.label}", if (goal.done) 1f else 0f, goal.done, if (goal.done) null else "reach ${goal.label}", "", goal.label)
            else {
                val now = latestRank(season)
                // One ticked by hand in an older version stays reached, whatever is logged since.
                val done = goal.done || now != null && now <= target
                GoalProgress(
                    "Rank ${now?.let(::n) ?: "not logged"} to ${n(target)}", if (done) 1f else rankFraction(season.ranks, target), done, if (done) null else "reach rank ${n(target)}",
                    now?.let(::n) ?: NONE_YET, "to ${n(target)}",
                )
            }
        }
        GoalKind.WINS -> {
            val w = winLoss(inSeason).wins
            GoalProgress("Wins ${n(w)} of ${n(goal.target)}", of(w, goal.target), w >= goal.target, if (w >= goal.target) null else "${plural(goal.target - w, "win")} to go", n(w), "of ${n(goal.target)}")
        }
        GoalKind.MATCHES -> {
            val m = inSeason.size
            GoalProgress("Matches ${n(m)} of ${n(goal.target)}", of(m, goal.target), m >= goal.target, if (m >= goal.target) null else "${plural(goal.target - m, "match", "matches")} to go", n(m), "of ${n(goal.target)}")
        }
        GoalKind.WIN_RATE -> {
            val wl = winLoss(inSeason)
            val played = wl.wins + wl.losses
            val pct = wl.rate?.let { it * 100 }
            val enough = played >= WIN_RATE_MIN_MATCHES
            // Compared unrounded: 59.57% is not 60%. Shown with one decimal, as Stats shows it.
            val done = enough && pct != null && pct >= goal.target
            GoalProgress(
                "Win rate ${wl.rate?.let(::percent1) ?: "none yet"} of ${goal.target}% (needs $WIN_RATE_MIN_MATCHES matches, ${n(played)} played)",
                if (goal.target <= 0) 1f else ((pct ?: 0.0) / goal.target).toFloat().coerceIn(0f, 1f), done,
                when {
                    done -> null
                    !enough -> "${plural(WIN_RATE_MIN_MATCHES - played, "match", "matches")} to go for a win rate"
                    else -> "win rate up to ${goal.target}%"
                },
                wl.rate?.let(::percent1) ?: NONE_YET, "of ${goal.target}%" + if (enough) "" else " · $played of $WIN_RATE_MIN_MATCHES matches",
            )
        }
    }
}

/** "12 days left", "1 day left", "Last day", "Starts in 3 days", "Ended 30 Nov". */
fun daysLeftText(season: Season, today: LocalDate): String {
    val toEnd = ChronoUnit.DAYS.between(today, season.endDate)
    val toStart = ChronoUnit.DAYS.between(today, season.startDate)
    return when {
        toStart > 1 -> "Starts in $toStart days"
        toStart == 1L -> "Starts tomorrow"
        toEnd < 0 -> "Ended ${dateText(season.endDate, today)}"
        toEnd == 0L -> "Last day"
        toEnd == 1L -> "1 day left"
        else -> "$toEnd days left"
    }
}

/** "30 Nov", or "30 Nov 2025" in another year. */
fun dateText(d: LocalDate, today: LocalDate): String =
    DateTimeFormatter.ofPattern(if (d.year == today.year) "d MMM" else "d MMM yyyy", Locale.ENGLISH).format(d)

/**
 * "Season Dec 2026": the whole calendar month it is named for, 1st to last day. The game's season dates aren't in the data, so
 * the month is the rule; starting on the day the screen was first opened would leave out that month's earlier matches.
 */
fun defaultSeason(today: LocalDate, id: String): Season = Season(
    id, "Season " + DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH).format(today), today.withDayOfMonth(1).toString(),
    today.with(TemporalAdjusters.lastDayOfMonth()).toString(),
)

/** Null when the dates are fine (a one-day season is fine). [SeasonStore] refuses to read any others. */
fun seasonDatesProblem(start: LocalDate, end: LocalDate): String? = when {
    start.year !in SEASON_YEARS || end.year !in SEASON_YEARS -> "Use years from ${SEASON_YEARS.first} to ${SEASON_YEARS.last}."
    end.isBefore(start) -> END_BEFORE_START
    else -> null
}

/** "Wins 12 of 30": the first goal not done yet, null when there is none. */
fun reminderGoal(season: Season, inSeason: List<MatchRecord>): String? = season.goals.map { goalProgress(it, season, inSeason) }.firstOrNull { !it.done }?.text

/** "4 days left in Season Dec 2026: 12 wins to go." — the first goal not done yet. */
fun reminderText(season: Season, inSeason: List<MatchRecord>, today: LocalDate): String {
    val left = ChronoUnit.DAYS.between(today, season.endDate)
    val head = when (left) {
        0L -> "Last day of ${season.name}"
        1L -> "1 day left in ${season.name}"
        else -> "$left days left in ${season.name}"
    }
    if (season.goals.isEmpty()) return "$head."
    val next = season.goals.firstNotNullOfOrNull { goalProgress(it, season, inSeason).toGo }
    return if (next == null) "$head: every goal done." else "$head: $next."
}

/** The season the weekly reminder is about: the current one, when its reminder is on. Past seasons are skipped. */
fun reminderSeason(seasons: List<Season>, today: LocalDate): Season? = currentSeason(seasons, today)?.takeIf { it.reminder }

/** The alarm stays set while any season with its reminder on has not ended. */
fun needsAlarm(seasons: List<Season>, today: LocalDate): Boolean = seasons.any { it.reminder && !it.endDate.isBefore(today) }

val REMINDER_DAY: DayOfWeek = DayOfWeek.SUNDAY
val REMINDER_TIME: LocalTime = LocalTime.of(18, 0)

/** The next Sunday 18:00 local time strictly after [now]; a DST jump keeps the wall clock (a gap moves it forward). */
fun nextReminderAt(now: Long, zone: ZoneId): Long {
    val t = Instant.ofEpochMilli(now).atZone(zone)
    var date = t.toLocalDate().with(TemporalAdjusters.nextOrSame(REMINDER_DAY))
    var at = ZonedDateTime.of(date, REMINDER_TIME, zone)
    if (!at.toInstant().isAfter(t.toInstant())) {
        date = date.plusWeeks(1)
        at = ZonedDateTime.of(date, REMINDER_TIME, zone)
    }
    return at.toInstant().toEpochMilli()
}
