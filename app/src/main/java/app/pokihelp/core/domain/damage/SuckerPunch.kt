package app.pokihelp.core.domain.damage

/** Moves that fail unless the target picked an attack and hasn't moved yet (Sucker Punch, Thunderclap). */
val NEEDS_FOE_ATTACK: Set<String> = setOf("suckerpunch", "thunderclap")

/**
 * Sucker Punch is a sure hit on a target only when it attacks every turn: at least two attacks besides Fake Out ([attacks]) and no
 * setup move ([setup]). A support or setup Pokémon uses status moves, and then it fails.
 */
fun suckerPunchSure(attacks: Int, setup: Boolean): Boolean = attacks >= 2 && !setup
