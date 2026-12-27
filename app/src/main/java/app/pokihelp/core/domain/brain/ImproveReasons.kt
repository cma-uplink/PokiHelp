package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.inWords

/**
 * What one change does in real matchups (owner 2026-12-26: "reasons only from real matchups"): the top threats the changed slot now
 * beats in the duel calc and the ones it no longer beats, each with the calc fact behind it ("Beats Sneasler: OHKO with Psychic, its
 * Dire Claw needs 3 hits"). A threat's moves are the moves of its live top set (its 4 most used). [fixesTop]: it gives the team an
 * answer to a top-[TOP_FIX] threat it had fewer than 2 answers to. [gainLines] and [costLines] are each line, strongest first.
 */
class MatchupFacts(val gainLines: List<String>, val costLines: List<String>, val fixesTop: Boolean) {
    val hasFact: Boolean get() = gainLines.isNotEmpty()

    /** "Beats their Sneasler: …\nLoses: their Urshifu (…)": [extra] notes (a Mega trade, a job kept), up to two gains, always one cost. */
    fun reason(extra: List<String> = emptyList()): String =
        (extra + gainLines.take(MAX_GAIN_LINES) + (costLines.firstOrNull() ?: NO_COST)).joinToString("\n")
}

/** Threats whose new answer counts as fixing a real loss: the most used ten. */
const val TOP_FIX = 10
/** Gain lines on one change at most: the row stays three short lines. */
private const val MAX_GAIN_LINES = 2
/** The cost line when the change loses no duel the old set or Pokémon won. */
const val NO_COST = "Loses: no top-20 matchup"

/**
 * The duel flips of slot [slot] from [beforeTeam] to [afterTeam] against the brain's top threats, read under the team's own Trick
 * Room when it sets one. Gains where the team had fewer than 2 answers come first; [bench] lines (a Speed line, a hit survived) are
 * calc facts too and lead.
 */
fun matchupFacts(b: DefaultTeamBrain, beforeTeam: List<TeamSlot>, afterTeam: List<TeamSlot>, slot: Int, bench: List<String> = emptyList()): MatchupFacts {
    val th = b.threats
    val m1 = b.member(afterTeam[slot]) ?: return MatchupFacts(bench, emptyList(), false)
    val m0 = b.member(beforeTeam[slot])
    val ms0 = b.membersOf(beforeTeam)
    val ms1 = b.membersOf(afterTeam)
    val c0 = m0?.cellsOn(ms0, ms0.any { Role.TRICK_ROOM in it.roles }, b.doubles)
    val c1 = m1.cellsOn(ms1, ms1.any { Role.TRICK_ROOM in it.roles }, b.doubles)
    val a0 = b.scorer.answers(ms0)
    val a1 = b.scorer.answers(ms1)
    val won = th.indices.filter { c1.getOrElse(it) { 0.0 } >= 1.0 && (c0?.getOrElse(it) { 0.0 } ?: 0.0) < 1.0 }
    val lost = th.indices.filter { (c0?.getOrElse(it) { 0.0 } ?: 0.0) >= 1.0 && c1.getOrElse(it) { 0.0 } < 1.0 }
    val gains = won.sortedWith(compareBy({ if (a0[it] < 2.0) 0 else 1 }, { it })).mapNotNull { beatsLine(b, m1, th[it]) }
    val costs = lost.sortedWith(compareBy({ if (a1[it] < 2.0) 0 else 1 }, { it })).mapNotNull { k -> m0?.let { lostLine(b, it, th[k]) } }
    val fixesTop = won.any { it < TOP_FIX && a0[it] < 2.0 && a1[it] > a0[it] }
    return MatchupFacts(bench + gains, costs, fixesTop)
}

/** "Beats Sneasler: OHKO with Psychic, its Dire Claw needs 3 hits"; "…, moves first" when both need the same hits; null without a KO. */
private fun beatsLine(b: DefaultTeamBrain, m: Member, th: Member): String? {
    val mine = bestDuelHit(b.data, m, th, b.doubles) ?: return null
    val uses = mine.uses ?: return null
    val theirs = bestDuelHit(b.data, th, m, b.doubles)
    val move = b.data.movesById[mine.moveId]?.name ?: mine.moveId
    // Their move is named only when players run it ([liveMove]); else only how many hits it takes.
    val theirMove = theirs?.moveId?.takeIf { liveMove(b, th, it) }?.let { "its ${b.data.movesById[it]?.name ?: it}" } ?: "it"
    val tail = when {
        theirs?.uses == null -> "it can't KO back"
        theirs.uses == uses -> "${koWord(uses)} each, you move first"
        else -> "$theirMove needs ${theirs.uses} hits"
    }
    return "Beats their ${th.name}: ${koWord(uses)} with $move, $tail"
}

/** "Loses: their Urshifu (was a 2HKO with Moonblast)": a duel the old slot won. */
private fun lostLine(b: DefaultTeamBrain, old: Member, th: Member): String? {
    val hit = bestDuelHit(b.data, old, th, b.doubles)?.takeIf { it.uses != null } ?: return "Loses: their ${th.name}"
    val ko = koWord(hit.uses)
    return "Loses: their ${th.name} (was ${if (ko.startsWith("O")) "an" else "a"} $ko with ${b.data.movesById[hit.moveId]?.name ?: hit.moveId})"
}

/**
 * A move counts as a threat's only when players run it: among its 4 most used moves and on at least this share of its live sets
 * (owner 2026-12-26: Farigiraf's Thunderbolt, on 29% of sets and 5th, does not make it an Electric attacker).
 */
const val LIVE_MOVE_SHARE = 0.4

/** True when [th]'s players run [moveId]: in its live top 4 at [LIVE_MOVE_SHARE] or more (any move of its set without usage data). */
internal fun liveMove(b: DefaultTeamBrain, th: Member, moveId: String): Boolean {
    val usage = b.builds.usageOf(th.slot) ?: return moveId in th.moveIds
    return usage.moves.sortedByDescending { it.second }.take(4).any { it.first.id == moveId && it.second >= LIVE_MOVE_SHARE }
}

/** True when [th] runs a [type] attack players use ([liveMove]). */
internal fun usesLive(b: DefaultTeamBrain, th: Member, type: String): Boolean = th.damaging.any { it.type == type && liveMove(b, th, it.id) }

/**
 * A weak-spot line in battle terms: "Sneasler and Glimmora hit 3 of your 6 with super-effective Poison", naming only threats that run
 * such a move on [LIVE_MOVE_SHARE] of their sets; "3 of your 6 weak to Poison" when none does. Null for any other line.
 */
fun battleWeakLine(brain: TeamBrain, team: List<TeamSlot>, r: Reason): String? {
    if (!r.key.startsWith("weak:")) return null
    val type = r.key.split(':').getOrNull(1) ?: return null
    val b = brain as? DefaultTeamBrain ?: return null
    val ms = b.membersOf(team)
    val weak = ms.count { it.takesFrom(type) > 1.0 }
    val by = b.scorer.carriersOf(type).filter { usesLive(b, it, type) }.take(2).map { it.name }
    return if (by.isEmpty()) "$weak of your ${ms.size} weak to $type"
    else "${inWords(by)} ${if (by.size == 1) "hits" else "hit"} $weak of your ${ms.size} with super-effective $type"
}
