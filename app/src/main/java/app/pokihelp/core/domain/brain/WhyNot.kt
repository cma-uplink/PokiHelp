package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot

/**
 * "Why not this one?": the best team with a Pokémon the user asked about. [slots] is that team and [replaced] the place it took, both null
 * when no team can hold it. [before] and [after] are full scores. [wins] and [loses]: up to two lines each, the matchups the change gains
 * and costs. [rule]: the first team rule it breaks, or what stops it ("Already on the team"), in plain words.
 */
data class WhyNot(
    val slots: List<TeamSlot>?, val replaced: Int?, val before: Double, val after: Double?,
    val wins: List<Reason>, val loses: List<Reason>, val rule: String?,
)

const val WHY_ON_TEAM = "Already on the team"
const val WHY_SECOND_MEGA = "Second Mega"
const val WHY_ALL_KEPT = "Every place is kept"

/** Lines a side shows at most. */
private const val WHY_LINES = 2
/** The places and sets that get a fitted set and the full score, best estimates first. */
private const val WHY_TRIES = 3

/**
 * The best team or slot result with [speciesId] (a base or Mega form) in it; [slot] null tries every unlocked slot, the empty ones when there
 * are any. The new member comes with its fitted set; the others stay as they are. A team that keeps the players' rules is preferred by
 * [RULE_MARGIN], as in the searches, and the rule it breaks (or that its usual set breaks) is named either way. CPU work, off the main thread.
 */
fun whyNot(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, speciesId: String, slot: Int?, locked: Set<Int>, checkCancel: () -> Unit = {},
): WhyNot {
    val data = brain.data
    val beforeScore = brain.score(slots, checkCancel)
    fun none(rule: String?) = WhyNot(null, null, beforeScore.total, null, emptyList(), emptyList(), rule)
    val target = anchorTarget(data, speciesId) ?: return none("Not in this format")
    val species = data.speciesById[target.speciesId]?.takeIf { s -> brain.roster.any { it.id == s.id } } ?: return none("Not in this format")
    if (slots.any { s -> s.speciesId?.let(data.speciesById::get)?.num == species.num }) return none(WHY_ON_TEAM)
    val free = slots.indices.filter { it !in locked }
    val open = if (slot != null) listOf(slot).filter { it in free } else free.filter { slots[it].speciesId == null }.ifEmpty { free }
    if (open.isEmpty()) return none(WHY_ALL_KEPT)

    val search = TeamSearch(brain)
    val team = brain.membersOf(slots)
    fun rest(i: Int) = slots.filterIndexed { j, s -> j != i && s.speciesId != null }

    /** The first rule [set] breaks in place [i]. */
    fun broken(i: Int, set: TeamSlot): String? {
        val m = brain.member(set) ?: return null
        val others = brain.membersOf(rest(i))
        if (m.isMega && others.any { it.isMega }) return WHY_SECOND_MEGA
        crowdedJobLine(others, m)?.let { return it }
        pickFit(data, others, m).notes.firstOrNull { it.key in CLASH_KEYS }?.let { return if (it.key == "fit:toofast") "Too fast for your Trick Room" else it.text }
        return jobBreak(slots, i, set, brain::member)
            ?: "No Mega left".takeIf { !m.isMega && others.none { it.isMega } && team.any { it.isMega } }
    }

    class Try(val at: Int, val set: TeamSlot) {
        val slots = slots.mapIndexed { j, s -> if (j == at) set else s }
        val rule = broken(at, set)
        /** Sets of the others that made sense before and don't beside it (a slow attacker that lost its Trick Room). */
        val spoils = setsBroken(this.slots) - setsBroken(slots)
        private fun setsBroken(t: List<TeamSlot>) = speedPlan(brain.membersOf(t)).let { plan -> rest(at).count { setProblems(data, it, plan).isNotEmpty() } }
        val cost = (if (rule != null) RULE_MARGIN else 0.0) + RULE_MARGIN * spoils.coerceAtLeast(0)
    }
    val saved = brain.ownedPool.filter { it.candidate.speciesId == target.speciesId && it.candidate.source == BuildSource.OWNED_BUILD }.map { it.candidate.slot }
    val tries = open.flatMap { i ->
        checkCancel()
        val others = rest(i)
        val held = others.mapNotNull { it.item }.toSet()
        val mega = brain.membersOf(others).any { it.isMega }
        // A second Mega plays without its stone: the format allows one.
        val built = search.setsFor(speciesId, others).ifEmpty { search.setsFor(target.speciesId, others) }
        val own = saved.filter { s -> s.item !in held && !(mega && s.item in brain.megaStones) && (target.megaStone == null || mega || s.item == target.megaStone) }
        (built + own).distinct().map { Try(i, it) }
    }
    if (tries.isEmpty()) return none("No legal set for it here")
    val fitted = tries.sortedByDescending { brain.estimate(it.slots).total - it.cost }.take(WHY_TRIES).map { t ->
        checkCancel()
        val fit = fitTeam(brain, t.slots, t.at, checkCancel = checkCancel)?.slot ?: t.set
        val filled = if (fit.item != null) fit else brain.items.assign(
            t.slots.mapIndexed { j, s -> if (j == t.at) fit else s },
            t.slots.withIndex().filter { it.index != t.at }.mapNotNull { (j, s) -> s.item?.let { j to it } }.toMap(), t.slots.indices.toSet(),
        ).first[t.at]
        Try(t.at, filled)
    }
    val (best, score) = fitted.map { it to brain.score(it.slots, checkCancel) }.maxBy { (t, s) -> s.total - t.cost }

    val megaStays = brain.membersOf(rest(best.at)).any { it.isMega }
    // The team shown may dodge the rule (another move for Fake Out); what players run still breaks it, and that is the answer.
    val usualSets = search.setsFor(speciesId, emptyList(), usual = true)
    val usual = if (brain.context.usageFor(target.speciesId) == null) usualSets.lastOrNull() else usualSets.firstOrNull()
    val rule = when {
        target.megaStone != null && megaStays -> WHY_SECOND_MEGA
        best.rule != null -> best.rule
        else -> usual?.let { broken(best.at, it) }?.let { "$it with its usual set" }
    }
    val facts = matchupFacts(brain, slots, best.slots, best.at)
    val diff = diffReasons(beforeScore, score, Int.MAX_VALUE).filterNot { it.key.startsWith("weak:") || it.key.startsWith("teams:") || isChecklistReason(it.text) } // battle terms only: no type counts, no bare "Better into" a team
    val wins = facts.gainLines.take(WHY_LINES).map { Reason("why:win", it, 0.0, Tone.GOOD) }.ifEmpty { diff.filter { it.points > 0 }.take(WHY_LINES) }
    val loses = facts.costLines.map { it.removePrefix("Loses: ").replaceFirstChar(Char::uppercase) }.take(WHY_LINES).map { Reason("why:lose", it, 0.0, Tone.WARN) }
        .ifEmpty { diff.filter { it.points < 0 }.take(WHY_LINES) }
    return WhyNot(best.slots, best.at, beforeScore.total, score.total, wins, loses, rule)
}
