package app.pokihelp.core.domain.damage

import java.util.Locale

/** [chance] (0..1) to KO within [hits] hits. */
data class KoResult(val hits: Int, val chance: Double)

/** Within this of 1, a KO chance counts as certain: sums of many 1/16 steps can land a hair under 1.0 in doubles. */
const val SURE_KO = 1.0 - 1e-9

/**
 * Chance to KO within 1, 2 ... [maxUses] uses (cumulative), by dynamic programming over remaining HP. One use is every hit in
 * [hitRolls], each hit with its own 16 equally likely rolls. Sitrus heals floor(hp/4) once, after a hit (even mid-move) leaves
 * the target alive at HP <= floor(hp/2). Probabilities are doubles: exact for single hits (powers of 1/16), no overflow at 10 hits.
 */
fun koByUse(hitRolls: List<List<Int>>, hp: Int, maxUses: Int, sitrus: Boolean = false): List<Double> =
    koByUse(hitRolls, hitRolls, hp, hp, maxUses, sitrus, mapOf(hitRolls.size to 1.0))

/**
 * [koByUse] in full: the first use rolls [first], each later one [later] (no Multiscale, no resist berry); [counts] gives the chance
 * that a use lands exactly k of its hits (k = 0 is a miss), so a 2–5 hit move or accuracy spreads over several counts. The target
 * starts at [startHp] of [maxHp].
 */
fun koByUse(
    first: List<List<Int>>, later: List<List<Int>>, maxHp: Int, startHp: Int, maxUses: Int, sitrus: Boolean, counts: Map<Int, Double>,
    knockAt: Int? = null, sturdy: Boolean = false, sash: Boolean = false,
): List<Double> {
    require(first.isNotEmpty() && (first + later).all { it.size == 16 }) { "expected 16 rolls per hit" }
    require(maxUses >= 1) { "maxUses must be at least 1" }
    val total = counts.values.sum()
    // Remaining HP, Sitrus and Focus Sash still held, and whether a use has landed yet -> probability.
    var states = mapOf(KoState(startHp, sitrus, sash, landed = false) to 1.0)
    var ko = 0.0
    val out = ArrayList<Double>(maxUses)
    val hitsPerUse = first.size
    repeat(maxUses) {
        val ended = HashMap<KoState, Double>()
        var going = states
        var left = total // chance the use goes on to hit k+1
        for (k in 0..hitsPerUse) {
            val stop = (counts[k] ?: 0.0)
            if (stop > 0.0) {
                val f = if (left <= 0.0) 1.0 else (stop / left).coerceAtMost(1.0)
                // A use that landed a hit brings in the later rolls; a miss (k = 0) leaves the target as it was.
                going.forEach { (st, p) -> ended.merge(if (k > 0) st.copy(landed = true) else st, p * f, Double::plus) }
                going = going.mapValues { it.value * (1 - f) }
                left -= stop
            }
            if (k == hitsPerUse || left <= 1e-15) break
            val next = HashMap<KoState, Double>()
            for ((state, p) in going) {
                if (p == 0.0) continue
                // Until a use has landed, Multiscale and the resist berry still hold and a self-lowering move hasn't lowered.
                val rolls = (if (state.landed) later else first)[k]
                val q = p / rolls.size
                for (roll in rolls) {
                    var hpLeft = state.hp - roll
                    var berry = state.berry
                    var sashLeft = state.sash
                    // Sturdy and Focus Sash: a hit from full HP leaves 1 HP (the Sash is then used up).
                    if (hpLeft <= 0 && state.hp == maxHp && (sturdy || sashLeft)) { hpLeft = 1; sashLeft = false }
                    if (hpLeft <= 0) { ko += q; continue }
                    if (berry && hpLeft <= maxHp / 2) { hpLeft += maxHp / 4; berry = false }
                    // Knock Off takes the item after the hit (a Sitrus Berry that just triggered was eaten first).
                    if (k == knockAt) { berry = false; sashLeft = false }
                    next.merge(KoState(hpLeft, berry, sashLeft, state.landed), q, Double::plus)
                }
            }
            going = next
        }
        states = ended
        out += ko
    }
    return out
}

private data class KoState(val hp: Int, val berry: Boolean, val sash: Boolean, val landed: Boolean)

/** The odds of each landed-hit count once [accuracy] (percent; null never misses) is rolled: a miss is 0 hits. */
fun withAccuracy(counts: Map<Int, Double>, accuracy: Int?, multiAccuracy: Boolean): Map<Int, Double> {
    if (accuracy == null || accuracy >= 100) return counts
    val a = accuracy / 100.0
    if (multiAccuracy) {
        // Every hit rolls accuracy and the first miss ends the move (Triple Axel, Population Bomb).
        val n = counts.keys.max()
        return (0..n).associateWith { k -> if (k < n) Math.pow(a, k.toDouble()) * (1 - a) else Math.pow(a, n.toDouble()) }
    }
    return counts.mapValues { it.value * a } + (0 to 1 - a)
}

/** [koByUse] for a whole [MoveDamage]: its own first and later hits, hit odds, starting HP and (when [accuracy]) misses. */
fun MoveDamage.koByUse(maxUses: Int, sitrus: Boolean, accuracy: Boolean = false): List<Double> = koByUse(
    hits.map { it.rolls }, later.map { it.rolls }, defenderHp, startHp, minOf(maxUses, uses).coerceAtLeast(1),
    // A target already at half HP or less has eaten its Sitrus Berry.
    sitrus && startHp > defenderHp / 2,
    if (accuracy) withAccuracy(counts, this.accuracy, multiAccuracy) else counts,
    knockAt, sturdy, sash,
).let { it + List(maxUses - it.size) { _ -> it.last() } } // no more uses, no more chance

/** The first use count with a KO chance above 0, and that chance (certain within [SURE_KO]); null when none within [maxUses]. */
fun koChanceHits(hitRolls: List<List<Int>>, hp: Int, maxUses: Int = 4, sitrus: Boolean = false): KoResult? =
    koResultOf(koByUse(hitRolls, hp, maxUses, sitrus))

/** [koChanceHits] from a [koByUse] result already in hand. */
fun koResultOf(byUse: List<Double>): KoResult? {
    val i = byUse.indexOfFirst { it > 0.0 }
    if (i < 0) return null
    return KoResult(i + 1, if (byUse[i] >= SURE_KO) 1.0 else byUse[i])
}

/** [koChanceHits] for a one-hit move: [chance] (0..1) to KO within [maxHits] hits. */
fun koChance(rolls: List<Int>, hp: Int, maxHits: Int = 4, sitrus: Boolean = false): KoResult? {
    require(rolls.size == 16) { "expected 16 rolls, got ${rolls.size}" }
    require(maxHits in 1..15) { "maxHits must be 1..15" }
    return koChanceHits(listOf(rolls), hp, maxHits, sitrus)
}

fun verdict(ko: KoResult?, maxHits: Int = 4): String {
    if (ko == null) return "Not a KO within $maxHits hits"
    val n = if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"
    return if (ko.chance >= 1.0) "Guaranteed $n"
    // Clamp so a near-certain result never reads "100.0%" and a tiny one never reads "0.0%".
    else String.format(Locale.ROOT, "%.1f%% chance to %s", (ko.chance * 100).coerceIn(0.1, 99.9), n)
}

/** 14-bit badge text (handoff section 4): "OHKO", "2HKO", "7.8% 2HKO", or "Safe" when nothing KOs within the look-ahead (or immune). */
fun badgeText(ko: KoResult?): String {
    if (ko == null) return "Safe"
    val n = if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"
    return if (ko.chance >= 1.0) n
    else String.format(Locale.ROOT, "%.1f%% %s", (ko.chance * 100).coerceIn(0.1, 99.9), n)
}

/**
 * How a hit ends, in the fewest words (0.51): "OHKO", "7.8% 2HKO", "2HKO", then "3 hits" for a sure KO that takes three or more, "Survives",
 * or "Immune". With [uses] (a move that hits more than once) the count is of uses of the move: "4 uses".
 */
fun koWord(ko: KoResult?, uses: Boolean = false, immune: Boolean = false): String = when {
    immune -> "Immune"
    ko == null -> "Survives"
    ko.chance >= 1.0 && uses && ko.hits > 1 -> "${ko.hits} uses"
    ko.chance >= 1.0 && ko.hits > 2 -> "${ko.hits} hits"
    else -> badgeText(ko)
}

/** Badge style for a verdict: Guaranteed OHKO, Guaranteed nHKO, a % chance, or no KO. */
enum class VerdictKind { OHKO, GUARANTEED, CHANCE, SURVIVES }

fun verdictKind(ko: KoResult?): VerdictKind = when {
    ko == null -> VerdictKind.SURVIVES
    ko.chance < 1.0 -> VerdictKind.CHANCE
    ko.hits == 1 -> VerdictKind.OHKO
    else -> VerdictKind.GUARANTEED
}
