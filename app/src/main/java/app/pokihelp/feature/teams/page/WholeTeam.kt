package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName

/*
 * A pick judged by the team it leaves behind (owner 2027-01-01): which attacking types somebody is weak to and nobody can switch into, what
 * the pick closes and opens there, and who would fill the last place best beside it.
 */

/** The types (by index) somebody in [ms] is weak to and nobody resists or is immune to: no safe switch. */
internal fun bareTypes(ms: List<Member>): List<Int> = ALL_TYPES.indices.filter { t -> ms.any { it.takes[t] > 1.0 } && ms.none { it.takes[t] < 1.0 } }

/** What the [bareTypes] cost: one weak member is a risk, the second and third make it a plan for the foe. A 4× weakness counts twice. */
internal fun bareCost(ms: List<Member>): Double = bareTypes(ms).sumOf { t -> bareCost(ms.sumOf { m -> if (m.takes[t] >= 4.0) 2L else if (m.takes[t] > 1.0) 1L else 0L }.toInt()) }

internal fun bareCost(weak: Int): Double = if (weak <= 0) 0.0 else 3.0 * weak - 2

/** What [m] changes for [others]' open weaknesses, in points; it weighs more with every place filled, as a later pick can still cover one. */
internal fun bareGain(m: Member, others: List<Member>): Double =
    if (others.isEmpty()) 0.0 else (bareCost(others) - bareCost(others + m)) * others.size / (TEAM_SIZE - 1)

/** The weaknesses of [others] only [m] can take. */
internal fun newlyTaken(m: Member, others: List<Member>): List<String> = bareTypes(others).filter { m.takes[it] < 1.0 }.map { ALL_TYPES[it] }

/** "Electric: 2 weak, nobody takes it": the worst type [m] makes two or more weak to with nobody to switch in; null for none. */
internal fun bareWarning(m: Member, others: List<Member>): Reason? {
    val all = others + m
    return bareTypes(all).filter { m.takes[it] > 1.0 }.map { t -> t to all.count { it.takes[t] > 1.0 } }.filter { it.second >= 2 }.maxByOrNull { it.second }
        ?.let { (t, n) -> Reason("bare:${ALL_TYPES[t]}", "${ALL_TYPES[t]}: $n weak, nobody takes it", -bareCost(n), Tone.WARN) }
}

/** What [m] takes and hits that the others don't, in one line: "Takes Water and Electric, hits Dragon". Null when it does neither. */
internal fun fillsLine(m: Member, others: List<Member>): String? {
    val takes = newlyTaken(m, others)
    val hits = newlyHit(m, others)
    return listOfNotNull(takes.takeIf { it.isNotEmpty() }?.let { "takes ${nameList(it, 3)}" }, hits.takeIf { it.isNotEmpty() }?.let { "hits ${nameList(it, 3)}" })
        .takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar(Char::uppercase)
}

/** The types only [m] hits super effectively; none while the others have no attack at all. */
internal fun newlyHit(m: Member, others: List<Member>): List<String> {
    val attackers = others.filter { it.offense.isNotEmpty() }
    if (attackers.isEmpty() || m.offense.isEmpty()) return emptyList()
    return ALL_TYPES.indices.filter { t -> m.offense[t] > 1.0 && attackers.none { it.offense[t] > 1.0 } }.map { ALL_TYPES[it] }
}

/** Who fills the last place best beside a pick, and what it adds to the two of them: "takes Rock, hits Water". */
data class PickPartner(val id: String, val name: String, val adds: String) {
    val line: String get() = "Best with $name: $adds"
}

/** How many rows, from the top, say who goes best with them, and how many of the best picks are tried beside each. */
internal const val PARTNERED = 20
internal const val PARTNER_POOL = 80

/**
 * The best partner for [pick] out of [pool]: its own worth ([FitRow.rank]) with the types it takes and hits read again beside the pick, so one
 * that only repeats the pick falls back. Null when none adds anything there. Two Megas are never paired: only one can evolve in a battle.
 */
internal fun partnerFor(pick: FitRow, pool: List<FitRow>, others: List<Member>, data: GameData, coverageMax: Double): PickPartner? {
    val m = pick.member ?: return null
    val team = others + m
    fun fills(p: Member, beside: List<Member>) = bareGain(p, beside) + gapHits(p, beside, data, coverageMax).points - sharedWeakCost(p, beside)
    return pool.asSequence().filter { it.member != null && it.species.num != pick.species.num && !(it.mega && (pick.mega || others.any { o -> o.isMega })) }
        .mapNotNull { p -> fillsLine(p.member!!, team)?.let { line -> Triple(p, line, p.rank - fills(p.member, others) + fills(p.member, team)) } }
        .maxWithOrNull(compareBy({ it.third }, { it.first.species.id }))
        ?.takeIf { it.third > 0 }?.let { (p, line, _) -> PickPartner(p.species.id, displayName(p.species), line.replaceFirstChar(Char::lowercase)) }
}
