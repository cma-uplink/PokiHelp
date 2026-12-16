package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.TeamListFile
import app.pokihelp.core.domain.TeamListStats
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.teamListStats
import app.pokihelp.core.domain.teamUsage
import app.pokihelp.feature.meta.dateText
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** An order counted from tournament teams: its [numbers], a sentence on what they rest on, and whether that is [few] teams. */
data class TournamentOrder(val numbers: Map<String, PickNumber>, val basis: String, val few: Boolean = false)

private fun count(n: Int, one: String, many: String) = NumberFormat.getIntegerInstance(Locale.US).format(n) + " " + if (n == 1) one else many
private fun teamCount(n: Int) = count(n, "team", "teams")

/** How often each Pokémon stands beside [partial]'s on tournament teams; null without any Pokémon to stand beside. */
fun withTheseOrder(file: TeamListFile, regulation: String, partial: Collection<String>): TournamentOrder? {
    val mine = partial.toSet()
    if (mine.isEmpty()) return null
    val u = teamUsage(file, regulation, mine)
    val whose = when {
        mine.size == 1 -> "your Pokémon"
        u.shared == mine.size -> if (mine.size == 2) "both of your Pokémon" else "all ${mine.size} of your Pokémon"
        else -> "at least ${u.shared} of your ${mine.size} Pokémon"
    }
    return TournamentOrder(
        u.species.associate { it.speciesId to PickNumber(percent(it.share), Reason("teams", "${it.teams} of ${teamCount(u.teams)}")) },
        if (u.teams == 0) "No tournament team has any of your Pokémon." else "Counted from ${teamCount(u.teams)} with $whose.", u.fewTeams,
    )
}

private class Rates(val file: TeamListFile, val order: TournamentOrder)
@Volatile private var lastRates: Rates? = null

/** [winRateOrder] of [file], worked out once per file: it reads every team. */
fun winRateOrder(file: TeamListFile): TournamentOrder =
    lastRates?.takeIf { it.file === file }?.order ?: winRateOrder(teamListStats(file, file.regulation)).also { lastRates = Rates(file, it) }

/** Win rates against the average of all these teams (under 50%: some matches count as a loss for both). Pokémon with too few teams or matches have no number. */
fun winRateOrder(stats: TeamListStats): TournamentOrder {
    val rated = stats.winRates.entries.mapNotNull { (id, w) -> w.rate?.let { Triple(id, it, w) } }.sortedWith(compareBy({ -it.second }, { it.first }))
    val average = stats.winRates.values.firstNotNullOfOrNull { it.baseline }
    return TournamentOrder(
        rated.associate { (id, rate, w) ->
            val against = average?.let { averageText(rate, it) + ", " }.orEmpty()
            id to PickNumber(percent(rate), Reason("rate", "$against${teamCount(w.teams)}, ${count(w.matches, "match", "matches")}"))
        },
        "Counted from ${teamCount(stats.usage.teams)}." + average?.let { " They win ${percent(it)} on average, because some matches count as a loss for both players." }.orEmpty(),
    )
}

/** "2.6 above average", in points, from the two percents as shown. */
internal fun averageText(rate: Double, average: Double): String {
    val tenths = (rate * 1000).roundToInt() - (average * 1000).roundToInt()
    return if (tenths == 0) "Average" else String.format(Locale.ROOT, "%.1f %s average", kotlin.math.abs(tenths) / 10.0, if (tenths > 0) "above" else "below")
}

/** "Limitless, 20 Nov 2026 to 14 Dec 2026". */
fun tournamentSource(file: TeamListFile): String = "${file.label}, ${dateText(file.from)} to ${dateText(file.to)}"
