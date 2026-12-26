package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move

/** Abilities that make priority moves from the other side fail against their holder and its partner (Gen 9). */
val PRIORITY_BLOCKERS: Set<String> = setOf("armortail", "queenlymajesty", "dazzling")

/** Heal moves Triage moves first (+3), spec 6.1. Ids missing from the data are simply never matched. */
val TRIAGE_MOVES: Set<String> = setOf(
    "drainpunch", "drainingkiss", "gigadrain", "hornleech", "leechlife", "paraboliccharge", "oblivionwing", "absorb", "megadrain",
    "strengthsap", "recover", "roost", "synthesis", "moonlight", "morningsun", "slackoff", "softboiled", "milkdrink", "shoreup",
    "floralhealing", "healpulse", "lifedew", "junglehealing",
)

/** Move targets aimed at Pokémon on the other side: priority blockers and Psychic Terrain can stop these. */
private val FOE_AIMED = setOf("normal", "any", "adjacentFoe", "allAdjacentFoes", "allAdjacent", "randomNormal")

/** Moves that hit the whole field yet still meet Armor Tail, Queenly Majesty and Dazzling (Showdown's exceptions). */
private val WHOLE_FIELD_BLOCKED = setOf("perishsong", "flowershield", "rototiller")

/** The id [priorityBlock] gives for Psychic Terrain. */
const val PSYCHIC_TERRAIN_BLOCK = "psychicterrain"
/** The id [priorityBlock] gives for a Prankster status move on a Dark type. */
const val PRANKSTER_DARK_BLOCK = "prankster"
private const val ALLY_PREFIX = "ally:"

/**
 * [move]'s priority for a user with [ability] at [hpPercent]: Prankster (+1 status moves), Gale Wings (+1 Flying moves at full HP),
 * Triage (+3 healing moves) and Grassy Glide (+1 in Grassy Terrain for a [grounded] user).
 */
fun effectivePriority(move: Move, ability: String?, hpPercent: Double, terrain: Terrain, grounded: Boolean = true): Int {
    var p = move.priority
    if (pranksterBoosted(move, ability)) p += 1
    if (ability == "galewings" && cap(move.type) == "Flying" && hpPercent >= 100.0) p += 1
    if (ability == "triage" && move.id in TRIAGE_MOVES) p += 3
    if (move.id == "grassyglide" && terrain == Terrain.GRASSY && grounded) p += 1
    return p
}

/** Prankster raises [move]: a status move, which then fails on a Dark-type foe. */
fun pranksterBoosted(move: Move, ability: String?): Boolean = ability == "prankster" && move.category == "Status"

/**
 * Why [move] at [priority], used on a Pokémon of the other side, fails before it hits; null when it doesn't. In order: the target's
 * own Armor Tail, Queenly Majesty or Dazzling (its id), its partner's ("ally:" and the id; Doubles only), both ignored by Mold Breaker,
 * Teravolt and Turboblaze; Psychic Terrain on a [targetGrounded] target ([PSYCHIC_TERRAIN_BLOCK]); a Prankster status move on a Dark
 * type ([PRANKSTER_DARK_BLOCK]). A move on the user, its side, its partner or the whole field is never stopped.
 */
fun priorityBlock(
    move: Move, priority: Int, attackerAbility: String?, targetAbility: String?, targetAllyAbility: String?,
    targetTypes: List<String>, targetGrounded: Boolean, terrain: Terrain,
): String? {
    val aimed = move.target in FOE_AIMED
    if (!aimed && move.id !in WHOLE_FIELD_BLOCKED) return null
    val breaker = attackerAbility in MOLD_BREAKERS
    if (priority > 0) {
        if (!breaker && targetAbility in PRIORITY_BLOCKERS) return targetAbility
        if (!breaker && targetAllyAbility in PRIORITY_BLOCKERS) return ALLY_PREFIX + targetAllyAbility
        if (aimed && terrain == Terrain.PSYCHIC && targetGrounded) return PSYCHIC_TERRAIN_BLOCK
    }
    if (aimed && pranksterBoosted(move, attackerAbility) && targetTypes.any { cap(it) == "Dark" }) return PRANKSTER_DARK_BLOCK
    return null
}

/** [move] goes first ([effectivePriority] > 0, at full HP) for an [attackerAbility] user and a [targetAbility] holder doesn't block it. */
fun priorityLands(move: Move, attackerAbility: String?, targetAbility: String?): Boolean =
    effectivePriority(move, attackerAbility, 100.0, Terrain.NONE) > 0 && (targetAbility !in PRIORITY_BLOCKERS || attackerAbility in MOLD_BREAKERS)

/** True when [blockedBy] (a [DamageResult.blockedBy]) is one of [priorityBlock]'s answers. */
fun isPriorityBlock(blockedBy: String?): Boolean =
    blockedBy != null && (blockedBy == PSYCHIC_TERRAIN_BLOCK || blockedBy in PRIORITY_BLOCKERS || blockedBy.startsWith(ALLY_PREFIX))

/** The ability id behind an "ally:" block, else null. */
fun allyBlocker(blockedBy: String?): String? = blockedBy?.takeIf { it.startsWith(ALLY_PREFIX) }?.removePrefix(ALLY_PREFIX)
