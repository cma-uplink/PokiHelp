package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defenderBattler
import kotlin.math.ceil

data class OddsHit(val attacker: Side, val field: Field, val accuracy: Double /* 0..1 */, val critRate: Double, val perHitAccuracy: Boolean)
/** What happens at the end of a turn. [badPoison]: Toxic, 1/16 more each turn, counted from the first turn here. */
data class EndOfTurn(
    val leftovers: Boolean, val grassyHeal: Boolean, val sandChip: Boolean,
    val leechSeed: Boolean = false, val poison: Boolean = false, val badPoison: Boolean = false, val burn: Boolean = false,
)
data class OddsTurn(val hits: List<OddsHit>, val end: EndOfTurn)
data class OddsInput(val defender: Side, val startHpPercent: Double, val turns: List<OddsTurn>, val countCrits: Boolean, val countAccuracy: Boolean)
data class KoOdds(val byTurn: List<Double>, val noCrits: List<Double>, val alwaysHit: List<Double>)

/** Moves one crit stage up (1/8 instead of 1/24): Showdown's critRatio 2 moves (spec 6.5's table plus Razor Wind and Sky Attack). */
val HIGH_CRIT_MOVES = setOf(
    "aircutter", "aquacutter", "attackorder", "blazekick", "crabhammer", "crosschop", "crosspoison", "drillrun", "esperwing",
    "ivycudgel", "karatechop", "leafblade", "nightslash", "poisontail", "psychocut", "razorleaf", "shadowclaw", "slash",
    "snipeshot", "spacialrend", "stoneedge", "triplearrows", "aeroblast", "razorwind", "skyattack",
)

/**
 * Gen 9 crit chance: stage 0 1/24, +1 1/8, +2 1/2, +3 always. High-crit moves, Scope Lens / Razor Claw and Super Luck add a
 * stage; moves the data marks willCrit (Flower Trick, Wicked Blow, Surging Strikes, Frost Breath, Storm Throw) always crit.
 */
fun critRate(data: GameData, moveId: String, item: String?, ability: String?): Double {
    if (data.movesById[moveId]?.willCrit == true) return 1.0
    val stage = listOf(moveId in HIGH_CRIT_MOVES, item == "scopelens" || item == "razorclaw", ability == "superluck").count { it }
    return when (stage) { 0 -> 1.0 / 24; 1 -> 1.0 / 8; 2 -> 0.5; else -> 1.0 }
}

/**
 * [attacker]'s move as a KO-odds hit on [defender]: its final accuracy (abilities and items counted by the calc) and crit rate
 * (none into Battle Armor or Shell Armor unless the attacker has Mold Breaker, as the calc). Null when it has no damaging move.
 */
fun oddsHit(data: GameData, attacker: Side, defender: Side, field: Field): OddsHit? {
    val moveId = attacker.moveId ?: return null
    val md = damageOf(data, CalcInputs(attacker, defender, field))
    val ability = abilityOf(attacker, data.speciesById.getValue(attacker.speciesId))
    val armored = abilityOf(defender, data.speciesById.getValue(defender.speciesId)) in setOf("battlearmor", "shellarmor") && ability !in MOLD_BREAKERS
    return OddsHit(attacker, field, (md.accuracy ?: 100).coerceIn(0, 100) / 100.0, if (armored) 0.0 else critRate(data, moveId, attacker.item, ability), md.multiAccuracy)
}

/** Sand chips [b] unless it is Rock, Ground or Steel, or Magic Guard, Overcoat, Sand Force, Sand Rush, Sand Veil or Safety Goggles protect it. */
fun takesSandChip(b: Battler): Boolean =
    b.types.none { it.equals("Rock", true) || it.equals("Ground", true) || it.equals("Steel", true) } &&
        b.ability !in setOf("magicguard", "overcoat", "sandforce", "sandrush", "sandveil") && b.item != "safetygoggles"

/** Leech Seed takes HP from [b] unless it is a Grass type or has Magic Guard. */
fun takesLeechSeed(b: Battler): Boolean = b.types.none { it.equals("Grass", true) } && b.ability != "magicguard"

/** Poison takes HP from [b]: it can be poisoned, and has neither Magic Guard nor Poison Heal. */
fun takesPoison(b: Battler): Boolean = StatusRules.allowed(Status.POISON, b.types, b.ability) && b.ability != "magicguard" && b.ability != "poisonheal"

/** A burn takes HP from [b]: it can be burned and has no Magic Guard. */
fun takesBurn(b: Battler): Boolean = StatusRules.allowed(Status.BURN, b.types, b.ability) && b.ability != "magicguard"

/**
 * The HP changes of one end of turn on [b], in Showdown's order: sand, Grassy Terrain, Leftovers, Leech Seed, poison, burn. Damage is
 * negative; nothing that has no effect on [b] is listed. [turn] counts from 0 (Toxic grows with it).
 */
internal fun endOfTurnSteps(b: Battler, end: EndOfTurn, turn: Int): List<Int> {
    val max = b.stats.hp
    val sixteenth = maxOf(1, max / 16)
    val eighth = maxOf(1, max / 8)
    val poisoned = end.poison || end.badPoison
    return buildList {
        if (end.sandChip && takesSandChip(b)) add(-sixteenth)
        if (end.grassyHeal && isGrounded(b, b.ability, b.item)) add(sixteenth)
        if (end.leftovers) add(sixteenth)
        if (end.leechSeed && takesLeechSeed(b)) add(-eighth)
        if (poisoned && b.ability == "poisonheal" && StatusRules.allowed(Status.POISON, b.types, b.ability)) add(eighth)
        if (poisoned && takesPoison(b)) add(if (end.badPoison) -sixteenth * (turn + 1) else -eighth)
        if (end.burn && takesBurn(b)) add(-if (b.ability == "heatproof") maxOf(1, max / 32) else sixteenth)
    }
}

/** Start HP from a percent: ceil(maxHp * percent / 100), at least 1. */
fun oddsStartHp(maxHp: Int, percent: Double): Int = ceil(maxHp * percent / 100.0).toInt().coerceIn(1, maxHp)

/** One hit as the DP needs it: normal and crit rolls for a first use (nothing landed yet) and a later one, and how many hits land. */
private class PreparedHit(
    val first: List<List<Int>>, val later: List<List<Int>>, val critFirst: List<List<Int>>, val critLater: List<List<Int>>,
    val counts: Map<Int, Double>, val accuracy: Double, val perHit: Boolean, val critRate: Double,
    val sturdy: Boolean, val sash: Boolean, val knockAt: Int?,
    /** First-use rolls on a target someone else already hit (no Multiscale, attacker untouched), normal and crit. */
    val struck: List<List<Int>> = first, val critStruck: List<List<Int>> = critFirst,
    /** Which attacker this is (its bit in the DP state): only its own landed use brings in its [later] rolls. */
    val who: Int = 0,
) {
    /** Landed-hit odds once accuracy [a] is rolled; a miss is 0 hits. Per-hit accuracy: the first miss ends the move. */
    fun landed(a: Double): Map<Int, Double> {
        if (a >= 1.0) return counts
        if (perHit) {
            val n = counts.keys.max()
            return (0..n).associateWith { k -> if (k < n) Math.pow(a, k.toDouble()) * (1 - a) else Math.pow(a, n.toDouble()) }
        }
        return counts.mapValues { it.value * a } + (0 to 1 - a)
    }
}

/** Attackers with their own "has landed" bit in the DP state; more share the last bit (no screen offers that many). */
private const val MAX_ATTACKER_BITS = 16

/**
 * DP state key, from the low bits: "nothing has landed yet" (first-use rolls: Multiscale, resist berries), Focus Sash held,
 * Sitrus held, one "this attacker has landed" bit per attacker (its later rolls: self drops, used Gem), then HP.
 */
private class StateKey(attackers: Int) {
    private val bits = attackers.coerceIn(1, MAX_ATTACKER_BITS)
    private val hpShift = 3 + bits
    private val maskBits = ((1 shl bits) - 1) shl 3
    fun of(hp: Int, berry: Boolean, sash: Boolean, fresh: Boolean, landed: Int) =
        (hp shl hpShift) or landed or (if (berry) 4 else 0) or (if (sash) 2 else 0) or (if (fresh) 1 else 0)
    fun hp(s: Int) = s shr hpShift
    fun landed(s: Int) = s and maskBits
    fun bit(who: Int) = 1 shl (3 + who.coerceAtMost(bits - 1))
}

/**
 * KO chance by the end of each turn (spec 6.5): a DP over remaining HP like [app.pokihelp.core.domain.damage.koByUse], with miss
 * and crit mixtures over the calc's own 16 rolls and end-of-turn chip and healing. [checkCancel] runs before every hit.
 */
fun koOdds(data: GameData, input: OddsInput, checkCancel: () -> Unit = {}): KoOdds {
    val defenderBattler = defenderBattler(data, input.defender)
    val maxHp = defenderBattler.stats.hp
    val startHp = oddsStartHp(maxHp, input.startHpPercent)
    // The damage path sees the start HP (Multiscale, HP-based power); the DP then tracks the HP exactly.
    val defender = input.defender.copy(hpPercent = ceil(input.startHpPercent).toInt().coerceIn(1, 100))
    // The same side (Pokémon, set and move) in several hits or turns is one attacker: its later rolls follow its own landed use.
    val attackers = input.turns.flatMap { t -> t.hits.map { it.attacker } }.distinct()
    val sk = StateKey(attackers.size)
    val turns = input.turns.map { t ->
        t.hits.map { h ->
            checkCancel()
            // A side with no damaging move (Ditto) does nothing: a sure "0 hits".
            if (h.attacker.moveId == null) return@map PreparedHit(listOf(List(16) { 0 }), listOf(List(16) { 0 }), listOf(List(16) { 0 }), listOf(List(16) { 0 }), mapOf(0 to 1.0), 1.0, false, 0.0, false, false, null)
            val normal = damageOf(data, CalcInputs(h.attacker, defender, h.field))
            val crit = if (h.critRate > 0.0) damageOf(data, CalcInputs(h.attacker, defender, h.field.copy(crit = true))) else normal
            val blocked = normal.effectiveness == 0.0
            PreparedHit(
                normal.hits.map { it.rolls }, normal.later.map { it.rolls }, crit.hits.map { it.rolls }, crit.later.map { it.rolls },
                if (blocked) mapOf(0 to 1.0) else normal.counts, h.accuracy, h.perHitAccuracy, h.critRate,
                normal.sturdy, normal.sash, normal.knockAt,
                normal.struck.map { it.rolls }, crit.struck.map { it.rolls }, attackers.indexOf(h.attacker),
            )
        }
    }
    val sitrus = input.defender.item == "sitrusberry" && startHp > maxHp / 2
    val sash = input.defender.item == "focussash"

    fun run(crits: Boolean, accuracy: Boolean): List<Double> {
        var states = hashMapOf(sk.of(startHp, sitrus, sash, fresh = true, landed = 0) to 1.0)
        var ko = 0.0
        val out = ArrayList<Double>(turns.size)
        input.turns.forEachIndexed { t, turn ->
            for (hit in turns[t]) {
                checkCancel()
                val counts = hit.landed(if (accuracy) hit.accuracy else 1.0)
                val cr = if (crits) hit.critRate else 0.0
                val n = hit.first.size
                val ended = HashMap<Int, Double>()
                var going: Map<Int, Double> = states
                var left = counts.values.sum()
                for (k in 0..n) {
                    val stop = counts[k] ?: 0.0
                    if (stop > 0.0) {
                        val f = if (left <= 0.0) 1.0 else (stop / left).coerceAtMost(1.0)
                        // A use that landed a hit ends the "nothing landed yet" state and marks this attacker as having landed.
                        val mine = sk.bit(hit.who)
                        going.forEach { (s, p) -> ended.merge(if (k > 0) (s and 1.inv()) or mine else s, p * f, Double::plus) }
                        going = going.mapValues { it.value * (1 - f) }
                        left -= stop
                    }
                    if (k == n || left <= 1e-15) break
                    val next = HashMap<Int, Double>()
                    for ((s, p) in going) {
                        if (p == 0.0) continue
                        val hp = sk.hp(s)
                        val fresh = s and 1 != 0
                        val landed = sk.landed(s)
                        // Nothing landed yet: first rolls. This attacker landed before: its later rolls (self drop, Gem used).
                        // Only others landed: struck rolls (Multiscale gone, this attacker untouched).
                        val (normalRolls, critRolls) = when {
                            fresh -> hit.first to hit.critFirst
                            landed and sk.bit(hit.who) != 0 -> hit.later to hit.critLater
                            else -> hit.struck to hit.critStruck
                        }
                        for ((rolls, w) in listOf(normalRolls[k] to 1 - cr, critRolls[k] to cr)) {
                            if (w <= 0.0) continue
                            val q = p * w / rolls.size
                            for (roll in rolls) {
                                var hpLeft = hp - roll
                                var berry = s and 4 != 0
                                var sashLeft = s and 2 != 0
                                if (hpLeft <= 0 && hp == maxHp && (hit.sturdy || sashLeft)) { hpLeft = 1; sashLeft = false }
                                if (hpLeft <= 0) { ko += q; continue }
                                if (berry && hpLeft <= maxHp / 2) { hpLeft += maxHp / 4; berry = false }
                                if (k == hit.knockAt) { berry = false; sashLeft = false }
                                next.merge(sk.of(hpLeft, berry, sashLeft, fresh, landed), q, Double::plus)
                            }
                        }
                    }
                    going = next
                }
                states = ended
            }
            // End of turn, in order. Sitrus is eaten after damage that leaves half HP or less.
            val steps = endOfTurnSteps(defenderBattler, turn.end, t)
            if (steps.isNotEmpty()) {
                val after = HashMap<Int, Double>()
                states@ for ((s, p) in states) {
                    var hp = sk.hp(s)
                    var berry = s and 4 != 0
                    for (step in steps) {
                        hp = minOf(maxHp, hp + step)
                        if (hp <= 0) { ko += p; continue@states }
                        if (step < 0 && berry && hp <= maxHp / 2) { hp += maxHp / 4; berry = false }
                    }
                    after.merge(sk.of(hp, berry, s and 2 != 0, s and 1 != 0, sk.landed(s)), p, Double::plus)
                }
                states = after
            }
            out += ko.coerceAtMost(1.0)
        }
        return out
    }
    return KoOdds(
        byTurn = run(input.countCrits, input.countAccuracy),
        noCrits = run(false, input.countAccuracy),
        alwaysHit = run(input.countCrits, false),
    )
}
