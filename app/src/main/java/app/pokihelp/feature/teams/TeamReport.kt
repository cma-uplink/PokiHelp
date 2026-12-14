package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier

/** Against a Pokémon of single type [type]: the team's best multiplier and how many members hit it super-effectively (spec 8). */
data class OffenseCoverage(val type: String, val best: Double, val superEffective: Int) {
    /** Nothing on the team hits this type super-effectively. */
    val gap: Boolean get() = best <= 1.0
    /** Every damaging move the team has is resisted (or does nothing). */
    val resistsAll: Boolean get() = best < 1.0
}

/**
 * Power 0 in champions.json, but the damage is typed: power from weight, Speed or HP (Showdown basePowerCallback). Fixed-damage
 * moves (Seismic Toss, Night Shade, Super Fang...) and OHKO moves ignore type matchups, so they stay out of coverage.
 */
private val VARIABLE_POWER = setOf(
    "lowkick", "grassknot", "heavyslam", "heatcrash", "gyroball", "electroball", "flail", "reversal", "crushgrip", "hardpress",
)

/**
 * Coverage by single defending type (spec ruling 18). Any damaging move counts, supported in the calc or not, [VARIABLE_POWER]
 * included; move type only (Weather Ball counts as Normal). Empty when no member has a damaging move. Gaps first, worst first;
 * the rest keep type order.
 */
fun teamOffense(data: GameData, slots: List<TeamSlot>): List<OffenseCoverage> {
    val members = slots.filter { it.speciesId in data.speciesById }.map { s ->
        s.moves.mapNotNull { id -> id?.let(data.movesById::get) }.filter { it.category != "Status" && (it.power > 0 || it.id in VARIABLE_POWER) }
    }.filter { it.isNotEmpty() }
    if (members.isEmpty()) return emptyList()
    return ALL_TYPES.map { t ->
        val per = members.map { moves -> moves.maxOf { multiplier(data.typeChart, it.type, listOf(t)) } }
        OffenseCoverage(t, per.max(), per.count { it > 1.0 })
    }.sortedWith(compareBy({ !it.gap }, { if (it.gap) it.best else 0.0 }))
}

enum class ThreatLevel(val label: String) { DANGER("No answer"), WATCH("One answer"), HANDLED("Handled") }

/** A meta threat and how many members beat it in the counter finder. */
data class ThreatSummary(val species: Species, val answers: Int, val level: ThreatLevel)

const val MAX_META_THREATS = 6

/** The top [MAX_META_THREATS] known threats run through [findCounters]; empty for an empty team. [checkCancel] runs per threat and member. */
fun threatSummaries(data: GameData, slots: List<TeamSlot>, threatIds: List<String>, doubles: Boolean, checkCancel: () -> Unit = {}): List<ThreatSummary> {
    if (slots.none { it.speciesId in data.speciesById }) return emptyList()
    return threatIds.mapNotNull(data.speciesById::get).take(MAX_META_THREATS).map { t ->
        checkCancel()
        val n = findCounters(data, slots, t, doubles, checkCancel).count { it.matchup == Matchup.WINS }
        ThreatSummary(t, n, when (n) { 0 -> ThreatLevel.DANGER; 1 -> ThreatLevel.WATCH; else -> ThreatLevel.HANDLED })
    }
}

/** "No answer", "One answer" or "Handled, 3 answers". */
fun threatLabel(s: ThreatSummary): String = if (s.level == ThreatLevel.HANDLED) "Handled, ${s.answers} answers" else s.level.label
