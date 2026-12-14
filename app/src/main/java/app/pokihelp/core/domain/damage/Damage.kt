package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier
import kotlinx.serialization.Serializable

enum class Weather { NONE, SUN, RAIN, SAND, SNOW }
enum class Terrain { NONE, GRASSY, ELECTRIC, PSYCHIC, MISTY }

data class Battler(
    val types: List<String>,
    val stats: Stats,                        // final level-50 stats (from statsAt50)
    val boosts: Map<Stat, Int> = emptyMap(), // -6..+6, e.g. Intimidate = ATK to -1
    val item: String? = null,                // item id, e.g. "lifeorb", "choiceband", "sitrusberry"
    val burned: Boolean = false,
    val grounded: Boolean = true,
)

@Serializable
data class Field(
    val doubles: Boolean = true,
    val weather: Weather = Weather.NONE,
    val terrain: Terrain = Terrain.NONE,
    val reflect: Boolean = false,
    val lightScreen: Boolean = false,
    val auroraVeil: Boolean = false,
    val helpingHand: Boolean = false,
    val friendGuard: Boolean = false,
    val crit: Boolean = false,
    val spreadHitsMultiple: Boolean = true, // doubles: does the spread move hit 2+ targets
)

data class DamageResult(
    val rolls: List<Int>, // 16 values, rolls 85..100 in order
    val defenderHp: Int,
    val effectiveness: Double,
) {
    val min: Int get() = rolls.min()
    val max: Int get() = rolls.max()
    val minPercent: Double get() = min * 100.0 / defenderHp
    val maxPercent: Double get() = max * 100.0 / defenderHp
}

/** +n = (2+n)/2, -n = 2/(2+n). */
fun stageMultiplier(stage: Int): Double =
    if (stage >= 0) (2 + stage) / 2.0 else 2.0 / (2 - stage)

private fun applyStage(stat: Int, stage: Int): Int {
    val s = stage.coerceIn(-6, 6)
    return if (s >= 0) stat * (2 + s) / 2 else stat * 2 / (2 - s)
}

/** Showdown's battle.modify: x * mod/4096, rounded half down. */
private fun modify(x: Int, mod4096: Int): Int = (x * mod4096 + 2047) / 4096

/** Showdown's chainModify: folds 4096-based modifiers into one. */
private fun chain(mods: List<Int>): Int = mods.fold(4096) { c, m -> (c * m + 2048) shr 12 }

private fun cap(type: String) = type.lowercase().replaceFirstChar { it.uppercase() }

/** Move targets that hit more than one Pokémon (spread moves). */
val SPREAD_TARGETS = setOf("allAdjacent", "allAdjacentFoes")

/**
 * Gen 9 damage, in Showdown's order (sim/battle-actions.ts getDamage + champions modifyDamage). Special moves (see
 * SpecialMoves.kt) pick other stats or change type and power. Moves with basePower 0 (Low Kick, Heavy Slam and other
 * weight- or HP-based moves) are not supported yet and return 0 damage.
 */
fun calcDamage(attacker: Battler, defender: Battler, dataMove: Move, field: Field, chart: TypeChart): DamageResult {
    val move = resolveMove(dataMove, attacker, defender, field)
    val hp = defender.stats.hp
    val type = cap(move.type)
    val attackerTypes = attacker.types.map(::cap)
    val defenderTypes = defender.types.map(::cap)
    val effectiveness = multiplier(chart, type, defenderTypes)
    if (move.category == "Status" || move.power <= 0 || effectiveness == 0.0) {
        return DamageResult(List(16) { 0 }, hp, effectiveness)
    }
    val physical = move.category == "Physical"

    // Attack and defense: stage first (floored), then stat modifiers. Body Press, Foul Play and Psyshock pick other stats.
    val atkStat = offenseStat(move)
    val defStat = defenseStat(move)
    val source = if (move.id in TARGET_ATTACK) defender else attacker
    var atkStage = source.boosts[atkStat] ?: 0
    var defStage = defender.boosts[defStat] ?: 0
    if (field.crit) {
        atkStage = maxOf(atkStage, 0)
        defStage = minOf(defStage, 0)
    }
    var a = applyStage(source.stats[atkStat], atkStage)
    // getDamage resets attackStat to atk/spa by category before the Modify event, so the user's Band also boosts Body Press and
    // Foul Play, and Def modifiers on a Body Press user (Snow, Eviolite) do not apply (sim/battle-actions.ts, Showdown 24c80ee).
    if (attacker.item == if (physical) "choiceband" else "choicespecs") a = modify(a, 6144)
    var d = applyStage(defender.stats[defStat], defStage)
    if (field.weather == Weather.SAND && defStat == Stat.SPD && "Rock" in defenderTypes) d = modify(d, 6144)
    if (field.weather == Weather.SNOW && defStat == Stat.DEF && "Ice" in defenderTypes) d = modify(d, 6144)

    // Base power modifiers, chained in Showdown's priority order: Helping Hand (10), terrain (6), the move's own (0).
    val bpMods = buildList {
        if (field.helpingHand) add(6144)
        if (attacker.grounded) when (field.terrain) {
            Terrain.GRASSY -> if (type == "Grass") add(5325)
            Terrain.ELECTRIC -> if (type == "Electric") add(5325)
            Terrain.PSYCHIC -> if (type == "Psychic") add(5325)
            else -> {}
        }
        if (defender.grounded) {
            if (field.terrain == Terrain.MISTY && type == "Dragon") add(2048)
            if (field.terrain == Terrain.GRASSY && move.id in setOf("earthquake", "bulldoze")) add(2048)
        }
        if (move.id == "facade" && attacker.burned) add(8192) // any status doubles it; Burn is the calc's only status
        if (move.id == "expandingforce" && field.terrain == Terrain.PSYCHIC && attacker.grounded) add(6144)
    }
    val bp = maxOf(1, modify(move.power, chain(bpMods)))

    var base = 22 * bp * a / d / 50 + 2
    if (field.doubles && field.spreadHitsMultiple && move.target in SPREAD_TARGETS) base = modify(base, 3072)
    val weatherMod = when {
        field.weather == Weather.SUN && type == "Fire" || field.weather == Weather.RAIN && type == "Water" -> 6144
        field.weather == Weather.SUN && type == "Water" || field.weather == Weather.RAIN && type == "Fire" -> 2048
        else -> 4096
    }
    base = modify(base, weatherMod)
    if (field.crit) base = base * 3 / 2 // Showdown truncates the crit multiplier, not pokeRound

    val screen = !field.crit && (field.auroraVeil || if (physical) field.reflect else field.lightScreen)
    val finalMod = chain(buildList {
        // Showdown / smogon-calc order: screen, Friend Guard, then Expert Belt or Life Orb
        if (screen) add(if (field.doubles) 2732 else 2048)
        if (field.friendGuard) add(3072)
        if (attacker.item == "expertbelt" && effectiveness > 1) add(4915)
        if (attacker.item == "lifeorb") add(5324)
    })
    val stab = type in attackerTypes

    val rolls = (85..100).map { r ->
        var x = base * r / 100
        if (stab) x = modify(x, 6144)
        x = (x * effectiveness).toInt() // powers of two: same as Showdown's repeated *2 or floor(/2)
        if (physical && attacker.burned && move.id != "facade") x = modify(x, 2048)
        x = modify(x, finalMod)
        maxOf(1, x)
    }
    return DamageResult(rolls, hp, effectiveness)
}

/** One use of a move: one [DamageResult] per hit (a single hit for ordinary moves). */
data class MoveDamage(val hits: List<DamageResult>) {
    val defenderHp: Int get() = hits.first().defenderHp
    val effectiveness: Double get() = hits.first().effectiveness
    val min: Int get() = hits.sumOf { it.min }
    val max: Int get() = hits.sumOf { it.max }
    val minPercent: Double get() = min * 100.0 / defenderHp
    val maxPercent: Double get() = max * 100.0 / defenderHp
    /** The first hit's 16 rolls: every roll of a one-hit move. */
    val rolls: List<Int> get() = hits.first().rolls
    /** Every hit has the same rolls, so the screen can list them once. */
    val sameHits: Boolean get() = hits.all { it.rolls == hits.first().rolls }
}

/** [move] as used: every hit through [calcDamage] at its own base power. [hits] null = the move's default count. */
fun calcMoveDamage(attacker: Battler, defender: Battler, move: Move, field: Field, chart: TypeChart, hits: Int? = null): MoveDamage =
    MoveDamage(hitPowers(move, hits).map { calcDamage(attacker, defender, move.copy(power = it), field, chart) })
