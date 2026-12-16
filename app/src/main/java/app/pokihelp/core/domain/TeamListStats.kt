package app.pokihelp.core.domain

import app.pokihelp.core.data.meta.TeamListFile

/** Shown wherever these numbers are: they only cover online tournaments. */
const val TEAM_LIST_SOURCE_NOTE =
    "Counted from teams that players made public at online tournaments on Limitless, so it shows what online players bring, not in-person events or the ladder."

/** Under this many teams, a usage number says "few teams" (team page spec, section 5). */
const val FEW_TEAMS = 10

/** A win rate is shown only with at least this many teams and this many matches: with fewer it is mostly luck. */
const val MIN_WIN_RATE_TEAMS = 20
const val MIN_WIN_RATE_MATCHES = 100

/** [teams]: teams holding [speciesId]; [share]: of the teams counted, 0..1. */
data class SpeciesShare(val speciesId: String, val teams: Int, val share: Double)

/** [teams] counted, each sharing at least [shared] Pokémon with the partial team (0 = every team), most used first. */
data class TeamUsage(val teams: Int, val shared: Int, val species: List<SpeciesShare>) {
    val fewTeams: Boolean get() = teams < FEW_TEAMS
}

/**
 * Summed records of the [teams] that hold a Pokémon. [rate] counts a tie as half a win; null under [MIN_WIN_RATE_TEAMS] teams
 * or [MIN_WIN_RATE_MATCHES] matches. [baseline] is the same number for all teams together, and it is not 50%: show a rate as
 * above or below it.
 */
data class WinRate(val wins: Int, val losses: Int, val ties: Int, val teams: Int, val baseline: Double? = null) {
    val matches: Int get() = wins + losses + ties
    val rate: Double? get() = if (teams < MIN_WIN_RATE_TEAMS || matches < MIN_WIN_RATE_MATCHES) null else (wins + ties / 2.0) / matches
}

/** Every Pokémon at once: [usage] on all teams, and [winRates] by species id. */
data class TeamListStats(val usage: TeamUsage, val winRates: Map<String, WinRate>)

private class ListedTeam(val six: Set<String>, val wins: Int, val losses: Int, val ties: Int)

/** Doubles only: the file holds Doubles tournaments, and a [regulation] that is not the file's gives no teams. */
private fun teams(file: TeamListFile?, regulation: String): List<ListedTeam> =
    if (file == null || file.regulation != regulation) emptyList()
    else file.teams.map { r -> ListedTeam(r.take(6).mapTo(HashSet()) { file.species[it] }, r[6], r[7], r[8]) }

/**
 * How often each Pokémon is on tournament teams of [regulation]. Singles is not covered: there are no Singles team lists,
 * so pass a Doubles regulation only. With a [partial] team, only teams sharing at least [shared] of its Pokémon count
 * (default: all of them), and the partial team's own Pokémon are left out of the list. While fewer than [FEW_TEAMS] teams
 * match, [shared] drops by one, down to 1; [TeamUsage.shared] says which number was used and [TeamUsage.fewTeams] whether
 * the result still rests on few teams.
 */
fun teamUsage(file: TeamListFile?, regulation: String, partial: Collection<String> = emptyList(), shared: Int = partial.toSet().size): TeamUsage {
    val all = teams(file, regulation)
    val mine = partial.toSet()
    var n = shared.coerceIn(0, mine.size)
    fun matching(n: Int) = all.filter { t -> t.six.count { it in mine } >= n }
    var picked = matching(n)
    while (picked.size < FEW_TEAMS && n > 1) picked = matching(--n)
    return usageOf(picked, n, mine)
}

private fun usageOf(picked: List<ListedTeam>, shared: Int, mine: Set<String> = emptySet()): TeamUsage {
    val counts = picked.flatMap { it.six }.filter { it !in mine }.groupingBy { it }.eachCount()
    val species = counts.map { (id, c) -> SpeciesShare(id, c, c.toDouble() / picked.size) }.sortedWith(compareBy({ -it.teams }, { it.speciesId }))
    return TeamUsage(picked.size, shared, species)
}

/**
 * Usage and win rate of every Pokémon on tournament teams of [regulation], in one pass: for a list, work it out once per file
 * and keep it. Singles is not covered: pass a Doubles regulation only.
 */
fun teamListStats(file: TeamListFile?, regulation: String): TeamListStats {
    val all = teams(file, regulation)
    val matches = all.sumOf { it.wins + it.losses + it.ties }
    val baseline = if (matches == 0) null else all.sumOf { it.wins + it.ties / 2.0 } / matches
    val winRates = all.flatMap { t -> t.six.map { it to t } }.groupBy({ it.first }, { it.second })
        .mapValues { (_, t) -> WinRate(t.sumOf { it.wins }, t.sumOf { it.losses }, t.sumOf { it.ties }, t.size, baseline) }
    return TeamListStats(usageOf(all, 0), winRates)
}

/** Win rate of one Pokémon; no teams when nobody holds it. This reads the whole file: for a list use [teamListStats]. */
fun winRate(file: TeamListFile?, regulation: String, speciesId: String): WinRate =
    teamListStats(file, regulation).winRates[speciesId] ?: WinRate(0, 0, 0, 0)
