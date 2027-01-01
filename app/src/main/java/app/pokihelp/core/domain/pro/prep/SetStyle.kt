package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.usualItems
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.brainMetaThreats

/** The styles one set can be made for with one tap. */
val SET_STYLES = listOf(SpreadRole.OFFENSE, SpreadRole.BALANCED, SpreadRole.DEFENSIVE)

/**
 * One set made for a style against the whole Top N. [before] and [after]: the set as it was and as it is made, counted the same way.
 * [slot]: the made set. [loses]: what it does worse than before, [missed]: the foes it still can't KO in two hits, most used first.
 */
data class SetStyle(val before: MetaPlan, val after: MetaPlan, val slot: TeamSlot, val changed: Boolean, val loses: String?, val missed: List<String>)

/**
 * Slot [index] of [team] made for [role] against the brain's first [top] foes: nature and Stat Points, and new moves too unless
 * [keepMoves]. Locked moves, a locked nature and the item it holds always stay; new moves keep the set's Protect and job moves. Null for
 * an empty slot, a set without an attack, or when there are no foes to count. CPU work: call it off the main thread.
 */
fun styleSet(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, role: SpreadRole, keepMoves: Boolean, top: Int, checkCancel: () -> Unit = {}): SetStyle? {
    val slot = team.getOrNull(index)?.takeIf { it.speciesId != null } ?: return null
    val foes = brainMetaThreats(b, top).ifEmpty { return null }
    val keep = keptMoves(b.data, slot.moves.filterNotNull(), b.doubles) + slot.keep.mapNotNull { slot.moves.getOrNull(it) }
    val setup = metaSetupFor(b.data, team, index, doubles = b.doubles, chooseMoves = !keepMoves, usage = b.builds.usageOf(slot), bans = b.bans)
        ?.copy(keep = keep, keepItem = slot.item != null, keepNature = slot.locks.nature, choiceItems = b.choice.of(slot.speciesId!!), usualItems = b.usualItems(slot)) ?: return null
    if (keepMoves && setup.me.moveId == null) return null
    val r = optimizeVsMeta(b.data, setup, foes, setOf(role), checkCancel) ?: return null
    val after = r.plans[role] ?: return null
    // A Mega's plan names its stone, which the slot already holds; a locked move keeps its own place.
    val made = keepPlaces(slot, applyPlan(slot, after))
    return SetStyle(
        r.now, after, made, made != slot, listOfNotNull(losesLine(r.now, after, after.moveCost), after.moveCost).joinToString(" · ").ifEmpty { null },
        after.rows.filter { it.myTier == 0 }.map { it.name },
    )
}

/** A made [set] and the team's score with the old set and with this one; [score] is null when there is no team to judge. */
data class JudgedStyle(val set: SetStyle, val score: Pair<Double, Double>?) {
    /** The team is better off with the set it has. */
    val worse: Boolean get() = score != null && score.second < score.first - SCORE_NOISE
}

/** Less than this is no change of a team score. */
private const val SCORE_NOISE = 0.05

/**
 * [styleSet] and what it does to the team ([judge]: does [team] count as one). New moves that cost the team points give way to the
 * set's own moves with a new spread, when those cost nothing: a style never trades the team's score for a KO on its own.
 */
fun judgedStyle(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, role: SpreadRole, keepMoves: Boolean, top: Int, judge: Boolean, checkCancel: () -> Unit = {}): JudgedStyle? {
    val first = styleSet(b, team, index, role, keepMoves, top, checkCancel) ?: return null
    if (!judge || !first.changed) return JudgedStyle(first, null)
    val was = b.score(team, checkCancel).total
    fun judged(s: SetStyle) = JudgedStyle(s, was to b.score(team.toMutableList().also { it[index] = s.slot }, checkCancel).total)
    val a = judged(first)
    if (!a.worse || keepMoves || first.after.moveChanges.isEmpty()) return a
    val kept = styleSet(b, team, index, role, keepMoves = true, top, checkCancel)?.takeIf { it.changed }?.let(::judged)
    return if (kept != null && !kept.worse) kept else a
}

/** [made] with every locked move of [from] back in its place. */
private fun keepPlaces(from: TeamSlot, made: TeamSlot): TeamSlot {
    val locked = from.keep.filter { from.moves.getOrNull(it) != null }
    if (locked.isEmpty()) return made
    val rest = ArrayDeque(made.moves.filter { it != null && locked.none { p -> from.moves[p] == it } })
    return made.copy(moves = List(from.moves.size) { p -> if (p in locked) from.moves[p] else rest.removeFirstOrNull() })
}
