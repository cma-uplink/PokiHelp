package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.damage.MoveDamage
import java.util.Locale

/** "46.5–55.4%": one decimal each, en dash. */
fun formatRange(minPercent: Double, maxPercent: Double): String =
    String.format(Locale.ROOT, "%.1f–%.1f%%", minPercent, maxPercent)

/** "Garchomp Earthquake → Incineroar": sentence case, the names as the game writes them (B16). */
fun headline(attacker: String, move: String, defender: String): String =
    "$attacker $move → $defender"

/** HP bar as fractions of max HP from the left: [0, safe) is left even after the top roll; [safe, rollEnd) is the roll range. */
data class HpSegments(val safe: Double, val rollEnd: Double)

fun hpSegments(min: Int, max: Int, hp: Int, current: Int = hp): HpSegments =
    HpSegments(((current - max).toDouble() / hp).coerceIn(0.0, 1.0), ((current - min).toDouble() / hp).coerceIn(0.0, 1.0))

/** The result card's bar: what is left of the target's current HP, not its full HP. Sturdy or a Sash on a one-hit move leaves 1 HP. */
fun hpSegments(r: MoveDamage): HpSegments {
    val cap = if (r.holdsOn && r.hits.size == 1) r.startHp - 1 else Int.MAX_VALUE
    return hpSegments(minOf(r.min, cap), minOf(r.max, cap), r.defenderHp, r.startHp)
}

/**
 * The bar while the headline % counts (item 12): only the damage shown so far ([shownMin]..[shownMax] % of max HP) is taken
 * off, so the bar empties with the number and both land together on [seg]. [top] is the HP the target started at, as a fraction.
 */
fun hpSegmentsShown(seg: HpSegments, top: Double, finalMin: Double, finalMax: Double, shownMin: Double, shownMax: Double): HpSegments {
    val safe = (seg.safe + (finalMax - shownMax) / 100.0).coerceIn(0.0, top)
    return HpSegments(safe, (seg.rollEnd + (finalMin - shownMin) / 100.0).coerceIn(safe, maxOf(safe, top)))
}

/** "44.6% to 53.5%" of HP left after the hit; an end held at 1 HP by Sturdy or a Sash reads "1 HP", never "0%". */
fun hpLeftText(r: MoveDamage): String {
    val seg = hpSegments(r)
    fun end(f: Double) = if (r.holdsOn && Math.round(f * r.defenderHp) == 1L) "1 HP" else formatPercent(f * 100)
    val (a, b) = end(seg.safe) to end(seg.rollEnd)
    return if (a == b) a else "$a to $b"
}

/** "90–108 HP left", "0 HP left": the same in points. */
fun hpLeftWords(r: MoveDamage): String {
    val seg = hpSegments(r)
    val (a, b) = Math.round(seg.safe * r.defenderHp) to Math.round(seg.rollEnd * r.defenderHp)
    return if (a == b) "$a HP left" else "$a–$b HP left"
}

// Density pass: the headline reads as a figure in a pro tool, not a poster (was 44 / 32 / 28 / 22).
// Type scale pass (2026-12-22): one more step down (was 32 / 18 / 28 / 22).
const val PERCENT_BIG = 28
const val PERCENT_SMALL = 16
/** Headline size on Compact phones: the design's numberHero, one step under [PERCENT_BIG]. */
const val PERCENT_COMPACT = 24
/** Headline size on narrow windows (under 360dp): one more step down. */
const val PERCENT_NARROW = 20

/** [big] (28sp, or 24sp on Compact) when the big text fits the available width (px), else 16sp. */
fun pickPercentSize(bigWidthPx: Int, availablePx: Int, big: Int = PERCENT_BIG): Int = if (bigWidthPx <= availablePx) big else PERCENT_SMALL
