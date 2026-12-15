package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.statsAt50

enum class ReverseGoal { SURVIVE, KO }

/** One way to reach the goal: a nature and the side's whole SP spread. */
data class SpPlan(val nature: Nature, val sp: Stats)

/**
 * [stat]: the SP stat searched besides HP (SURVIVE) or alone (KO); null when SP can't change the result (Foul Play's KO, an immune
 * target). [plans]: the current nature first, then at most one nature that boosts [stat]; empty when nothing in the budget works.
 */
data class ReverseResult(
    val goal: ReverseGoal, val hits: Int, val stat: Stat?, val plans: List<SpPlan>, val alreadyMet: Boolean, val immune: Boolean,
    val closest: String? = null, // when no plan works: what the best build in the budget reaches, in words
)

/** Chance the live attacker KOs the live defender within [uses] uses: the result card's own damage path and KO program. */
fun koWithin(data: GameData, inputs: CalcInputs, uses: Int): Double {
    val dmg = damageOf(data, inputs)
    if (dmg.effectiveness == 0.0) return 0.0
    return dmg.koByUse(uses, inputs.defender.item == "sitrusberry").last()
}

/** The +[stat] nature whose minus is the lower of base Atk and Sp. Atk (never [stat] itself), keeping the better attacking stat. */
fun boostingNature(base: Stats, stat: Stat): Nature {
    val minus = when (stat) {
        Stat.ATK -> Stat.SPA
        Stat.SPA -> Stat.ATK
        else -> if (base.atk <= base.spa) Stat.ATK else Stat.SPA
    }
    return Nature.entries.first { it.plus == stat && it.minus == minus }
}

/** Smallest value in [lo]..[hi] where [ok] holds, for an [ok] that stays true once true; null when even [hi] fails. */
private fun firstTrue(lo: Int, hi: Int, ok: (Int) -> Boolean): Int? {
    if (hi < lo || !ok(hi)) return null
    var a = lo
    var b = hi
    while (a < b) {
        val m = (a + b) / 2
        if (ok(m)) b = m else a = m + 1
    }
    return a
}

/**
 * Fewest HP + hit-stat SP for the defender to survive [hits] uses every time (KO chance 0), with [nature]. The other SP stay;
 * only what the budget leaves is spent; ties keep more HP. Damage only falls as the stat rises, so each HP value binary-searches.
 */
fun bulkToSurvive(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature, checkCancel: () -> Unit = {}): Stats? {
    val stat = defenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    val bare = set(set(inputs.defender.sp, Stat.HP, 0), stat, 0)
    val room = r.maxSpTotal - bare.total
    var best: Stats? = null
    for (hp in 0..minOf(r.maxSpPerStat, room)) {
        val withHp = set(bare, Stat.HP, hp)
        fun survives(v: Int): Boolean {
            checkCancel()
            return koWithin(data, inputs.copy(defender = inputs.defender.copy(nature = nature, sp = set(withHp, stat, v))), hits) == 0.0
        }
        val v = firstTrue(0, minOf(r.maxSpPerStat, room - hp), ::survives) ?: continue
        val now = best
        if (now == null || hp + v < now.hp + now[stat] || (hp + v == now.hp + now[stat] && hp > now.hp)) best = set(withHp, stat, v)
    }
    return best
}

/** Fewest SP in the attacking stat for a guaranteed KO within [hits] uses, with [nature]. The other SP stay. */
fun powerToKo(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature, checkCancel: () -> Unit = {}): Stats? {
    val stat = offenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    val bare = withSp(inputs.attacker.sp, stat, 0, r.maxSpPerStat, r.maxSpTotal)
    fun kos(v: Int): Boolean {
        checkCancel()
        val sp = withSp(bare, stat, v, r.maxSpPerStat, r.maxSpTotal)
        return koWithin(data, inputs.copy(attacker = inputs.attacker.copy(nature = nature, sp = sp)), hits) >= SURE_KO
    }
    val v = firstTrue(0, minOf(r.maxSpPerStat, r.maxSpTotal - bare.total), ::kos) ?: return null
    return withSp(bare, stat, v, r.maxSpPerStat, r.maxSpTotal)
}

/** Reverse calc (spec 5) on the live calc: SURVIVE searches the defender, KO the attacker. [checkCancel] runs before every trial calc. */
fun reverseCalc(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int, checkCancel: () -> Unit = {}): ReverseResult {
    val move = data.movesById.getValue(inputs.attacker.moveId!!)
    val immune = damageOf(data, inputs).effectiveness == 0.0
    val side = if (goal == ReverseGoal.SURVIVE) inputs.defender else inputs.attacker
    val stat = when {
        immune -> null
        goal == ReverseGoal.SURVIVE -> defenseStat(move)
        move.id in TARGET_ATTACK -> null
        else -> offenseStat(move)
    }
    val chance = koWithin(data, inputs, hits)
    val alreadyMet = if (goal == ReverseGoal.SURVIVE) chance == 0.0 else chance >= SURE_KO
    if (stat == null) return ReverseResult(goal, hits, null, emptyList(), alreadyMet, immune)
    fun search(n: Nature) =
        if (goal == ReverseGoal.SURVIVE) bulkToSurvive(data, inputs, hits, n, checkCancel) else powerToKo(data, inputs, hits, n, checkCancel)
    fun cost(sp: Stats) = if (goal == ReverseGoal.SURVIVE) sp.hp + sp[stat] else sp[stat]
    val keep = search(side.nature)?.let { SpPlan(side.nature, it) }
    val boosting = boostingNature(data.speciesById.getValue(side.speciesId).baseStats, stat)
    val other = if (side.nature.plus == stat) null else search(boosting)?.let { SpPlan(boosting, it) }
        ?.takeIf { keep == null || cost(it.sp) < cost(keep.sp) }
    val plans = listOfNotNull(keep, other)
    return ReverseResult(goal, hits, stat, plans, alreadyMet, immune, if (plans.isEmpty()) closestLine(data, inputs, goal, hits, stat, boosting) else null)
}

private fun pctWord(chance: Double) = "${Math.round(chance * 100).coerceIn(1, 99)}%"

/**
 * When no build meets the goal: the best the budget does with [nature] and every SP it leaves in the searched stats.
 * "With all bulk SP: survives 1 hit always; 2 hits KO 61% of the time." or "With all Atk SP: 2HKO 87% of the time."
 */
fun closestLine(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int, stat: Stat, nature: Nature): String {
    val r = data.rules
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    if (goal == ReverseGoal.SURVIVE) {
        val bare = set(set(inputs.defender.sp, Stat.HP, 0), stat, 0)
        val withHp = set(bare, Stat.HP, r.maxSpPerStat)
        val best = inputs.copy(defender = inputs.defender.copy(nature = nature, sp = set(withHp, stat, r.maxSpPerStat)))
        val chances = (1..hits).map { koWithin(data, best, it) }
        val safe = chances.indexOfFirst { it > 0.0 }.let { if (it < 0) hits else it }
        if (safe >= hits) return "With all bulk SP: survives $hits hits."
        val k = safe + 1
        val ko = if (chances[safe] >= SURE_KO) "always KO" else "KO ${pctWord(chances[safe])} of the time"
        return if (safe == 0) "With all bulk SP: 1 hit ${if (chances[0] >= SURE_KO) "always KOs" else "KOs ${pctWord(chances[0])} of the time"}."
        else "With all bulk SP: survives $safe hit${if (safe > 1) "s" else ""} always; $k hits $ko."
    }
    val best = inputs.copy(attacker = inputs.attacker.copy(nature = nature, sp = set(inputs.attacker.sp, stat, r.maxSpPerStat)))
    val chance = koWithin(data, best, hits)
    val n = if (hits == 1) "OHKO" else "${hits}HKO"
    return if (chance <= 0.0) "With all ${stat.short} SP: no KO within $hits hit${if (hits > 1) "s" else ""}."
    else "With all ${stat.short} SP: $n ${pctWord(chance)} of the time."
}

/** The answer's status line. */
fun reverseStatus(r: ReverseResult, move: String, maxPer: Int, maxTotal: Int): String = when {
    r.immune -> "No effect."
    r.stat == null -> "$move uses the target's Attack: your SP can't change it."
    r.alreadyMet && r.goal == ReverseGoal.SURVIVE -> "Already survives. The fewest SP that still do:"
    r.alreadyMet -> "Already KOs. The fewest SP that still do:"
    r.plans.isEmpty() -> "Not possible within $maxPer SP per stat and $maxTotal in total."
    r.goal == ReverseGoal.SURVIVE -> "Fewest SP to survive:"
    else -> "Fewest SP to KO:"
}

/** "Impish: 20 HP, 12 Def SP → 190 HP, 134 Def" or "Adamant: 28 Atk SP → 195 Atk". */
fun planLine(plan: SpPlan, stat: Stat, goal: ReverseGoal, base: Stats, maxSpPerStat: Int): String {
    val s = statsAt50(base, plan.sp, plan.nature, maxSpPerStat)
    return if (goal == ReverseGoal.SURVIVE) "${plan.nature.displayName}: ${plan.sp.hp} HP, ${plan.sp[stat]} ${stat.short} SP → ${s.hp} HP, ${s[stat]} ${stat.short}"
    else "${plan.nature.displayName}: ${plan.sp[stat]} ${stat.short} SP → ${s[stat]} ${stat.short}"
}
