package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import kotlin.math.ceil

/**
 * One top foe against the whole team. [rank]: its place in the threats (1 = most used). [beatenBy]: the members that beat it;
 * [losesTo]: the members that lose to it. [trouble]: usage-weighted, 0 = fully answered.
 */
data class FoeMatchup(val foe: Member, val rank: Int, val beatenBy: List<Member>, val losesTo: List<Member>, val trouble: Double)

/** 1 while a threat beats at most a third of the team; then down in even steps to 0 when it beats all of them. */
internal fun pressureFactor(beaten: Int, n: Int): Double {
    val free = ceil(n / 3.0).toInt()
    if (beaten <= free || n <= free) return 1.0
    return (1.0 - (beaten - free).toDouble() / (n - free)).coerceIn(0.0, 1.0)
}

/** How far a team of [n] handles a foe, 0..1: its [answers] ([answerLevel]) times how few of the team the foe beats ([pressureFactor]). */
internal fun handledShare(answers: Double, beaten: Int, n: Int): Double = answerLevel(answers) * pressureFactor(beaten, n)

/**
 * Every top-N foe, worst first; ties by rank. It reads the cells and the weights of the Meta threats part
 * ([TeamScorer.threatTrouble]), so the first foe is the one that part takes the most points for. Empty for an empty team.
 */
fun worstMatchups(brain: DefaultTeamBrain, slots: List<TeamSlot>): List<FoeMatchup> {
    val ms = brain.membersOf(slots)
    if (ms.isEmpty()) return emptyList()
    val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    val cells = ms.map { it.cellsOn(ms, trickRoom, brain.doubles) }
    val trouble = brain.scorer.threatTrouble(ms)
    return brain.threats.mapIndexed { k, foe ->
        FoeMatchup(foe, k + 1, ms.filterIndexed { i, _ -> beats(cells[i][k]) }, ms.filterIndexed { i, _ -> loses(cells[i][k]) }, trouble[k])
    }.sortedWith(compareBy({ -it.trouble }, { it.rank }))
}

/**
 * One fix for a matchup from the Improve and Check gaps rules, with what it costs. [change] applies with [applyChanges]; [fixes] is the
 * duel it wins ("Fixes Sylveon: 2HKO with Flash Cannon, its Hyper Voice needs 3 hits"); [costs] what the team gives up, one line each
 * ("You lose Protect"), null for nothing. [before] and [after] are full team scores.
 */
data class MatchupFix(val change: Change, val fixes: String, val costs: String?, val before: Double, val after: Double) {
    /** "Heatran: Flash Cannon over Protect"; a swap reads "Heatran → Landorus". */
    val line: String get() = if (change.kind == ChangeKind.SWAP) "${change.from} → ${change.to}" else "${change.who}: ${change.to} over ${change.from}"
}

/**
 * One fix for [m]: the change of a member's own move, item, ability or nature that lets it beat the foe, else a swap that does; the best
 * team score first, and never one that lowers it. Null when nothing helps. It keeps Improve team's rules ([ImproveRules]: the Mega, the
 * plan and every job stay; a set makes sense) and the job limits of a proposed team ([crowdedJobs]). Kept move places stay, a slot with
 * one is never swapped out, [locked] members never change and the [anchor]'s Pokémon stays on the team. Runs when the user asks;
 * [onTimeOut] is called when null means that the time ran out.
 */
fun fixFor(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, m: FoeMatchup, checkCancel: () -> Unit = {},
    locked: Set<Int> = emptySet(), anchor: String? = null, onTimeOut: () -> Unit = {},
): MatchupFix? {
    val data = brain.data
    val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val k = brain.threats.indexOfFirst { it.slot == m.foe.slot }.takeIf { it >= 0 } ?: return null
    val foe = brain.threats[k]
    val before = brain.membersOf(team)
    if (before.isEmpty()) return null
    val rules = ImproveRules(data, team, brain::member)
    val crowded = crowdedJobs(before.map(::limitedJobs))

    /** How the changed member [i] beats the foe, or null when it doesn't, or did before, or for no reason that can be named. */
    fun win(i: Int, next: TeamSlot): String? {
        val after = team.toMutableList().also { it[i] = next }
        val ms = brain.membersOf(after)
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val inc = brain.member(next) ?: return null
        if (!beats(inc.cellsOn(ms, tr, brain.doubles)[k])) return null
        val was = brain.member(team[i])
        if (was != null && beats(was.cellsOn(before, before.any { Role.TRICK_ROOM in it.roles }, brain.doubles)[k])) return null
        // Three hits each and the faster one wins is a race, not an answer: a partner's hit turns it. Three with no KO back holds.
        val d = duel(data, inc, foe, brain.doubles)
        if ((d.mine?.uses ?: return null) > ANSWER_HITS && d.theirs?.uses != null) return null
        return beatsLine(brain, inc, foe, tr)?.removePrefix("Beats their ")
    }
    fun ok(i: Int, next: TeamSlot): Boolean {
        val after = team.toMutableList().also { it[i] = next }
        if (!rules.allowed(after) || !fitsPlan(data, after, i, team)) return false
        val inc = brain.member(next) ?: return false
        if (next.speciesId != team[i].speciesId && crowdedJobs(before.filter { it.slot != team[i] }.map(::limitedJobs) + limitedJobs(inc)) and crowded.inv() != 0) return false
        return win(i, next) != null
    }
    val search = GapSearch(brain, team, anchor)
    for (f in search.fixesFor(k, locked, checkCancel, ::ok) ?: run { onTimeOut(); return null }) {
        val c = f.change
        val next = applyChanges(team, listOf(c))
        val out = team[c.slot]
        // The Mega, the only speed setter's job and the only priority blocker go only for a clear gain, as in Improve team.
        val swap = next[c.slot].speciesId != out.speciesId
        val dear = swap && (c.slot == rules.megaAt || keptJobNote(team, c.slot, next[c.slot], brain::member) != null || next[c.slot].speciesId?.let(brain::useLine) == null) ||
            guardLossNote(team, c.slot, next[c.slot], brain::member) != null
        if (dear && f.gain < MEGA_TRADE_MIN) continue
        val facts = matchupFacts(brain, team, next, c.slot)
        // Losing a more used foe to beat this one is a trade, not a fix, unless the team clearly gains.
        if (facts.outweighed && f.gain < CHANGE_MIN) continue
        if (groundedBallPlan(brain, team, next, c.slot) == NO_PLAN) continue
        val lost = when {
            swap || f.kind == FixKind.MOVE && out.moves.any { it != null && it !in next[c.slot].moves } || f.kind == FixKind.ITEM && out.item != null || f.kind == FixKind.ABILITY -> "You lose ${c.from}"
            else -> null
        }
        val costs = listOfNotNull(lost) + facts.costLines.take(MAX_FIX_COSTS)
        val start = brain.score(team).total
        return MatchupFix(c, "Fixes ${win(c.slot, next[c.slot])}", costs.joinToString("\n").ifEmpty { null }, start, start + f.gain)
    }
    return null
}

/** Matchups a fix gives up, named at most. */
private const val MAX_FIX_COSTS = 2
