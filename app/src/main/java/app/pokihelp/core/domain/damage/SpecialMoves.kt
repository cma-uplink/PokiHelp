package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat

/** Uses the user's Defense and Defense stages in place of Attack (Showdown overrideOffensiveStat: 'def'). */
val DEF_AS_ATTACK = setOf("bodypress")

/** Uses the target's Attack and the target's Attack stages (Showdown overrideOffensivePokemon: 'target'). */
val TARGET_ATTACK = setOf("foulplay")

/** Special moves that hit the target's Defense (Showdown overrideDefensiveStat: 'def'). */
val HITS_DEFENSE = setOf("psyshock", "psystrike", "secretsword")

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
    "weatherball" -> when (field.weather) {
        Weather.SUN -> move.copy(type = "Fire", power = move.power * 2)
        Weather.RAIN -> move.copy(type = "Water", power = move.power * 2)
        Weather.SAND -> move.copy(type = "Rock", power = move.power * 2)
        Weather.SNOW -> move.copy(type = "Ice", power = move.power * 2)
        Weather.NONE -> move
    }
    "terrainpulse" -> if (!attacker.grounded) move else when (field.terrain) {
        Terrain.ELECTRIC -> move.copy(type = "Electric", power = move.power * 2)
        Terrain.GRASSY -> move.copy(type = "Grass", power = move.power * 2)
        Terrain.PSYCHIC -> move.copy(type = "Psychic", power = move.power * 2)
        Terrain.MISTY -> move.copy(type = "Fairy", power = move.power * 2)
        Terrain.NONE -> move
    }
    "risingvoltage" -> if (field.terrain == Terrain.ELECTRIC && defender.grounded) move.copy(power = move.power * 2) else move
    "expandingforce" -> if (field.terrain == Terrain.PSYCHIC && attacker.grounded) move.copy(target = "allAdjacentFoes") else move
    else -> move
}
