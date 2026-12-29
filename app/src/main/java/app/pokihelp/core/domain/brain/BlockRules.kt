package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot

/**
 * What the user asked the app not to suggest, for one team ("Don't suggest"): team species, moves and items by id. Only suggestions read
 * it: what the user put on a team by hand stays, and scores, foes and pickers never change.
 */
class Bans private constructor(val pokemon: Set<String>, val moves: Set<String>, val items: Set<String>) {
    val none: Boolean get() = pokemon.isEmpty() && moves.isEmpty() && items.isEmpty()

    /** [u] without the blocked moves and items; the same object when it has none. */
    fun filter(u: SlotUsage): SlotUsage {
        val dropMoves = u.moves.any { it.first.id in moves }
        val dropItems = u.items.any { it.first.id in items }
        if (!dropMoves && !dropItems) return u
        return u.copy(
            moves = if (dropMoves) u.moves.filter { it.first.id !in moves } else u.moves,
            items = if (dropItems) u.items.filter { it.first.id !in items } else u.items,
        )
    }

    /** True when [next] in [was]'s place brings in something blocked that [was] did not have: no suggestion may do that. */
    fun adds(was: TeamSlot, next: TeamSlot): Boolean {
        if (none || next == was) return false
        val same = was.speciesId == next.speciesId
        return !same && next.speciesId in pokemon ||
            next.item in items && !(same && next.item == was.item) ||
            next.moves.any { it in moves && !(same && it in was.moves) }
    }

    /** [slot] without its blocked moves and item. */
    fun strip(slot: TeamSlot): TeamSlot =
        if (slot.item !in items && slot.moves.none { it in moves }) slot
        else slot.copy(item = slot.item?.takeIf { it !in items }, moves = slot.moves.map { m -> m?.takeIf { it !in moves } })

    companion object {
        val NONE = Bans(emptySet(), emptySet(), emptySet())

        /** The blocks that hold for team [teamId]: those for every team and its own. Null: only those for every team. */
        fun of(blocks: Set<Block>, teamId: String?): Bans {
            val on = blocks.filter { it.teamId == null || it.teamId == teamId }
            if (on.isEmpty()) return NONE
            fun ids(kind: BlockKind) = on.filter { it.kind == kind }.mapTo(HashSet()) { it.id }
            return Bans(ids(BlockKind.POKEMON), ids(BlockKind.MOVE), ids(BlockKind.ITEM))
        }
    }
}

/**
 * [slot], a set the app made, with every move place a block left empty filled with the next best moves. A fill that would bring back a
 * move of [not] is dropped. The slot as it is without blocked moves.
 */
internal fun DefaultTeamBrain.refilled(slot: TeamSlot, not: Set<String> = emptySet()): TeamSlot {
    if (bans.moves.isEmpty() || slot.speciesId == null) return slot
    val open = slot.moves.indices.filter { slot.moves[it] == null }
    if (open.isEmpty()) return slot
    val full = builds.fillMoves(slot, open)
    return if (full.moves.any { it in not }) slot else full
}

/** How many Pokémon the "Don't suggest" list leaves for a team; null without blocked Pokémon. */
fun legalPicksLeft(brain: TeamBrain): Int? {
    val b = brain as? DefaultTeamBrain ?: return null
    if (b.bans.pokemon.isEmpty()) return null
    return b.roster.filter { it.id !in b.bans.pokemon }.distinctBy { it.num }.size
}

/** Under six legal picks: "Your Don’t suggest list leaves 4 Pokémon. Lift some blocks in Settings › Suggestions."; else null. */
fun fewPicksLine(brain: TeamBrain): String? = legalPicksLeft(brain)?.takeIf { it < TEAM_SIZE }
    ?.let { "Your Don’t suggest list leaves $it Pokémon. Lift some blocks in Settings › Suggestions." }
