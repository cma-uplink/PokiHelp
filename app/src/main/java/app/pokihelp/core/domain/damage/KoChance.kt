package app.pokihelp.core.domain.damage

import java.util.Locale

/** [chance] (0..1) to KO within [hits] hits. */
data class KoResult(val hits: Int, val chance: Double)

/**
 * Exact KO probability: counts every roll sequence (each roll 1/16) by dynamic programming
 * over remaining HP. Sitrus heals floor(hp/4) once, after a hit leaves the target alive at
 * HP <= floor(hp/2). Returns the smallest hit count with a chance above 0, or null.
 */
fun koChance(rolls: List<Int>, hp: Int, maxHits: Int = 4, sitrus: Boolean = false): KoResult? {
    require(rolls.size == 16) { "expected 16 rolls, got ${rolls.size}" }
    require(maxHits in 1..15) { "maxHits must be 1..15 so 16^maxHits fits in a Long" }
    // (remaining HP, berry still held) -> number of roll sequences that reach it
    var states = mapOf((hp to sitrus) to 1L)
    var total = 1L
    for (hits in 1..maxHits) {
        total *= rolls.size
        var kos = 0L
        val next = HashMap<Pair<Int, Boolean>, Long>()
        for ((state, count) in states) for (roll in rolls) {
            var left = state.first - roll
            var berry = state.second
            if (left <= 0) { kos += count; continue }
            if (berry && left <= hp / 2) { left += hp / 4; berry = false }
            next.merge(left to berry, count, Long::plus)
        }
        if (kos > 0) return KoResult(hits, kos.toDouble() / total)
        states = next
    }
    return null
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

/** Badge style for a verdict: Guaranteed OHKO, Guaranteed nHKO, a % chance, or no KO. */
enum class VerdictKind { OHKO, GUARANTEED, CHANCE, SURVIVES }

fun verdictKind(ko: KoResult?): VerdictKind = when {
    ko == null -> VerdictKind.SURVIVES
    ko.chance < 1.0 -> VerdictKind.CHANCE
    ko.hits == 1 -> VerdictKind.OHKO
    else -> VerdictKind.GUARANTEED
}
