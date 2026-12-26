package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

/** Abilities whose holder's moves go where it aims them: Follow Me, Rage Powder, Storm Drain and Lightning Rod can't pull them. */
val REDIRECT_IGNORING_ABILITIES: Set<String> = setOf("stalwart", "propellertail")
/** Moves that always hit the Pokémon they aim at. */
val REDIRECT_IGNORING_MOVES: Set<String> = setOf("snipeshot")

/** [move] from an [ability] user ignores redirection (Stalwart, Propeller Tail, Snipe Shot). */
fun ignoresRedirection(move: Move?, ability: String?): Boolean = ability in REDIRECT_IGNORING_ABILITIES || move?.id in REDIRECT_IGNORING_MOVES

/** A foe's whole set ignores redirection: Stalwart or Propeller Tail, not one move. */
fun alwaysIgnoresRedirection(ability: String?): Boolean = ability in REDIRECT_IGNORING_ABILITIES

/**
 * Why the [redirect] move (Follow Me, Rage Powder) can't pull a foe with [types], [ability] and [item], or null: its ability
 * ignores redirection (the ability id), or Rage Powder, a powder move, meets a Grass type, Overcoat or Safety Goggles ([powderBlock]).
 */
fun redirectMiss(redirect: Move, types: List<String>, ability: String?, item: String?): String? =
    ability?.takeIf { alwaysIgnoresRedirection(it) } ?: powderBlock(redirect, types, ability, item)
