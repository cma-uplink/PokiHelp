package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.noNewProblem
import app.pokihelp.core.domain.brain.usualSlot

/** Pokémon tried per place, most used first; changes scored in full per step; steps at most. */
private const val STYLE_TRIES = 24
private const val STYLE_FULL = 6
private const val STYLE_STEPS = 8
/** Moves tried in the place of a Trick Room or Tailwind that has to go. */
private const val STYLE_MOVES = 6

/**
 * [team] made to play [style] with as few changes as it takes: a member learns the move, gives up the one that works against the style, or a
 * Pokémon that brings what is missing takes a place. Each step is the one that scores best of those that bring the team closer ([styleGap]),
 * and none breaks [guard]. The time is shared over the steps: a slow phone compares fewer Pokémon, the most used first, and still gets a
 * team. Null when no such team is found.
 */
internal fun reachStyle(b: DefaultTeamBrain, team: List<TeamSlot>, style: BuilderStyle, guard: LockGuard, budgetMs: Long, tick: () -> Unit): List<TeamSlot>? {
    val end = System.nanoTime() + budgetMs * 1_000_000
    val data = b.data
    // The facts alone: no duels are worked out for a Pokémon that brings nothing the style needs.
    val facts = HashMap<TeamSlot, Member?>()
    fun gap(slots: List<TeamSlot>) = styleGap(data, slots, style) { s -> facts.getOrPut(s) { memberFacts(data, s) } }
    var now = team
    repeat(STYLE_STEPS) {
        val left = gap(now)
        if (left.steps == 0) return now
        val options = LinkedHashSet<List<TeamSlot>>()
        val sets = HashMap<String, TeamSlot>()
        fun offer(i: Int, s: TeamSlot) {
            tick()
            val next = now.toMutableList().also { it[i] = guard.hold(i, s) }
            if (next == now || b.bans.adds(team[i], next[i]) || !guard.allows(next) || improveClash(data, next, now) != null) return
            if (gap(next).steps < left.steps) options += next
        }
        for (i in now.indices) {
            val s = now[i]
            if (s.speciesId != null) setChanges(b, s, i in left.clash).forEach { if (noNewProblem(data, s, it)) offer(i, it) }
        }
        val places = now.indices.filter { now[it].speciesId == null || it !in guard.frozen }
        if (places.isNotEmpty()) for (id in newcomers(b, style)) for (i in places) {
            if (now.any { it.speciesId == id }) break
            // One set for every place it may take, where the items allow it: its duels are then worked out once.
            val usual = sets.getOrPut(id) { usualSlot(b, id, now, i) ?: TeamSlot() }.takeIf { u -> u.item == null || now.withIndex().none { it.index != i && it.value.item == u.item } }
                ?: usualSlot(b, id, now, i) ?: break
            if (usual.speciesId == null) break
            offer(i, usual)
            // Its usual set may leave the move out that the style needs.
            styleMoves(style).filter { it !in usual.moves && canLearn(data, usual, it) }.forEach { m -> offer(i, with(usual, sparePlace(b, usual) ?: return@forEach, m)) }
        }
        val stop = System.nanoTime() + (end - System.nanoTime()) / (left.steps + 1)
        val ranked = ArrayList<Pair<List<TeamSlot>, Double>>()
        for (o in options) {
            tick()
            if (ranked.isNotEmpty() && System.nanoTime() > stop) break
            ranked += o to b.estimate(o).total
        }
        val best = ranked.sortedByDescending { it.second }.take(STYLE_FULL).map { it.first }
        now = best.maxByOrNull { tick(); if (it === best[0] || System.nanoTime() < end) b.score(it).total else 0.0 } ?: return null
    }
    return now.takeIf { gap(it).steps == 0 }
}

/** The moves a style rests on. */
private fun styleMoves(style: BuilderStyle): List<String> = when (style) {
    BuilderStyle.TRICK_ROOM -> listOf("trickroom")
    BuilderStyle.TAILWIND -> listOf("tailwind")
    BuilderStyle.BOTH -> listOf("trickroom", "tailwind")
    BuilderStyle.PERISH_SONG -> listOf("perishsong")
    else -> emptyList()
}

private fun with(s: TeamSlot, place: Int, move: String) = s.copy(moves = s.moves.toMutableList().also { it[place] = move })

/** The place of the move players run least on [s], never a kept one nor Protect; an empty one first. */
internal fun sparePlace(b: DefaultTeamBrain, s: TeamSlot): Int? {
    val shares = b.builds.usageOf(s)?.moves.orEmpty().associate { it.first.id to it.second }
    return s.moves.indices.filter { it !in s.keep && s.moves[it] !in PROTECT_MOVES }.minByOrNull { p -> s.moves[p]?.let { shares[it] ?: 0.0 } ?: -1.0 }
}

/** The sets of a member that may bring the team closer: it learns the move of a style, or with [clash] gives up the one it has. */
private fun setChanges(b: DefaultTeamBrain, s: TeamSlot, clash: Boolean): List<TeamSlot> {
    val out = ArrayList<TeamSlot>()
    for (m in listOf("trickroom", "tailwind", "perishsong")) if (m !in s.moves && canLearn(b.data, s, m)) {
        s.moves.indices.filter { it !in s.keep && s.moves[it] !in PROTECT_MOVES }.forEach { out += with(s, it, m) }
    }
    if (clash) for (p in s.moves.indices) if (s.moves[p] == "trickroom" || s.moves[p] == "tailwind") {
        val learnset = b.data.speciesById[s.speciesId]?.learnset.orEmpty()
        val used = b.builds.usageOf(s)?.moves.orEmpty().map { it.first.id }
        used.filter { it in learnset && it !in s.moves && it != "trickroom" && it != "tailwind" }.take(STYLE_MOVES).forEach { out += with(s, p, it) }
    }
    return out
}

/** The Pokémon worth trying for [style], most used first: those that can bring a part of it. */
private fun newcomers(b: DefaultTeamBrain, style: BuilderStyle): List<String> {
    val moves = styleMoves(style)
    val pool = b.swapPool ?: b.roster.mapTo(HashSet()) { it.id }
    val ranked = b.roster.filter { it.id in pool && it.id !in b.bans.pokemon }.sortedWith(compareBy({ b.usageRank(it.id) ?: Int.MAX_VALUE }, { it.id }))
    if (moves.isEmpty()) return ranked.take(2 * STYLE_TRIES).map { it.id }
    // Half of the tries for the setters, the rest for those the setters play for.
    val setters = ranked.filter { s -> moves.any { it in s.learnset } }.take(STYLE_TRIES)
    return (setters + ranked.take(STYLE_TRIES)).distinct().map { it.id }
}
