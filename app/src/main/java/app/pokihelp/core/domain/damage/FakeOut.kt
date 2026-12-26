package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

/** Moves that work only on the user's first turn out. */
val FIRST_TURN_MOVES: Set<String> = setOf("fakeout", "firstimpression")

/** Abilities that let Normal moves hit Ghost types. */
private val GHOST_HITTERS = setOf("scrappy", "mindseye")

/** Abilities that stop a flinch: Inner Focus, and Shield Dust (Fake Out's flinch is an added effect). Mold Breaker ignores both. */
private val NO_FLINCH_ABILITIES = setOf("innerfocus", "shielddust")

/** The item that stops added effects, Fake Out's flinch included. */
const val COVERT_CLOAK = "covertcloak"

/** Fake Out as the data has it, for the priority rules (Normal, +3, one target). */
private val FAKE_OUT_MOVE = Move("fakeout", "Fake Out", "Normal", "Physical", 40, 100, 10, 3, "normal", "", listOf("contact"))

/** Why Fake Out does nothing useful to its target. */
enum class FakeOutStop {
    /** Not the user's first turn out: it fails. */
    NOT_FIRST_TURN,
    /** A Ghost type: the Normal move can't touch it. */
    GHOST,
    /** Armor Tail, Queenly Majesty or Dazzling (its own or its partner's), or Psychic Terrain on a grounded target ([priorityBlock]). */
    PRIORITY_BLOCK,
    /** A Quick Guard on the target's side this turn. */
    QUICK_GUARD,
    /** Inner Focus, Shield Dust or a Covert Cloak: it hits but does not flinch. */
    NO_FLINCH,
}

/** [ability] / [item] stop a flinch, unless the [attackerAbility] is a Mold Breaker (abilities only; the Covert Cloak still works). */
fun cannotFlinch(ability: String?, item: String?, attackerAbility: String? = null): Boolean =
    item == COVERT_CLOAK || ability in NO_FLINCH_ABILITIES && attackerAbility !in MOLD_BREAKERS

/** Fake Out from an [attackerAbility] user stays Normal type (Pixilate and the other -ate abilities change it, so Ghost types are hit). */
private fun normalFakeOut(attackerAbility: String?) = attackerAbility !in ATE

/**
 * Why Fake Out from an [attackerAbility] user fails to make its target flinch, or null when it works. In order: not the user's first
 * turn out ([firstTurn]); a Ghost type ([targetTypes]; Scrappy and Mind's Eye hit it, and an -ate ability makes it another type);
 * [priorityBlock] (the target's or its partner's [targetAllyAbility] blocker, Psychic Terrain on a [targetGrounded] target); a Quick
 * Guard on its side ([quickGuard]); [cannotFlinch].
 */
fun fakeOutStop(
    attackerAbility: String?, targetTypes: List<String>, targetAbility: String?, targetItem: String?,
    targetAllyAbility: String? = null, targetGrounded: Boolean = true, terrain: Terrain = Terrain.NONE,
    firstTurn: Boolean = true, quickGuard: Boolean = false,
): FakeOutStop? = when {
    !firstTurn -> FakeOutStop.NOT_FIRST_TURN
    normalFakeOut(attackerAbility) && attackerAbility !in GHOST_HITTERS && targetTypes.any { cap(it) == "Ghost" } -> FakeOutStop.GHOST
    priorityBlock(FAKE_OUT_MOVE, FAKE_OUT_MOVE.priority, attackerAbility, targetAbility, targetAllyAbility, targetTypes, targetGrounded, terrain) != null ->
        FakeOutStop.PRIORITY_BLOCK
    quickGuard -> FakeOutStop.QUICK_GUARD
    cannotFlinch(targetAbility, targetItem, attackerAbility) -> FakeOutStop.NO_FLINCH
    else -> null
}
