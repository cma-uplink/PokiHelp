package app.pokihelp.core.domain.damage

/** Moves that fail unless the target picked an attack and hasn't moved yet (Sucker Punch, Thunderclap). */
val NEEDS_FOE_ATTACK: Set<String> = setOf("suckerpunch", "thunderclap")

/**
 * Sucker Punch is a sure hit on a target only when it attacks every turn. A setup Pokémon ([setup]) and a support one (fewer than
 * two [attacks] besides Fake Out, with [status] moves other than Protect beside them) spend turns on status moves, and then it
 * fails. A set of attacks alone, even one, always attacks.
 */
fun suckerPunchSure(attacks: Int, status: Int, setup: Boolean): Boolean = !setup && (attacks >= 2 || status == 0)
