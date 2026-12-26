package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

const val WIDE_GUARD = "wideguard"
const val QUICK_GUARD = "quickguard"

/** Targets that reach more than one Pokémon on the guarded side. */
private val SPREAD_AIMED = setOf("allAdjacentFoes", "allAdjacent")
/** Targets aimed at a Pokémon of the guarded side (Quick Guard's reach). */
private val ONE_AIMED = setOf("normal", "any", "adjacentFoe", "randomNormal") + SPREAD_AIMED

/** Wide Guard on the side stops [move]: a spread move (Heat Wave, Rock Slide, Earthquake). */
fun wideGuardBlocks(move: Move): Boolean = move.target in SPREAD_AIMED

/**
 * Quick Guard on the side stops [move] used at [priority] (its [effectivePriority]: Prankster, Gale Wings and the rest count): a
 * move aimed at that side that goes before normal moves.
 */
fun quickGuardBlocks(move: Move, priority: Int): Boolean = priority > 0 && move.target in ONE_AIMED

/** Which side guard among [guardMoveIds] stops [move] at [priority]: [WIDE_GUARD], [QUICK_GUARD], or null. */
fun sideGuardFor(move: Move, priority: Int, guardMoveIds: Collection<String>): String? = when {
    WIDE_GUARD in guardMoveIds && wideGuardBlocks(move) -> WIDE_GUARD
    QUICK_GUARD in guardMoveIds && quickGuardBlocks(move, priority) -> QUICK_GUARD
    else -> null
}
