package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat

/** Uses the user's Defense and Defense stages in place of Attack (Showdown overrideOffensiveStat: 'def'). */
val DEF_AS_ATTACK = setOf("bodypress")

/** Uses the target's Attack and the target's Attack stages (Showdown overrideOffensivePokemon: 'target'). */
val TARGET_ATTACK = setOf("foulplay")

/** Special moves that hit the target's Defense (Showdown overrideDefensiveStat: 'def'). */
val HITS_DEFENSE = setOf("psyshock", "psystrike", "secretsword")

/** Attacks that lower their user's own attacking stat (by this many stages, Champions data) when they land: the next use hits softer. */
val SELF_LOWERING = mapOf("dracometeor" to 2, "leafstorm" to 2, "overheat" to 2, "makeitrain" to 2, "superpower" to 1)

/** The stat the attack side uses for [move]. For Foul Play it is the target's Attack (see calcDamage). */
fun offenseStat(move: Move): Stat = when {
    move.id in DEF_AS_ATTACK -> Stat.DEF
    move.category == "Physical" -> Stat.ATK
    else -> Stat.SPA
}

/** The target's stat that [move] hits. */
fun defenseStat(move: Move): Stat = if (move.category == "Physical" || move.id in HITS_DEFENSE) Stat.DEF else Stat.SPD

/**
 * [move] as it is used on this field. Weather Ball and Terrain Pulse change type and double their power (Showdown
 * onModifyType + onModifyMove), Rising Voltage doubles into a grounded target in Electric Terrain (basePowerCallback),
 * Expanding Force hits both foes in Psychic Terrain (its x1.5 is a base power modifier in calcDamage).
 * Pass the data move only: resolving a resolved move would double its power twice.
 */
fun resolveMove(move: Move, attacker: Battler, defender: Battler, field: Field): Move = when (move.id) {
    // Mega Sol: the user's moves act as if the sun were out.
    "weatherball" -> if (attacker.ability == "megasol") move.copy(type = "Fire", power = move.power * 2) else when (field.weather) {
        Weather.SUN -> move.copy(type = "Fire", power = move.power * 2)
        Weather.RAIN -> move.copy(type = "Water", power = move.power * 2)
        Weather.SAND -> move.copy(type = "Rock", power = move.power * 2)
        Weather.SNOW -> move.copy(type = "Ice", power = move.power * 2)
        Weather.NONE -> move
    }
    "terrainpulse" -> if (!isGrounded(attacker, attacker.ability, attacker.item)) move else when (field.terrain) {
        Terrain.ELECTRIC -> move.copy(type = "Electric", power = move.power * 2)
        Terrain.GRASSY -> move.copy(type = "Grass", power = move.power * 2)
        Terrain.PSYCHIC -> move.copy(type = "Psychic", power = move.power * 2)
        Terrain.MISTY -> move.copy(type = "Fairy", power = move.power * 2)
        Terrain.NONE -> move
    }
    "risingvoltage" -> if (field.terrain == Terrain.ELECTRIC && isGrounded(defender, defender.ability, defender.item)) move.copy(power = move.power * 2) else move
    "expandingforce" -> if (field.terrain == Terrain.PSYCHIC && isGrounded(attacker, attacker.ability, attacker.item)) move.copy(target = "allAdjacentFoes") else move
    // Raging Bull takes the type of the Paldean Tauros using it.
    "ragingbull" -> when (attacker.speciesId) {
        "taurospaldeacombat" -> move.copy(type = "Fighting")
        "taurospaldeablaze" -> move.copy(type = "Fire")
        "taurospaldeaaqua" -> move.copy(type = "Water")
        else -> move
    }
    else -> move
}

/** A multi-hit move's hit count: [min]..[max], and [default] when the user hasn't picked one (the Smogon calc's defaults). */
data class HitRange(val min: Int, val max: Int, val default: Int)

private val TWO = HitRange(2, 2, 2)
private val TWO_TO_FIVE = HitRange(2, 5, 3)

/** Showdown data/moves.ts multihit. Every hit rolls its own damage (champions hitStepMoveHitLoop calls spreadMoveHit per hit). */
val MULTI_HIT: Map<String, HitRange> = mapOf(
    "doublehit" to TWO, "dualwingbeat" to TWO, "dragondarts" to TWO, "twinbeam" to TWO,
    "tripleaxel" to HitRange(1, 3, 3), "populationbomb" to HitRange(1, 10, 10),
    "scaleshot" to TWO_TO_FIVE, "bulletseed" to TWO_TO_FIVE, "rockblast" to TWO_TO_FIVE, "iciclespear" to TWO_TO_FIVE,
    "pinmissile" to TWO_TO_FIVE, "bonerush" to TWO_TO_FIVE, "watershuriken" to TWO_TO_FIVE, "tailslap" to TWO_TO_FIVE,
)

/** Moves with special damage rules, in one set so the calc never ranks them by their listed power. */
val SPECIAL_MOVES: Set<String> = DEF_AS_ATTACK + TARGET_ATTACK + HITS_DEFENSE + MULTI_HIT.keys + VARIABLE_POWER + CONDITIONAL_MOVES +
    setOf("facade", "weatherball", "terrainpulse", "risingvoltage", "expandingforce")
