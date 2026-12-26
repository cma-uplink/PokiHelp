package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

const val GOOD_AS_GOLD = "goodasgold"

/** Status-move targets aimed at a foe: Good as Gold stops these (not moves on the user, its side or the whole field). */
private val AIMED_AT_FOE = setOf("normal", "any", "adjacentFoe", "allAdjacentFoes", "allAdjacent", "randomNormal")

/**
 * Good as Gold on a [targetAbility] holder stops [move]: a status move aimed at it (Taunt, Encore, Thunder Wave, Will-O-Wisp,
 * Spore). A Mold Breaker [attackerAbility] ignores it.
 */
fun goodAsGoldBlocks(move: Move, targetAbility: String?, attackerAbility: String? = null): Boolean =
    targetAbility == GOOD_AS_GOLD && move.category == "Status" && move.target in AIMED_AT_FOE && attackerAbility !in MOLD_BREAKERS
