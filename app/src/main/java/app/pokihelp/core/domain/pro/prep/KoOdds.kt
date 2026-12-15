package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defenderBattler
import kotlin.math.ceil

data class OddsHit(val attacker: Side, val field: Field, val accuracy: Double /* 0..1 */, val critRate: Double, val perHitAccuracy: Boolean)
data class EndOfTurn(val leftovers: Boolean, val grassyHeal: Boolean, val sandChip: Boolean)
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

/** Start HP from a percent: ceil(maxHp * percent / 100), at least 1. */
fun oddsStartHp(maxHp: Int, percent: Double): Int = ceil(maxHp * percent / 100.0).toInt().coerceIn(1, maxHp)

/** One hit as the DP needs it: normal and crit rolls for a first use (nothing landed yet) and a later one, and how many hits land. */
private class PreparedHit(
    val first: List<List<Int>>, val later: List<List<Int>>, val critFirst: List<List<Int>>, val critLater: List<List<Int>>,
    val counts: Map<Int, Double>, val accuracy: Double, val perHit: Boolean, val critRate: Double,
    val sturdy: Boolean, val sash: Boolean, val knockAt: Int?,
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

// State key: HP, then Sitrus held, Focus Sash held, and "nothing has landed yet" (first-use rolls: Multiscale, resist berries).
private fun key(hp: Int, berry: Boolean, sash: Boolean, fresh: Boolean) = (hp shl 3) or (if (berry) 4 else 0) or (if (sash) 2 else 0) or (if (fresh) 1 else 0)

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
            )
        }
    }
    val sitrus = input.defender.item == "sitrusberry" && startHp > maxHp / 2
    val sash = input.defender.item == "focussash"
    val chip = maxOf(1, maxHp / 16)
    val sandImmune = !takesSandChip(defenderBattler)
    val grounded = isGrounded(defenderBattler, defenderBattler.ability, defenderBattler.item)

    fun run(crits: Boolean, accuracy: Boolean): List<Double> {
        var states = hashMapOf(key(startHp, sitrus, sash, true) to 1.0)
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
                        // A use that landed a hit ends the "nothing landed yet" state.
                        going.forEach { (s, p) -> ended.merge(if (k > 0) s and 1.inv() else s, p * f, Double::plus) }
                        going = going.mapValues { it.value * (1 - f) }
                        left -= stop
                    }
                    if (k == n || left <= 1e-15) break
                    val next = HashMap<Int, Double>()
                    for ((s, p) in going) {
                        if (p == 0.0) continue
                        val hp = s shr 3
                        val fresh = s and 1 != 0
                        for ((rolls, w) in listOf((if (fresh) hit.first else hit.later)[k] to 1 - cr, (if (fresh) hit.critFirst else hit.critLater)[k] to cr)) {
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
                                next.merge(key(hpLeft, berry, sashLeft, fresh), q, Double::plus)
                            }
                        }
                    }
                    going = next
                }
                states = ended
            }
            // End of turn, in order: sand chip, Grassy Terrain, Leftovers. Sitrus eats after the chip when it leaves half HP or less.
            val end = turn.end
            if (end.sandChip && !sandImmune || end.grassyHeal && grounded || end.leftovers) {
                val after = HashMap<Int, Double>()
                for ((s, p) in states) {
                    var hp = s shr 3
                    var berry = s and 4 != 0
                    if (end.sandChip && !sandImmune) {
                        hp -= chip
                        if (hp <= 0) { ko += p; continue }
                        if (berry && hp <= maxHp / 2) { hp += maxHp / 4; berry = false }
                    }
                    if (end.grassyHeal && grounded) hp = minOf(maxHp, hp + chip)
                    if (end.leftovers) hp = minOf(maxHp, hp + chip)
                    after.merge(key(hp, berry, s and 2 != 0, s and 1 != 0), p, Double::plus)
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
