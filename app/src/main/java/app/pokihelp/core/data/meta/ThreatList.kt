package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot

enum class ThreatSource(val label: String) { LADDER("Smogon ladder"), TOURNAMENTS("Tournament teams") }

const val DEFAULT_THREATS = 20
val THREAT_COUNTS = listOf(10, 20, 30)

/** The one threat-list setting (spec 7) Threats, Speed, Damage, the needs check, suggestions and Best 6 share. */
data class ThreatSettings(val count: Int = DEFAULT_THREATS, val source: ThreatSource = ThreatSource.LADDER)

/** [sets]: tournament sets by species id (empty on the ladder); [guessed]: ids whose set had guessed Stat Points. */
data class ThreatList(val ids: List<String>, val sets: Map<String, TeamSlot>, val guessed: Set<String>, val header: String)

/**
 * Ladder: usage ranks, as today. Tournaments (Doubles only; the team lists are Doubles): species by how many current-regulation
 * teams carry them, each with its set from the newest tournament top 8 that has one. A file that is missing falls back to the ladder,
 * and a missing ladder to the sample order. Regulation names match as written in all files ("Reg M-D").
 */
fun threatList(
    settings: ThreatSettings, doubles: Boolean, data: GameData, usage: UsageFile?, teamLists: TeamListFile?, tournaments: TournamentFile?,
    sampleIds: () -> List<String>,
): ThreatList {
    val n = settings.count.takeIf { it in THREAT_COUNTS } ?: DEFAULT_THREATS
    val lists = teamLists?.takeIf { doubles && settings.source == ThreatSource.TOURNAMENTS && it.regulation == data.regulation }
    if (lists != null) {
        val count = IntArray(lists.species.size)
        lists.teams.forEach { row -> row.take(6).forEach { count[it]++ } }
        val ids = lists.species.indices.sortedWith(compareBy({ -count[it] }, { lists.species[it] })).map { lists.species[it] }
            .filter { it in data.speciesById }.take(n)
        val wanted = ids.toHashSet()
        val sets = HashMap<String, TeamSlot>()
        val guessed = HashSet<String>()
        tournaments?.tournaments.orEmpty().filter { it.regulation == data.regulation }.forEach { t -> t.teams.forEach { team -> team.slots.forEach { s ->
            val id = s.speciesId ?: return@forEach
            if (id in wanted && id !in sets) { sets[id] = s; if (team.spGuessed) guessed += id }
        } } }
        return ThreatList(ids, sets, guessed, "Top $n in tournament teams, ${lists.from} to ${lists.to} (${lists.events} events)")
    }
    val format = usage?.takeIf { it.label != SAMPLE_LABEL }?.let { if (doubles) it.doubles else it.singles }
    if (format != null) {
        val ids = format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).map { it.id }.filter { it in data.speciesById }.distinct().take(n)
        return ThreatList(ids, emptyMap(), emptySet(), "Top $n on the Smogon ladder, ${format.month}")
    }
    return ThreatList(runCatching(sampleIds).getOrDefault(emptyList()).take(n), emptyMap(), emptySet(), "Top $n from sample teams")
}
