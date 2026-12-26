package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

/** The ability that keeps powder and spore moves off its holder (Mold Breaker ignores it). */
const val OVERCOAT = "overcoat"
/** The item that keeps powder and spore moves off its holder. */
const val SAFETY_GOGGLES = "safetygoggles"
/** The id [powderBlock] gives for a Grass type. */
const val GRASS_POWDER_BLOCK = "grass"

/** A powder or spore move (Spore, Sleep Powder, Stun Spore, Rage Powder...): the data's "powder" flag. */
fun isPowder(move: Move): Boolean = move.has("powder")

/**
 * Why a powder or spore [move] does nothing to a Pokémon with [types], [ability] and [item], or null: a Grass type
 * ([GRASS_POWDER_BLOCK]), Overcoat (unless the [attackerAbility] is a Mold Breaker), Safety Goggles. Rage Powder is the same
 * rule seen from the foe: it can't pull one of these.
 */
fun powderBlock(move: Move, types: List<String>, ability: String?, item: String?, attackerAbility: String? = null): String? = when {
    !isPowder(move) -> null
    types.any { cap(it) == "Grass" } -> GRASS_POWDER_BLOCK
    ability == OVERCOAT && attackerAbility !in MOLD_BREAKERS -> OVERCOAT
    item == SAFETY_GOGGLES -> SAFETY_GOGGLES
    else -> null
}
