package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.threatOf

/** A member's duel with one foe. [slot] is its place in the team. [mineHp], [theirsHp]: see [Judged]. */
data class Duelist(
    val slot: Int, val species: Species, val mine: Hit?, val mineHp: Int, val theirs: Hit?, val theirsHp: Int, val order: Order, val matchup: Matchup,
)

/** One foe: [foe] is its [Foe.key], for the Damage pair; [answers] how many of the team beat it; [best] the one that does best against it. */
data class ThreatRow(val foe: String, val species: Species, val answers: Int, val best: Duelist) {
    val level: ThreatLevel get() = when (answers) { 0 -> ThreatLevel.DANGER; 1 -> ThreatLevel.WATCH; else -> ThreatLevel.HANDLED }
}

/** The [foes] with no answer first, then those with one, each group in the foes' own order. Empty without a team ([hasTeam] false) or a known foe. */
data class ThreatsPart(val foes: Foes, val hasTeam: Boolean, val rows: List<ThreatRow>) {
    val unanswered: Int get() = rows.count { it.level == ThreatLevel.DANGER }
}

/** Best first: a win, then the fewest turns to the KO, then the longest time to fall, then the most damage. */
private val BEST_DUEL: Comparator<Judged> = compareBy(
    { it.bout.matchup }, { it.bout.mine?.turns ?: Int.MAX_VALUE }, { -(it.bout.theirs?.turns ?: Int.MAX_VALUE) }, { -(it.mine?.damage?.maxPercent ?: 0.0) },
)

fun threatsPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit): ThreatsPart {
    val data = input.data
    val team = input.slots.mapIndexedNotNull { i, slot -> threatOf(data, slot)?.let { Member(i, battleSpecies(data, slot)!!, slot, it) } }
    if (team.isEmpty()) return ThreatsPart(input.foes, false, emptyList())
    return ThreatsPart(input.foes, true, cache.foes(input).map { foe ->
        val duels = team.map { m ->
            checkCancel()
            m to cache.pair(m.build, foe.slot, input.doubles) { judge(data, m.threat, foe.threat, broughtField(data, m.threat.side, foe.threat.side, input.doubles)) }
        }
        val (m, best) = duels.minWith { x, y -> BEST_DUEL.compare(x.second, y.second) }
        ThreatRow(foe.key, foe.species, duels.count { it.second.bout.matchup == Matchup.WINS }, duelist(m.slot, m.species, best))
    }.sortedBy { it.level })
}

private class Member(val slot: Int, val species: Species, val build: TeamSlot, val threat: Threat)

fun duelist(slot: Int, species: Species, j: Judged) =
    Duelist(slot, species, j.mine, j.mineHp, j.theirs, j.theirsHp, j.bout.order, j.bout.matchup)

/** "No answer", "One answer" or "Handled, 3 answers". */
fun threatLabel(r: ThreatRow): String = if (r.level == ThreatLevel.HANDLED) "Handled, ${r.answers} answers" else r.level.label

/** "3 of 20 have no answer". */
fun threatHeadline(part: ThreatsPart): String = when (val n = part.unanswered) {
    0 -> "You have an answer to all ${part.rows.size}"
    1 -> "1 of ${part.rows.size} has no answer"
    else -> "$n of ${part.rows.size} have no answer"
}
