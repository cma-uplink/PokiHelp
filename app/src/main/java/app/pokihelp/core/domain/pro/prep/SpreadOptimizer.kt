package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.isNeutral
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.firstTrue
import app.pokihelp.feature.calc.koWithin
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import java.util.Locale

sealed interface Goal {
    val must: Boolean
    /** Survive [hits] uses of the attacker's move: KO chance <= [maxKoChance] (0 = always survives). */
    data class Survive(val attacker: Side, val hits: Int, val field: Field, val maxKoChance: Double, override val must: Boolean) : Goal
    /** KO the defender with my [moveId] within [hits] uses: chance >= [minKoChance] (1 = guaranteed). */
    data class Ko(val defender: Side, val moveId: String, val hits: Int, val field: Field, val minKoChance: Double, override val must: Boolean) : Goal
    /** Effective speed strictly above [target] (or below, [under], for Trick Room), with [mods] on my side. */
    data class Outspeed(val target: Int, val label: String, val mods: SpeedMods, val under: Boolean, override val must: Boolean) : Goal
}
data class GoalResult(val goal: Goal, val met: Boolean, val text: String)
/** [used]: the SP the goals need, before leftovers; [sp] includes the leftovers. */
data class SpreadPlan(val nature: Nature, val sp: Stats, val results: List<GoalResult>, val used: Int)

/** At most this many goals (64 subsets). */
const val MAX_GOALS = 6

/** Default leftover order: HP, the weaker defence, the other defence. */
fun defaultLeftoverOrder(base: Stats): List<Stat> =
    if (base.def <= base.spd) listOf(Stat.HP, Stat.DEF, Stat.SPD) else listOf(Stat.HP, Stat.SPD, Stat.DEF)

private enum class Effect { PLUS, NEUTRAL, MINUS }

private fun effectOf(n: Nature, s: Stat) = when (s) { n.plus -> Effect.PLUS; n.minus -> Effect.MINUS; else -> Effect.NEUTRAL }

/** A nature with exactly [e] on [s] (the other stat it touches does not matter to a goal on [s]). */
private fun natureFor(s: Stat, e: Effect): Nature = when (e) {
    Effect.NEUTRAL -> Nature.SERIOUS
    Effect.PLUS -> Nature.entries.first { it.plus == s }
    Effect.MINUS -> Nature.entries.first { it.minus == s }
}

/** "0%", "100%", else one decimal clamped so a near-certain chance never reads 100.0%. */
internal fun chanceText(p: Double): String = when {
    p <= 0.0 -> "0%"
    p >= SURE_KO -> "100%"
    else -> String.format(Locale.ROOT, "%.1f%%", (p * 100).coerceIn(0.1, 99.9))
}

private const val EPS = 1e-9

/** One goal, ready for the search: its stat besides HP and the least SP on it per nature effect (and HP SP, for Survive). */
private class PreparedGoal(val goal: Goal, val stat: Stat, val fixed: Boolean?, val need: Map<Effect, IntArray?>) {
    /** Least SP on [stat] at HP SP [h]; null when out of reach. A goal SP can't change is free when met and impossible when not. */
    fun needAt(e: Effect, h: Int): Int? {
        if (fixed != null) return if (fixed) 0 else null
        val arr = need[e] ?: return null
        val v = arr[if (goal is Goal.Survive) h else 0]
        return v.takeIf { it >= 0 }
    }
}

/**
 * Spread optimizer (spec 6.6): exact least SP per goal and nature effect, then every nature x HP SP x goal subset that holds
 * every Must goal. Up to three plans: the best, the best with another nature, the best meeting another set of goals. Each
 * plan's results come from a fresh calc of its final spread. Empty when no spread meets every Must goal.
 */
fun optimizeSpread(data: GameData, me: Side, goals: List<Goal>, leftoverOrder: List<Stat>, checkCancel: () -> Unit = {}): List<SpreadPlan> {
    require(goals.size <= MAX_GOALS) { "at most $MAX_GOALS goals" }
    val per = data.rules.maxSpPerStat
    val total = data.rules.maxSpTotal
    val base = data.speciesById.getValue(me.speciesId).baseStats
    fun sp(vararg pairs: Pair<Stat, Int>) = pairs.fold(Stats.ZERO) { acc, (s, v) -> withSp(acc, s, v, per, total) }

    val prepared = goals.map { g ->
        when (g) {
            is Goal.Outspeed -> {
                fun meets(e: Effect, s: Int) = speedOf(base, natureFor(Stat.SPE, e), s, g.mods, per).let { if (g.under) it < g.target else it > g.target }
                PreparedGoal(g, Stat.SPE, null, Effect.entries.associateWith { e ->
                    intArrayOf(if (g.under) (if (meets(e, 0)) 0 else -1) else firstTrue(0, per) { meets(e, it) } ?: -1)
                })
            }
            is Goal.Ko -> {
                val move = data.movesById.getValue(g.moveId)
                val stat = offenseStat(move)
                val attacker = me.copy(moveId = g.moveId)
                val immune = damageOf(data, CalcInputs(attacker, g.defender, g.field)).effectiveness == 0.0
                val target = if (g.minKoChance >= 1.0) SURE_KO else g.minKoChance - EPS
                // Foul Play hits with the target's Attack: my SP can't change it.
                val fixed = when {
                    immune -> false
                    move.id in TARGET_ATTACK -> koWithin(data, CalcInputs(attacker, g.defender, g.field), g.hits) >= target
                    else -> null
                }
                PreparedGoal(g, stat, fixed, if (fixed != null) emptyMap() else Effect.entries.associateWith { e ->
                    intArrayOf(firstTrue(0, per) { a ->
                        checkCancel()
                        koWithin(data, CalcInputs(attacker.copy(nature = natureFor(stat, e), sp = sp(stat to a)), g.defender, g.field), g.hits) >= target
                    } ?: -1)
                })
            }
            is Goal.Survive -> {
                // No damaging move, or one missing from the data: nothing to survive.
                val move = g.attacker.moveId?.let(data.movesById::get)
                val stat = move?.let(::defenseStat) ?: Stat.DEF
                val immune = move == null || damageOf(data, CalcInputs(g.attacker, me, g.field)).effectiveness == 0.0
                PreparedGoal(g, stat, if (immune) true else null, if (immune) emptyMap() else Effect.entries.associateWith { e ->
                    val nature = natureFor(stat, e)
                    fun holds(h: Int, d: Int): Boolean {
                        checkCancel()
                        return koWithin(data, CalcInputs(g.attacker, me.copy(nature = nature, sp = sp(Stat.HP to h, stat to d)), g.field), g.hits) <= g.maxKoChance + EPS
                    }
                    // The HP frontier: walk HP up and lower the defence from the last value while it still holds.
                    var prev: Int? = null
                    IntArray(per + 1) { h ->
                        val p = prev
                        val d = if (p != null && holds(h, p)) { var x = p; while (x > 0 && holds(h, x - 1)) x--; x } else firstTrue(0, per) { holds(h, it) }
                        prev = d
                        d ?: -1
                    }
                })
            }
        }
    }

    class Candidate(val nature: Nature, val needs: IntArray, val mask: Int, val met: Int, val used: Int)
    // Ties: keep the current nature, then lower the weaker attacking stat (Jolly, not Timid, on a physical attacker), then by id.
    val weaker = if (base.atk <= base.spa) Stat.ATK else Stat.SPA
    val comparator = compareByDescending<Candidate> { it.met }.thenBy { it.used }.thenBy { it.nature != me.nature }
        .thenBy { it.nature.minus != null && it.nature.minus != weaker }.thenBy { if (it.nature.isNeutral) -1 else it.nature.ordinal } // neutral first, as Hardy (ordinal 0) was
    val mustMask = goals.indices.filter { goals[it].must }.fold(0) { m, i -> m or (1 shl i) }
    val natures = listOf(Nature.SERIOUS) + CHAMPIONS_NATURES.filter { it.plus != null }
    var best: Candidate? = null
    val bestByNature = HashMap<Nature, Candidate>()
    val bestByMask = HashMap<Int, Candidate>()
    fun offer(c: Candidate) {
        if (best == null || comparator.compare(c, best) < 0) best = c
        bestByNature[c.nature].let { if (it == null || comparator.compare(c, it) < 0) bestByNature[c.nature] = c }
        bestByMask[c.mask].let { if (it == null || comparator.compare(c, it) < 0) bestByMask[c.mask] = c }
    }
    for (nature in natures) {
        checkCancel()
        val effects = prepared.map { effectOf(nature, it.stat) }
        for (h in 0..per) {
            for (mask in 0 until (1 shl goals.size)) {
                if (mask and mustMask != mustMask) continue
                val needs = IntArray(Stat.entries.size)
                needs[Stat.HP.ordinal] = h
                var ok = true
                for (i in goals.indices) {
                    if (mask and (1 shl i) == 0) continue
                    val n = prepared[i].needAt(effects[i], h)
                    if (n == null) { ok = false; break }
                    val s = prepared[i].stat.ordinal
                    needs[s] = maxOf(needs[s], n)
                }
                if (!ok || needs.any { it > per }) continue
                val used = needs.sum()
                if (used > total) continue
                offer(Candidate(nature, needs, mask, Integer.bitCount(mask), used))
            }
        }
    }
    val first = best ?: return emptyList()
    val second = bestByNature.values.filter { it.nature != first.nature }.minWithOrNull(comparator)
    val third = bestByMask.values.filter { it.mask != first.mask && it.met > 0 && !(second != null && it.nature == second.nature && it.needs.contentEquals(second.needs)) }
        .minWithOrNull(comparator)

    fun plan(c: Candidate): SpreadPlan {
        val under = goals.withIndex().any { (i, g) -> c.mask and (1 shl i) != 0 && g is Goal.Outspeed && g.under }
        val v = c.needs.copyOf()
        var left = total - c.used
        // Leftovers never go to Speed while an underspeed (Trick Room) goal is kept.
        for (s in leftoverOrder.distinct()) {
            if (s == Stat.SPE && under) continue
            val add = minOf(per - v[s.ordinal], left).coerceAtLeast(0)
            v[s.ordinal] += add
            left -= add
        }
        val spread = Stat.entries.fold(Stats.ZERO) { acc, s -> withSp(acc, s, v[s.ordinal], per, total) }
        return SpreadPlan(c.nature, spread, goals.map { result(data, me, it, c.nature, spread, checkCancel) }, c.used)
    }
    return listOfNotNull(first, second, third).map(::plan).distinctBy { it.nature to it.sp }
}

private fun speedOf(base: Stats, nature: Nature, spe: Int, mods: SpeedMods, maxPer: Int): Int =
    effectiveSpeed(statsAt50(base, Stats(0, 0, 0, 0, 0, spe), nature, maxPer).spe, mods)

private fun hitsWord(hits: Int) = if (hits == 1) "" else " ($hits hits)"

private fun koWord(hits: Int) = if (hits == 1) "OHKO" else "${hits}HKO"

/** A goal checked on the final spread, with its plain-English line. */
private fun result(data: GameData, me: Side, g: Goal, nature: Nature, sp: Stats, checkCancel: () -> Unit): GoalResult {
    checkCancel()
    val mine = me.copy(nature = nature, sp = sp)
    fun name(id: String) = displayName(data, id)
    fun move(id: String) = data.movesById[id]?.name ?: id
    return when (g) {
        is Goal.Survive -> {
            val inputs = CalcInputs(g.attacker, mine, g.field)
            val moveId = g.attacker.moveId?.takeIf { it in data.movesById }
                ?: return GoalResult(g, true, "Survives ${name(g.attacker.speciesId)}: it has no damaging move")
            val what = "${name(g.attacker.speciesId)} ${move(moveId)}${hitsWord(g.hits)}"
            if (damageOf(data, inputs).effectiveness == 0.0) return GoalResult(g, true, "Survives $what: no effect")
            val p = koWithin(data, inputs, g.hits)
            val stat = defenseStat(data.movesById.getValue(moveId))
            val needs = "(HP ${sp.hp}, ${stat.short} ${sp[stat]})"
            if (p <= g.maxKoChance + EPS) GoalResult(g, true, "Survives $what: ${chanceText(p)} KO chance $needs")
            else GoalResult(g, false, "Missed: survive $what: ${chanceText(p)} KO chance")
        }
        is Goal.Ko -> {
            val inputs = CalcInputs(mine.copy(moveId = g.moveId), g.defender, g.field)
            val who = name(g.defender.speciesId)
            if (damageOf(data, inputs).effectiveness == 0.0) return GoalResult(g, false, "Missed: $who is immune to ${move(g.moveId)}. SP can't change this.")
            val p = koWithin(data, inputs, g.hits)
            val met = p >= (if (g.minKoChance >= 1.0) SURE_KO else g.minKoChance - EPS)
            val fixed = if (g.moveId in TARGET_ATTACK) " SP can't change this." else ""
            if (met) GoalResult(g, true, "${koWord(g.hits)}s $who ${chanceText(p)} with ${move(g.moveId)}$fixed")
            else GoalResult(g, false, "Missed: ${koWord(g.hits)} $who with ${move(g.moveId)}: ${chanceText(p)}$fixed")
        }
        is Goal.Outspeed -> {
            val base = data.speciesById.getValue(me.speciesId).baseStats
            val per = data.rules.maxSpPerStat
            val speed = speedOf(base, nature, sp.spe, g.mods, per)
            val met = if (g.under) speed < g.target else speed > g.target
            when {
                met && g.under -> GoalResult(g, true, "Slower than ${g.label}: $speed vs ${g.target}")
                met -> GoalResult(g, true, "Outspeeds ${g.label}: $speed vs ${g.target}")
                g.under -> GoalResult(g, false, "Missed: slower than ${g.label}: $speed vs ${g.target}")
                else -> {
                    // How far off: the least Speed SP that would do it with this nature, past the cap if need be.
                    val need = (0..per * 4).firstOrNull { speedOf(base, nature, it, g.mods, per * 4) > g.target }
                    GoalResult(g, false, if (need != null) "Missed: outspeed ${g.label} needs $need Spe SP" else "Missed: can't outspeed ${g.label} with this nature")
                }
            }
        }
    }
}
