package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeGuard
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.feature.teams.battleSpecies

/** The moves that make a member a speed setter. The only one of a kind on the team is protected. */
private val SPEED_MOVES = listOf("trickroom", "tailwind")

/** Six places, whatever the caller sent. */
internal fun sixPlaces(slots: List<TeamSlot>): List<TeamSlot> = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

/** True when the player locked anything on this member: then the Pokémon stays too. A mark on an empty move place locks nothing. */
val TeamSlot.anyLock: Boolean get() = speciesId != null && (locks != SlotLocks.NONE || keep.any { moves.getOrNull(it) != null })

/** True when no part of the set may change. */
val TeamSlot.allLocked: Boolean
    get() = speciesId != null && locks.item && locks.ability && locks.nature && locks.points && moves.indices.all { it in keep && moves[it] != null }

/**
 * The place of the main Pokémon: the one of the team species [main] (a Mega form counts as its species), else the Mega, else null. A saved
 * main Pokémon that has left the team is no error: the Mega takes its part.
 */
fun mainSlotOf(data: GameData, slots: List<TeamSlot>, main: String?): Int? {
    val id = main?.let { anchorTarget(data, it)?.speciesId ?: it }
    return slots.indices.firstOrNull { id != null && slots[it].speciesId == id } ?: slots.indices.firstOrNull { battleSpecies(data, slots[it])?.isMega == true }
}

/** The places of the only Trick Room user and the only Tailwind user. */
fun speedSetters(slots: List<TeamSlot>): Set<Int> = SPEED_MOVES.mapNotNullTo(HashSet()) { move -> slots.indices.filter { slots[it].speciesId != null && move in slots[it].moves }.singleOrNull() }

/**
 * What has to stay of the team [start], for every answer of the builder: what the player locked, the main Pokémon ([mainSlot]), the only
 * speed setters ([setters], with their Trick Room or Tailwind), and no more Pokémon swapped out than [limit] allows. Filling an empty place
 * never counts. [only]: the only species that may come in (null: any); [exclude]: species that may not.
 */
class LockGuard(
    private val data: GameData, start: List<TeamSlot>, private val mainSlot: Int?, private val setters: Set<Int>, limit: ChangeLimit,
    override val only: Set<String>? = null, private val exclude: Set<String> = emptySet(),
) : ChangeGuard {
    private val start = sixPlaces(start)

    /** The Pokémon that must stay; with "Sets only" everyone. Their sets may change where nothing is locked. */
    val frozen: Set<Int> = this.start.indices.filterTo(HashSet()) { i ->
        this.start[i].speciesId != null && (limit == ChangeLimit.SETS || i == mainSlot || i in setters || this.start[i].anyLock)
    }
    override val stay: Set<Int> get() = frozen
    override val maxSwaps: Int = limit.members

    /** Per place the speed move that has to stay on the team. */
    private val speedMoves: Map<Int, String> = SPEED_MOVES.mapNotNull { move ->
        this.start.indices.filter { move in this.start[it].moves }.singleOrNull()?.takeIf { it in setters }?.let { it to move }
    }.toMap()

    /** The Mega Stone of [s] in place [i] stays: the main Pokémon's, or one on a Pokémon the player locked. */
    private fun stoneStays(i: Int, s: TeamSlot) = (i == mainSlot || s.locks.pokemon) && battleSpecies(data, s)?.isMega == true

    override fun allows(next: List<TeamSlot>): Boolean {
        if (next.size != start.size) return false
        var swapped = 0
        for (i in start.indices) {
            val a = start[i]
            val b = next[i]
            if (a.speciesId != b.speciesId) {
                if (i in frozen) return false
                if (b.speciesId != null && (b.speciesId in exclude || only != null && b.speciesId !in only)) return false
                if (a.speciesId != null) swapped++
                continue
            }
            if (a.speciesId != null && !keeps(i, a, b)) return false
        }
        return swapped <= maxSwaps
    }

    private fun keeps(i: Int, a: TeamSlot, b: TeamSlot): Boolean = when {
        (a.locks.item || stoneStays(i, a)) && a.item != b.item -> false
        a.locks.ability && a.ability != b.ability -> false
        a.locks.nature && a.nature != b.nature -> false
        a.locks.points && a.sp != b.sp -> false
        a.keep.any { p -> a.moves.getOrNull(p) != null && a.moves[p] != b.moves.getOrNull(p) } -> false
        else -> speedMoves[i]?.let { it in b.moves } != false
    }

    /** [next], a set for the same Pokémon as [a] in place [i], with every locked detail of [a] put back. */
    private fun kept(i: Int, a: TeamSlot, next: TeamSlot): TeamSlot {
        val moves = next.moves.toMutableList()
        while (moves.size < a.moves.size) moves += null
        /** Puts [move] in place [p]; the move it pushes out takes the place [move] had, if it was elsewhere on the set. */
        fun put(p: Int, move: String) {
            if (moves[p] == move) return
            val at = moves.indexOf(move)
            if (at >= 0) moves[at] = moves[p]
            moves[p] = move
        }
        a.keep.sorted().forEach { p -> a.moves.getOrNull(p)?.let { put(p, it) } }
        speedMoves[i]?.let { move -> if (move !in moves && move in a.moves) put(a.moves.indexOf(move), move) }
        return next.copy(
            item = if (a.locks.item || stoneStays(i, a)) a.item else next.item, ability = if (a.locks.ability) a.ability else next.ability,
            nature = if (a.locks.nature) a.nature else next.nature, sp = if (a.locks.points) a.sp else next.sp, moves = moves, keep = a.keep,
        )
    }

    /** The marks (locks, shiny) stay as [next] has them: the engines work on teams without locks, so their caches are shared. */
    override fun hold(i: Int, next: TeamSlot): TeamSlot {
        val a = start.getOrNull(i) ?: return next
        return when {
            a.speciesId == next.speciesId -> if (a.speciesId == null) next else kept(i, a, next)
            i in frozen -> a.copy(locks = SlotLocks.NONE)
            else -> next.copy(keep = emptySet(), locks = SlotLocks.NONE)
        }
    }

    /** [next] with every locked detail, and the marks of every Pokémon that stays, put back. */
    fun restore(next: List<TeamSlot>): List<TeamSlot> = start.indices.map { i ->
        val held = hold(i, next.getOrNull(i) ?: TeamSlot())
        if (held.speciesId == start[i].speciesId) held.copy(shiny = start[i].shiny, locks = start[i].locks) else held
    }

    /**
     * [c] for the team as the player has it. On a Pokémon that stays, the marks and locked details of the slot it is applied to are left
     * alone, also when the slot was edited since; a Pokémon it brings in has no locks.
     */
    fun safe(c: Change): Change = c.copy(apply = { s ->
        val next = c.apply(s)
        when {
            s.speciesId == null || next.speciesId != s.speciesId -> if (c.slot in frozen && s.speciesId == start[c.slot].speciesId) s else next.copy(keep = emptySet(), locks = SlotLocks.NONE)
            else -> kept(c.slot, s, next).copy(shiny = s.shiny, locks = s.locks)
        }
    })

    companion object {
        /** The guard for [r]: what it releases ([BuilderRequest.release]) is no longer the main Pokémon's or the setters' protection. */
        fun of(data: GameData, r: BuilderRequest, owned: Set<String> = emptySet()): LockGuard = LockGuard(
            data, r.slots, mainSlotOf(data, r.slots, r.main)?.takeIf { it !in r.release }, speedSetters(r.slots) - r.release, r.limit,
            only = if (r.ownedOnly) owned else null, exclude = r.exclude,
        )
    }
}
