package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.tournamentRange

/**
 * What top-8 teams ran on one Pokémon: its own list, never mixed with ladder or Smogon numbers. [label] is the file's own
 * ("Limitless", or "Sample"). [events] counts the events with it in a top-8 team, [sets] the teams, [from] and [to] the
 * earliest and latest of those events (yyyy-MM-dd). [moves]: each move id with the number of sets that run it, most first.
 */
data class TournamentSets(val label: String, val events: Int, val sets: Int, val from: String, val to: String, val moves: List<Pair<String, Int>>)

/** [speciesId]'s sets in [file]; null in Singles (tournaments are Doubles only), with no file, or with no set. */
fun tournamentSets(speciesId: String, file: TournamentFile?, doubles: Boolean, data: GameData): TournamentSets? {
    if (!doubles || file == null) return null
    val hits = file.tournaments.mapNotNull { t -> t.teams.flatMap { it.slots }.filter { it.speciesId == speciesId }.takeIf { it.isNotEmpty() }?.let { t.date to it } }
    if (hits.isEmpty()) return null
    val dates = hits.map { it.first.take(10) }.sorted()
    val slots = hits.flatMap { it.second }
    val moves = slots.flatMap { s -> s.moves.filterNotNull().distinct() }.groupingBy { it }.eachCount().toList()
        .sortedWith(compareBy({ -it.second }, { data.movesById[it.first]?.name ?: it.first }))
    return TournamentSets(file.label, hits.size, slots.size, dates.first(), dates.last(), moves)
}

/** "Top 8 at 12 Limitless events (2–18 Dec)". */
fun tournamentHeadline(t: TournamentSets): String = "Top 8 at ${t.events} ${t.label} events (${tournamentRange(listOf(t.from, t.to))})"

/** "Trick Room 17/17, Psychic 13/17, …": the first [max] moves, with "…" only when more exist. */
fun tournamentMoveLine(t: TournamentSets, data: GameData, max: Int = 4): String =
    t.moves.take(max).joinToString(", ") { (id, n) -> "${data.movesById[id]?.name ?: id} $n/${t.sets}" } + if (t.moves.size > max) ", …" else ""
