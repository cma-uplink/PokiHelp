package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot

/**
 * Which of the three teams Best 6 and Build around show a team is: [STRONGEST] scores highest, [SAFEST] has the smallest worst matchup,
 * [DIFFERENT] plays the least used Pokémon.
 */
enum class BestKind(val label: String) { STRONGEST("Strongest"), SAFEST("Safest"), DIFFERENT("Different") }

/** Score points Safest may lie under Strongest. */
const val SAFEST_WITHIN = 4.0
/** Score points Different may lie under Strongest. */
const val DIFFERENT_WITHIN = 6.0
/** Any two of the three share at most this many Pokémon, so each is a team of its own and not one core with a swapped slot. */
const val BEST_KINDS_SHARED = 3

/** [slots]' worst top foe with who beats it, or null when the team answers every top foe. */
internal fun worstOf(brain: DefaultTeamBrain, slots: List<TeamSlot>): FoeMatchup? = worstMatchups(brain, slots).firstOrNull()?.takeIf { it.trouble > 1e-9 }

/** The Pokémon [a] and [b] both hold. */
internal fun sharedMembers(a: BestTeam, b: BestTeam): Int = a.slots.count { x -> b.slots.any { it.speciesId == x.speciesId } }

/** The mean usage place of [slots]' Pokémon (1 = most used); one with no place counts as just past the last. */
internal fun meanUsagePlace(brain: DefaultTeamBrain, slots: List<TeamSlot>): Double {
    val past = brain.threatSource.usageTop.size + 1
    return slots.mapNotNull { it.speciesId }.map { brain.usageRank(it) ?: past }.average()
}

/**
 * [strongest], then Safest and Different from [others] (finalists scored in full, each keeping the team rules), each with its [BestKind]
 * and worst matchup. Safest: the smallest worst matchup within [SAFEST_WITHIN] points, only when it is smaller than Strongest's.
 * Different: the least used Pokémon within [DIFFERENT_WITHIN] points, only when they are less used than Strongest's. None scores above
 * Strongest and any two share at most [BEST_KINDS_SHARED] Pokémon; with no such team there are fewer than three.
 */
internal fun bestThree(brain: DefaultTeamBrain, strongest: BestTeam, others: List<BestTeam>, checkCancel: () -> Unit = {}): List<BestTeam> {
    fun kind(t: BestTeam, k: BestKind) = t.copy(kind = k, worst = worstOf(brain, t.slots))
    val out = arrayListOf(kind(strongest, BestKind.STRONGEST))
    val top = strongest.score.total
    fun open(within: Double) = others.filter { t -> t.score.total <= top + 1e-9 && t.score.total >= top - within && out.all { sharedMembers(it, t) <= BEST_KINDS_SHARED } }
    val worst = out[0].worst?.trouble ?: 0.0
    open(SAFEST_WITHIN).map { checkCancel(); it to (worstOf(brain, it.slots)?.trouble ?: 0.0) }
        .filter { it.second < worst - 1e-9 }.minWithOrNull(compareBy({ it.second }, { -it.first.score.total }))
        ?.let { out += kind(it.first, BestKind.SAFEST) }
    val place = meanUsagePlace(brain, strongest.slots)
    open(DIFFERENT_WITHIN).map { it to meanUsagePlace(brain, it.slots) }
        .filter { it.second > place + 1e-9 }.maxWithOrNull(compareBy({ it.second }, { it.first.score.total }))
        ?.let { out += kind(it.first, BestKind.DIFFERENT) }
    return out
}
