package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import kotlin.math.roundToInt

/*
 * The guided build's step lines in battle terms (guided spec G1): one line each, every claim from the calc against live sets.
 *   "OHKOs 3 of the top 20: Kingambit (Earth Power), Gholdengo (Heat Wave), Incineroar"
 *   "Water ×4: 5 of the top 20 carry it · Basculegion Wave Crash: OHKO · Pelipper Weather Ball: OHKO +3"
 *   "No super-effective hit on Kingambit (Fighting or Ground would)"
 */

/** Foes named in one line at most; the rest read "+N". */
const val GUIDED_NAMES = 4

private fun hitWords(hits: Int?, percent: Double): String = when (hits) {
    1 -> "OHKO"
    2 -> "2HKO"
    else -> "${percent.roundToInt()}%"
}

private fun names(items: List<String>): String =
    if (items.size <= GUIDED_NAMES) items.joinToString(", ") else items.take(GUIDED_NAMES).joinToString(", ") + " +${items.size - GUIDED_NAMES}"

/** Step 2's lines: the attacking types, then OHKOs, 2HKOs, super-effective hits, and who walls it. */
fun guidedCoverLines(c: AnchorCover): List<Reason> = buildList {
    val n = c.hits.size
    if (c.attacks.isNotEmpty()) add(Reason("cover:attacks", "Attacks: " + c.attacks.joinToString(" · ") { (t, ms) -> "$t (${ms.joinToString(", ") { it.name }})" }))
    fun named(l: List<AnchorHit>, withMove: Boolean) = names(l.mapIndexed { i, h -> if (withMove && i == 0 || withMove && l.map { it.move.id }.distinct().size > 1) "${h.foe.name} (${h.move.name})" else h.foe.name })
    if (c.ohko.isNotEmpty()) add(Reason("cover:ohko", "OHKOs ${c.ohko.size} of the top $n: ${named(c.ohko, true)}", 0.0, Tone.GOOD))
    if (c.twoHko.isNotEmpty()) add(Reason("cover:2hko", "2HKOs ${c.twoHko.size}: ${named(c.twoHko, true)}", 0.0, Tone.GOOD))
    if (c.superEffective.isNotEmpty()) add(Reason("cover:se", "Super effective on ${c.superEffective.size} more: ${named(c.superEffective, true)}", 0.0, Tone.GOOD))
    if (c.walls.isNotEmpty()) add(Reason("cover:walls", "Walls it: " + names(c.walls.map { h -> if (h.percent <= 0.0) "${h.foe.name} (immune)" else "${h.foe.name} (${h.move.name} ${h.percent.roundToInt()}%)" }), 0.0, Tone.WARN))
}

/** "×4", "×2", "×0.5" as players write a multiplier. */
private fun times(x: Double): String = "×" + if (x == x.roundToInt().toDouble()) "${x.roundToInt()}" else "$x"

/** Step 3's lines: each weak type with how many Top N foes carry such an attack and what the heaviest ones do. */
fun guidedWeakLines(spots: List<WeakSpot>, topN: Int? = null): List<Reason> = spots.map { s ->
    val top = topN?.let { "the top $it" } ?: "the top"
    if (s.hits.isEmpty()) Reason("weak:${s.type}", "${s.type} ${times(s.multiplier)}: no foe in $top carries it", 0.0, Tone.INFO)
    else {
        val shown = s.hits.take(2).joinToString(" · ") { "${it.threat.member.name} ${typedMoveName(it.threat.member.ability, it.attack)}: ${hitWords(it.hits, it.percent)}" }
        val more = if (s.hits.size > 2) " +${s.hits.size - 2}" else ""
        val tone = if (s.hits.any { it.threatens }) Tone.BAD else Tone.WARN
        Reason("weak:${s.type}", "${s.type} ${times(s.multiplier)}: ${s.hits.size} of $top carry it · $shown$more", 0.0, tone)
    }
}

/** Step 5's lines: each open switch-in hole once per attack, then each foe with no super-effective hit; one good line when nothing is open. */
fun guidedNeedLines(data: GameData, n: GuidedNeeds): List<Reason> {
    val holes = n.switchHoles.groupBy { it.threat.member.id to it.attack.id }.values.map { it.first() }
        .sortedByDescending { it.threat.weight }.map { Reason("need:switch:${it.threat.member.id}:${it.attack.id}", switchHoleLine(it), 0.0, Tone.BAD) }
    val gaps = n.answerGaps.map { Reason("need:hit:${it.foe.id}", answerGapLine(it), 0.0, Tone.WARN) }
    return (holes + gaps).ifEmpty { listOf(Reason("need:none", NOTHING_OPEN, 0.0, Tone.GOOD)) }
}

const val NOTHING_OPEN = "Every top attack has a switch-in and every top foe takes a super-effective hit"
