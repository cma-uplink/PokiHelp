package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.coverageSentence
import app.pokihelp.feature.teams.legalSp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The team score (spec 5.4): eleven parts plus the Mega penalty, every part with its reasons. Reason points are what the line
 * costs (negative) or adds over a neutral base (Weather and terrain); GOOD summary lines carry 0, so [diffReasons] reports a
 * fix once, as "Adds Fake Out" or "Fixes: …". Keys carry the level ("threat:garchomp:1", "weak:Ground:2") so a change of level is a new fact.
 * [explain] false skips every reason string: the search scores thousands of teams.
 */
class TeamScorer(private val data: GameData, private val doubles: Boolean, private val threats: List<Member>) {
    private val hasThreats = threats.isNotEmpty()
    fun max(part: Part): Double = partMax(part, doubles, hasThreats)

    fun score(members: List<Member>, explain: Boolean = true): TeamScore {
        val n = members.size
        if (n == 0) {
            val parts = Part.entries.filter { max(it) > 0 }.map { PartScore(it, 0.0, max(it), listOf(Reason("empty", "Add Pokémon to score this"))) }
            return TeamScore(0.0, parts, null, 0)
        }
        val parts = ArrayList<PartScore>(12)
        fun part(p: Part, block: (Double, MutableList<Reason>?) -> Double) {
            val m = max(p)
            if (m <= 0.0) return
            val r = if (explain) ArrayList<Reason>() else null
            val points = block(m, r).coerceIn(0.0, m)
            parts += PartScore(p, points, m, r?.sortedBy { it.points } ?: emptyList())
        }
        part(Part.TYPE_BALANCE) { m, r -> typeBalance(members, m, r) }
        part(Part.COVERAGE) { m, r -> coverage(members, m, r) }
        part(Part.THREATS) { m, r -> threatPart(members, m, r) }
        part(Part.SPEED_CONTROL) { m, r -> speedControl(members, m, r) }
        part(Part.FAKE_OUT) { m, r -> rolePart(members, m, r, Role.FAKE_OUT, "fakeout", "Fake Out") }
        part(Part.INTIMIDATE) { m, r -> rolePart(members, m, r, Role.INTIMIDATE, "intimidate", "Intimidate") }
        part(Part.REDIRECTION) { m, r -> redirection(members, m, r) }
        part(Part.PROTECT) { m, r -> protect(members, m, r) }
        part(Part.SPREAD) { m, r -> spread(members, m, r) }
        part(Part.FIELD) { m, r -> field(members, m, r) }
        part(Part.POWER) { m, r -> power(members, m, r) }
        val total = parts.sumOf { it.points }.coerceIn(0.0, 100.0)
        return TeamScore(total, parts, gradeOf(total, n), n)
    }

    private fun names(ms: List<Member>) = ms.joinToString(", ") { it.name }

    /** Spec 5.4 per attacking type: weak weight minus answer weight, and how many members are weak. */
    fun typeNet(ms: List<Member>, t: Int): Pair<Double, Int> {
        var weak = 0.0
        var answers = 0.0
        var weakCount = 0
        for (m in ms) {
            val x = m.takes[t]
            when {
                x >= 4.0 -> { weak += 2; weakCount++ }
                x > 1.0 -> { weak += 1; weakCount++ }
                x == 0.0 -> answers += 1.0
                x <= 0.25 -> answers += 0.75
                x < 1.0 -> answers += 0.5
            }
        }
        return (weak - answers) to weakCount
    }

    /** The type-balance penalty for type index [t]: max(0, net) plus 1 when 3 or more members are weak. */
    fun typePenalty(ms: List<Member>, t: Int): Double {
        val (net, weakCount) = typeNet(ms, t)
        return maxOf(0.0, net) + if (weakCount >= 3) 1.0 else 0.0
    }

    fun typePenalty(ms: List<Member>): Double = ALL_TYPES.indices.sumOf { typePenalty(ms, it) }

    private fun typeBalance(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        var sum = 0.0
        for (t in ALL_TYPES.indices) {
            val penalty = typePenalty(ms, t)
            if (penalty > 0) {
                sum += penalty
                r?.add(Reason("weak:${ALL_TYPES[t]}:$penalty", typeLine(ms, t), -max / TYPE_POINTS * penalty, Tone.BAD))
            }
        }
        if (sum == 0.0) r?.add(Reason("weak:none", "No shared weak spot", 0.0, Tone.GOOD))
        return maxOf(0.0, max - max / TYPE_POINTS * sum)
    }

    /** "Ground: 3 weak, 1 immune (Levitate)", in [countWords] style. */
    fun typeLine(ms: List<Member>, t: Int): String {
        val immuneBy = ms.filter { it.typeOnly[t] > 0.0 && it.takes[t] == 0.0 }.mapNotNull { m -> m.ability?.let { data.abilitiesById[it]?.name ?: it } }.distinct()
        val cov = TypeCoverage(
            ALL_TYPES[t], ms.count { it.takes[t] > 1.0 }, ms.count { it.takes[t] > 0.0 && it.takes[t] < 1.0 }, ms.count { it.takes[t] == 0.0 }, immuneBy,
        )
        return coverageSentence(cov)
    }

    private fun coverage(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val attackers = ms.filter { it.offense.isNotEmpty() }
        if (attackers.isEmpty()) {
            r?.add(Reason("gap:all", "No damaging moves yet", -max, Tone.BAD))
            return 0.0
        }
        var sum = 0.0
        for (t in ALL_TYPES.indices) {
            val best = attackers.maxOf { it.offense[t] }
            when {
                best > 1.0 -> sum += 1.0
                best >= 1.0 -> { sum += 0.5; r?.add(Reason("gap:${ALL_TYPES[t]}", "Nothing hits ${ALL_TYPES[t]} super-effectively", -max / 18 * 0.5, Tone.WARN)) }
                else -> r?.add(Reason("resisted:${ALL_TYPES[t]}", "Every move is resisted by ${ALL_TYPES[t]}", -max / 18, Tone.BAD))
            }
        }
        if (sum == ALL_TYPES.size.toDouble()) r?.add(Reason("gap:none", "Your moves hit every type super-effectively", 0.0, Tone.GOOD))
        return max * sum / ALL_TYPES.size
    }

    private fun threatPart(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val t = threats.size
        var sum = 0.0
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val cells = ms.map { it.cellsOn(ms, tr, doubles) }
        for (k in threats.indices) {
            var answers = 0.0
            for (c in cells) answers += c.getOrElse(k) { 0.0 }
            val s = answerLevel(answers)
            sum += s
            if (r == null) continue
            val threat = threats[k]
            val who = ms.filterIndexed { i, _ -> cells[i].getOrElse(k) { 0.0 } > 0.0 }
            when (s) {
                0.0 -> r += Reason("threat:${threat.id}:0", "No answer to ${threat.name}", -max / t, Tone.BAD)
                1.0 -> r += Reason("threat:${threat.id}:ok", "Handled: ${threat.name} (${who.size} answers)", 0.0, Tone.GOOD)
                else -> r += Reason(
                    "threat:${threat.id}:1",
                    if (who.size == 1) "One answer to ${threat.name}: ${who[0].name}" else "Thin answers to ${threat.name}: ${names(who)} (speed ties)",
                    -max / t * (1 - s), Tone.WARN,
                )
            }
        }
        return max * sum / t
    }

    /**
     * A member's best speed-control credit among the sources that help [plan] ([SpeedPlan.counts]); Trick Room counts 1.0 only
     * with [slow] 2 or more.
     */
    fun speedCredit(m: Member, slow: Int, plan: SpeedPlan = SpeedPlan.NONE): Pair<SpeedSource, Double>? =
        m.speedSources.filter(plan::counts).map { it to if (it.trickRoom) (if (slow >= 2) it.credit else it.credit / 2) else it.credit }.maxByOrNull { it.second }

    /**
     * 0..1: the best source counts [ONE_SOURCE] of its credit and a second adds half of its own. Only sources that help [plan] count
     * (spec 2026-12-24): on a Trick Room team Icy Wind or Tailwind earns nothing, a second Trick Room setter is the backup.
     */
    fun speedScore(ms: List<Member>, plan: SpeedPlan = speedPlan(ms)): Double {
        val slow = ms.count { it.slow }
        val credits = ms.mapNotNull { speedCredit(it, slow, plan)?.second }.sortedDescending()
        if (credits.isEmpty()) return if (ms.count { it.stats.spe >= 150 } >= 3) 0.5 else 0.0
        // One source alone is three quarters: Taunt, Fake Out or a knockout stops it. A second way brings it to full.
        return minOf(1.0, ONE_SOURCE * credits[0] + 0.5 * credits.getOrElse(1) { 0.0 })
    }

    private fun speedControl(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val plan = speedPlan(ms)
        val s = speedScore(ms, plan)
        if (r == null) return max * s
        val slow = ms.count { it.slow }
        val sources = ms.mapNotNull { m -> speedCredit(m, slow, plan)?.let { m to it } }
        sources.forEach { (m, c) -> r += Reason("speed:${c.first.label}:${m.id}", "${c.first.label}: ${m.name}", 0.0, Tone.GOOD) }
        if (plan == SpeedPlan.TRICK_ROOM) ms.forEach { m ->
            m.speedSources.firstOrNull { !it.trickRoom }?.let { r += Reason("speed:against:${m.id}", "${it.label}: ${m.name}, no help under Trick Room", 0.0, Tone.INFO) }
        }
        when {
            sources.isEmpty() && s > 0 -> r += Reason("speed:fast", "No speed control, but 3 fast members", -max * (1 - s), Tone.WARN)
            sources.isEmpty() -> r += Reason("speed:none", "No speed control", -max, Tone.BAD)
            s < 1.0 -> {
                val tr = sources.maxBy { it.second.second }.second.first.trickRoom && slow < 2
                val text = when {
                    tr -> if (slow == 0) "Trick Room with no slow members" else "Trick Room with only $slow slow member${if (slow == 1) "" else "s"}"
                    sources.size == 1 -> "Only one way to control speed"
                    else -> "Only light speed control"
                }
                r += Reason("speed:partial:${(s * 100).roundToInt()}", text, -max * (1 - s), Tone.WARN)
            }
        }
        return max * s
    }

    private fun rolePart(ms: List<Member>, max: Double, r: MutableList<Reason>?, role: Role, key: String, label: String): Double {
        val who = ms.filter { role in it.roles }
        if (who.isEmpty()) { r?.add(Reason("$key:none", "No $label", -max, Tone.BAD)); return 0.0 }
        r?.add(Reason("$key:ok", "$label: ${names(who)}", 0.0, Tone.GOOD))
        return max
    }

    private fun redirection(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val moves = ms.filter { Role.REDIRECTION in it.roles }
        if (moves.isNotEmpty()) { r?.add(Reason("redirect:ok", "Redirection: ${names(moves)}", 0.0, Tone.GOOD)); return max }
        val abilities = ms.filter { it.ability in REDIRECT_ABILITIES }
        if (abilities.isNotEmpty()) {
            r?.add(Reason("redirect:partial", "Only ability redirection: ${abilities.joinToString(", ") { "${it.name} (${data.abilitiesById[it.ability]?.name})" }}", -max / 2, Tone.WARN))
            return max / 2
        }
        r?.add(Reason("redirect:none", "No redirection", -max, Tone.BAD))
        return 0.0
    }

    private fun protect(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val n = ms.size
        val need = ceil(n * 2 / 3.0).toInt()
        val count = ms.count { it.hasProtect }
        val points = max * minOf(1.0, count.toDouble() / need)
        if (count >= need) r?.add(Reason("protect:ok", "$count of $n can Protect", 0.0, Tone.GOOD))
        else r?.add(Reason("protect:$count/$n", "Only $count of $n can Protect", points - max, Tone.WARN))
        return points
    }

    private fun spread(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val who = ms.filter { it.spreadMoves.isNotEmpty() }
        val points = max * minOf(1.0, who.size / 2.0)
        if (r != null) {
            val list = who.joinToString(", ") { "${it.spreadMoves.first().name} (${it.name})" }
            when (who.size) {
                0 -> r += Reason("spread:0", "No spread moves", -max, Tone.WARN)
                1 -> r += Reason("spread:1", "Only one spread move: $list", points - max, Tone.WARN)
                else -> r += Reason("spread:ok", "Spread moves: $list", 0.0, Tone.GOOD)
            }
        }
        return points
    }

    private fun field(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        var points = max / 2
        val set = ms.flatMap { it.sets.keys }.distinct()
        if (set.isEmpty()) r?.add(Reason("field:none", "No weather or terrain: neutral", 0.0, Tone.INFO))
        // Cloud Nine and Air Lock cancel every weather while their holder is in battle (owner 2026-12-25).
        val negator = ms.firstOrNull { it.ability in WEATHER_NEGATE }
        var negated = false
        for (group in listOf(set.filter { it.weather }, set.filter { !it.weather })) {
            when {
                group.size == 1 && group[0].weather && negator != null -> {
                    negated = true
                    points -= max / 3
                    val name = data.abilitiesById[negator.ability]?.name ?: "Cloud Nine"
                    r?.add(Reason("field:${group[0].name}:negated", "$name cancels your ${group[0].label}", -max / 3, Tone.BAD))
                }
                group.size == 1 -> {
                    val f = group[0]
                    val users = ms.sumOf { it.uses[f] ?: 0.0 }
                    val setters = ms.filter { f in it.sets }
                    if (users > 0) {
                        val add = minOf(max / 2, max / 4 * users)
                        points += add
                        r?.add(Reason("field:${f.name}", "Sets ${f.label}: ${names(setters)}; used by ${names(ms.filter { (it.uses[f] ?: 0.0) > 0 })}", add, Tone.GOOD))
                    } else {
                        points += 0.5
                        r?.add(Reason("field:${f.name}:unused", "Sets ${f.label}, but nothing uses it", 0.5 - max / 2, Tone.WARN))
                    }
                }
                group.size >= 2 -> {
                    points -= max / 3
                    r?.add(Reason("field:clash:${group.joinToString("+") { it.name }}", weatherFightText(*group.toTypedArray()), -max / 3, Tone.BAD))
                }
            }
        }
        val hasSun = FieldKind.SUN in set && set.count { it.weather } == 1 && !negated
        val hasRain = FieldKind.RAIN in set && set.count { it.weather } == 1 && !negated
        fun attackers(type: String) = ms.count { m -> m.coverage.any { it.type == type } }
        if (hasSun && attackers("Water") >= 2) { points -= 1; r?.add(Reason("field:sun:water", "Sun weakens your Water attackers", -1.0, Tone.WARN)) }
        if (hasRain && attackers("Fire") >= 2) { points -= 1; r?.add(Reason("field:rain:fire", "Rain weakens your Fire attackers", -1.0, Tone.WARN)) }
        return points
    }

    /** The one Mega Stone holder that counts as Mega: the biggest base-stat gain (then species id). */
    private fun keptMega(ms: List<Member>): Member? =
        ms.filter { it.isMega }.minWithOrNull(compareBy<Member>({ -(it.effectiveBst - it.baseEffectiveBst) }, { it.id }))

    private fun power(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val kept = keptMega(ms)
        val bst = ms.map { if (it.isMega && it !== kept) it.baseEffectiveBst else it.effectiveBst }
        // An ability drawback nobody lifts (spec 2026-12-25 §12) costs its share of the member's credit.
        val keep = ms.map { m -> 1.0 - (activeDrawback(m, ms, doubles)?.powerCut ?: 0.0) }
        val p = bst.map { ((it - 400) / 200.0).coerceIn(0.0, 1.0) }
        // Unspent Stat Points are stats the member doesn't have yet (one point is one stat point at level 50), so an
        // unfinished build can't grade as a finished one.
        val left = ms.map { (data.rules.maxSpTotal - legalSp(data, it.slot.sp).total).coerceAtLeast(0) }
        val raw = bst.indices.map { ((bst[it] - left[it] - 400) / 200.0).coerceIn(0.0, 1.0) }
        val withSp = raw.indices.map { raw[it] * keep[it] }
        if (r != null) {
            ms.indices.filter { keep[it] < 1.0 }.forEach { i ->
                val d = ms[i].drawback!!
                val cost = (max / ms.size) * raw[i] * d.powerCut
                r += Reason("drawback:${ms[i].id}:${d.ability}", d.reason, -cost, Tone.WARN)
            }
            r += Reason("power:avg", "Average base stats ${bst.average().roundToInt()}", 0.0, Tone.INFO)
            ms.indices.filter { p[it] < 0.25 }.forEach { i ->
                r += Reason("power:low:${ms[i].id}", "${ms[i].name} has low base stats (BST ${bst[i]})", -(max / ms.size) * (1 - p[i]), Tone.WARN)
            }
            ms.indices.filter { left[it] > 0 }.forEach { i ->
                r += Reason("power:sp:${ms[i].id}:${left[i]}", "${ms[i].name} has ${left[i]} Stat Points left", -(max / ms.size) * (p[i] - raw[i]) * keep[i], Tone.WARN)
            }
        }
        return max * withSp.average()
    }
}

/** Type balance reaches 0 at this many penalty points; a team open to two or three types keeps about half. */
internal const val TYPE_POINTS = 24.0

/** A single speed-control source counts this much of its credit. */
internal const val ONE_SOURCE = 0.75
