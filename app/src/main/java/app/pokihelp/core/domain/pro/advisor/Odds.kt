package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.withAccuracy

/**
 * One attack this turn as a damage distribution: [dist][d] = chance of exactly d damage (last index = that much or more); the mass
 * missing from 1 is "no damage" (a miss, it did not act, it protected). [multi]: several hits, which get past Focus Sash and Sturdy.
 * [holds]: the target's Focus Sash or Sturdy works against this attack (the calc's flags: the Sash still held, Sturdy not
 * ignored by Mold Breaker), keeping it at 1 HP from full.
 */
class Attack(val dist: DoubleArray, val multi: Boolean, val holds: Boolean = false) {
    fun scaled(by: Double): Attack = if (by == 1.0) this else Attack(DoubleArray(dist.size) { dist[it] * by }, multi, holds)
}

/** One use of [d] (accuracy counted) as a distribution capped at the target's max HP. A move that does nothing deals 0. */
fun useDist(d: MoveDamage): Attack {
    val cap = d.defenderHp
    val out = DoubleArray(cap + 1)
    if (d.effectiveness == 0.0) { out[0] = 1.0; return Attack(out, false, d.sturdy || d.sash) }
    val counts = withAccuracy(d.counts, d.accuracy, d.multiAccuracy)
    val total = counts.values.sum()
    for ((k, pk) in counts) {
        var conv = DoubleArray(cap + 1).also { it[0] = 1.0 }
        for (h in 0 until k) {
            val rolls = d.hits[minOf(h, d.hits.size - 1)].rolls
            val next = DoubleArray(cap + 1)
            for (x in conv.indices) {
                val p = conv[x]
                if (p == 0.0) continue
                val q = p / rolls.size
                for (r in rolls) next[minOf(cap, x + r)] += q
            }
            conv = next
        }
        for (x in conv.indices) out[x] += conv[x] * pk / total
    }
    return Attack(out, d.counts.keys.max() > 1, d.sturdy || d.sash)
}

/**
 * Chance the attacks, in order, KO a target at [startHp] of [maxHp]. Sitrus heals a quarter once when a hit leaves it alive at half
 * or less; an attack that [Attack.holds] (Focus Sash, Sturdy) leaves it at 1 HP when it is single-hit and taken at full HP.
 */
fun koChance(attacks: List<Attack>, startHp: Int, maxHp: Int, sitrus: Boolean): Double {
    if (maxHp <= 0) return 0.0
    var cur = Array(2) { DoubleArray(maxHp + 1) }
    cur[if (sitrus && startHp > maxHp / 2) 1 else 0][startHp.coerceIn(1, maxHp)] = 1.0
    var ko = 0.0
    for (a in attacks) {
        val mass = a.dist.sum()
        val next = Array(2) { DoubleArray(maxHp + 1) }
        for (berry in 0..1) for (hp in 1..maxHp) {
            val p = cur[berry][hp]
            if (p == 0.0) continue
            if (mass < 1.0) next[berry][hp] += p * (1.0 - mass)
            for (dmg in a.dist.indices) {
                val q = a.dist[dmg]
                if (q == 0.0) continue
                var left = hp - dmg
                var b = berry
                if (left <= 0 && dmg > 0 && a.holds && hp == maxHp && !a.multi) left = 1
                if (left <= 0) { ko += p * q; continue }
                if (b == 1 && left <= maxHp / 2) { left += maxHp / 4; b = 0 }
                next[b][minOf(maxHp, left)] += p * q
            }
        }
        cur = next
    }
    return ko.coerceIn(0.0, 1.0)
}

/** Expected min(1, damage / [hp]): the share of the target's current HP the attack takes (misses count as 0). */
fun progress(a: Attack, hp: Int): Double = a.dist.indices.sumOf { a.dist[it] * minOf(1.0, it.toDouble() / hp.coerceAtLeast(1)) }

/** Expected damage in HP. */
fun expected(a: Attack): Double = a.dist.indices.sumOf { a.dist[it] * it }
