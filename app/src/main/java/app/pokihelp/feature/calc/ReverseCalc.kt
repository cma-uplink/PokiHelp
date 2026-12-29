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
 * [rows]: the table, one build per nature of [reverseNatures] that reaches the goal, fewest SP first. [near]: the build that comes
 * closest when none does.
 */
data class ReverseResult(
    val goal: ReverseGoal, val hits: Int, val stat: Stat?, val plans: List<SpPlan>, val alreadyMet: Boolean, val immune: Boolean,
    val rows: List<ReverseRow> = emptyList(), val near: NearBuild? = null,
)

/** A row of the table: the build and the share of all rolls (over every hit of the goal) in which it reaches it, 0..100. */
data class ReverseRow(val plan: SpPlan, val share: Int)

/** The closest build and the damage of one hit with it, in percent. */
data class NearBuild(val plan: SpPlan, val minPercent: Double, val maxPercent: Double)

/**
 * Chance the live attacker KOs the live defender within [uses] uses: the result card's own damage path and KO program.
 * [defenderBoosts]: stat stages the defender has raised (Other ways' setup rows); the calc itself has no defender stages.
 */
fun koWithin(data: GameData, inputs: CalcInputs, uses: Int, defenderBoosts: Map<Stat, Int> = emptyMap()): Double {
    val dmg = damageOf(data, inputs, defenderBoosts = defenderBoosts)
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

/**
 * The three natures the table compares: the set's own, the one that boosts [stat], and the one that keeps the better attacking stat and
 * adds Speed (or that attack, when the set's own already adds Speed).
 */
fun reverseNatures(base: Stats, own: Nature, stat: Stat): List<Nature> {
    val attack = if (base.atk <= base.spa) Stat.SPA else Stat.ATK
    return listOf(own, boostingNature(base, stat), boostingNature(base, Stat.SPE), boostingNature(base, attack)).distinct().take(3)
}

/** Smallest value in [lo]..[hi] where [ok] holds, for an [ok] that stays true once true; null when even [hi] fails. */
internal fun firstTrue(lo: Int, hi: Int, ok: (Int) -> Boolean): Int? {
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
 * [below]: only builds of fewer SP are wanted (null otherwise), so no spread that costs more is tried.
 */
fun bulkToSurvive(
    data: GameData, inputs: CalcInputs, hits: Int, nature: Nature, defenderBoosts: Map<Stat, Int> = emptyMap(), below: Int = Int.MAX_VALUE,
    checkCancel: () -> Unit = {},
): Stats? {
    val stat = defenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    val bare = set(set(inputs.defender.sp, Stat.HP, 0), stat, 0)
    val room = r.maxSpTotal - bare.total
    var best: Stats? = null
    var most = below - 1 // the most SP still worth finding: a build that costs more can't win (ties keep more HP, so equal stays)
    for (hp in 0..minOf(r.maxSpPerStat, room)) {
        if (hp > most) break
        val withHp = set(bare, Stat.HP, hp)
        fun survives(v: Int): Boolean {
            checkCancel()
            return koWithin(data, inputs.copy(defender = inputs.defender.copy(nature = nature, sp = set(withHp, stat, v))), hits, defenderBoosts) == 0.0
        }
        val v = firstTrue(0, minOf(r.maxSpPerStat, room - hp, most - hp), ::survives) ?: continue
        val now = best
        if (now == null || hp + v < now.hp + now[stat] || (hp + v == now.hp + now[stat] && hp > now.hp)) {
            best = set(withHp, stat, v)
            most = hp + v
        }
    }
    return best
}

/** Fewest SP in the attacking stat for a guaranteed KO within [hits] uses, with [nature]. The other SP stay. [below]: as [bulkToSurvive]. */
fun powerToKo(data: GameData, inputs: CalcInputs, hits: Int, nature: Nature, below: Int = Int.MAX_VALUE, checkCancel: () -> Unit = {}): Stats? {
    val stat = offenseStat(data.movesById.getValue(inputs.attacker.moveId!!))
    val r = data.rules
    val bare = withSp(inputs.attacker.sp, stat, 0, r.maxSpPerStat, r.maxSpTotal)
    fun kos(v: Int): Boolean {
        checkCancel()
        val sp = withSp(bare, stat, v, r.maxSpPerStat, r.maxSpTotal)
        return koWithin(data, inputs.copy(attacker = inputs.attacker.copy(nature = nature, sp = sp)), hits) >= SURE_KO
    }
    val v = firstTrue(0, minOf(r.maxSpPerStat, r.maxSpTotal - bare.total, below - 1), ::kos) ?: return null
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
        if (goal == ReverseGoal.SURVIVE) bulkToSurvive(data, inputs, hits, n, checkCancel = checkCancel) else powerToKo(data, inputs, hits, n, checkCancel = checkCancel)
    fun cost(sp: Stats) = if (goal == ReverseGoal.SURVIVE) sp.hp + sp[stat] else sp[stat]
    val base = data.speciesById.getValue(side.speciesId).baseStats
    val found = reverseNatures(base, side.nature, stat).mapNotNull { n -> search(n)?.let { SpPlan(n, it) } }
    val keep = found.firstOrNull { it.nature == side.nature }
    val boosting = boostingNature(base, stat)
    val other = if (side.nature.plus == stat) null else found.firstOrNull { it.nature == boosting }?.takeIf { keep == null || cost(it.sp) < cost(keep.sp) }
    val near = if (found.isEmpty()) {
        val plan = closestOf(data, inputs, goal, hits, stat, boosting, checkCancel = checkCancel).plan
        val hit = damageOf(data, withPlan(inputs, goal, plan))
        NearBuild(plan, hit.minPercent, hit.maxPercent)
    } else null
    return ReverseResult(goal, hits, stat, listOfNotNull(keep, other), alreadyMet, immune, found.sortedBy { cost(it.sp) }.map { ReverseRow(it, goalShare(data, inputs, goal, hits, it)) }, near)
}

private fun withPlan(inputs: CalcInputs, goal: ReverseGoal, plan: SpPlan): CalcInputs =
    if (goal == ReverseGoal.SURVIVE) inputs.copy(defender = inputs.defender.copy(nature = plan.nature, sp = plan.sp))
    else inputs.copy(attacker = inputs.attacker.copy(nature = plan.nature, sp = plan.sp))

/** The share of all rolls (over every hit of the goal) in which [plan] reaches it, 0..100; 0 and 100 only when exact. */
fun goalShare(data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int, plan: SpPlan): Int {
    val ko = koWithin(data, withPlan(inputs, goal, plan), hits)
    return when {
        ko <= 0.0 -> if (goal == ReverseGoal.SURVIVE) 100 else 0
        ko >= SURE_KO -> if (goal == ReverseGoal.SURVIVE) 0 else 100
        else -> Math.round((if (goal == ReverseGoal.SURVIVE) 1 - ko else ko) * 100).toInt().coerceIn(1, 99)
    }
}

private fun pctWord(chance: Double) = "${Math.round(chance * 100).coerceIn(1, 99)}%"

/** How close a setup comes, in words, with its build; lower [rank] is closer (more hits survived, then a lower KO chance; or a higher KO chance). */
internal data class Closest(val text: String, val rank: Double, val plan: SpPlan)

/**
 * When no build meets the goal: the best the budget can do with [nature]. SURVIVE tries every HP / [stat] split of the SP the
 * other stats leave and keeps the one that survives the most hits, then the lowest KO chance on the next one, then the least damage.
 * "Closest: 32 HP and 2 Def SP (Impish): survives 1 hit always; 2 hits KO 61% of the time." or "Closest: 32 Atk SP (Adamant): 2HKO 87% of the time."
 */
internal fun closestOf(
    data: GameData, inputs: CalcInputs, goal: ReverseGoal, hits: Int, stat: Stat, nature: Nature, defenderBoosts: Map<Stat, Int> = emptyMap(),
    checkCancel: () -> Unit = {},
): Closest {
    val r = data.rules
    fun set(sp: Stats, s: Stat, v: Int) = withSp(sp, s, v, r.maxSpPerStat, r.maxSpTotal)
    if (goal == ReverseGoal.SURVIVE) {
        val bare = set(set(inputs.defender.sp, Stat.HP, 0), stat, 0)
        val room = r.maxSpTotal - bare.total
        // (sp, chances per hit count, hits survived every time)
        fun trial(sp: Stats) = inputs.copy(defender = inputs.defender.copy(nature = nature, sp = sp))
        val tried = (0..minOf(r.maxSpPerStat, room)).map { hp ->
            checkCancel()
            val sp = set(set(bare, Stat.HP, hp), stat, minOf(r.maxSpPerStat, room - hp))
            val chances = (1..hits).map { koWithin(data, trial(sp), it, defenderBoosts) }
            Triple(sp, chances, chances.indexOfFirst { it > 0.0 }.let { if (it < 0) hits else it })
        }
        // A KO chance of 100% may miss 1.0 by a rounding error: such builds are equal.
        fun rankOf(t: Triple<Stats, List<Double>, Int>) = t.second.getOrElse(t.third) { 0.0 }.let { if (it >= SURE_KO) 1.0 else it } - t.third
        val lowest = tried.minOf(::rankOf)
        // Equally close (every split always falls): the one that takes the least, not the first one tried.
        val best = tried.filter { rankOf(it) == lowest }.let { l -> l.singleOrNull() ?: l.minBy { checkCancel(); damageOf(data, trial(it.first), defenderBoosts = defenderBoosts).maxPercent } }
        val (sp, chances, safe) = best
        val head = "Closest: ${sp.hp} HP and ${sp[stat]} ${stat.short} SP (${nature.displayName}): "
        if (safe >= hits) return Closest(head + "survives $hits hits.", -hits.toDouble(), SpPlan(nature, sp)) // not reached when no plan works; kept total
        val next = chances[safe]
        val rank = next - safe // next > 0 here, so one more hit survived always ranks closer
        if (safe == 0) return Closest(head + "1 hit ${if (next >= SURE_KO) "always KOs" else "KOs ${pctWord(next)} of the time"}.", rank, SpPlan(nature, sp))
        val ko = if (next >= SURE_KO) "always KO" else "KO ${pctWord(next)} of the time"
        return Closest(head + "survives $safe hit${if (safe > 1) "s" else ""} always; ${safe + 1} hits $ko.", rank, SpPlan(nature, sp))
    }
    val sp = set(inputs.attacker.sp, stat, r.maxSpPerStat)
    checkCancel()
    val chance = koWithin(data, inputs.copy(attacker = inputs.attacker.copy(nature = nature, sp = sp)), hits)
    val head = "Closest: ${sp[stat]} ${stat.short} SP (${nature.displayName}): "
    val n = if (hits == 1) "OHKO" else "${hits}HKO"
    val text = if (chance <= 0.0) head + "no KO within $hits hit${if (hits > 1) "s" else ""}." else head + "$n ${pctWord(chance)} of the time."
    return Closest(text, -chance, SpPlan(nature, sp))
}

/** What the table can't say by itself: no effect, a move your SP doesn't count for, or that the set does it already. Null otherwise. */
fun reverseNote(r: ReverseResult, move: String): String? = when {
    r.immune -> "$move has no effect"
    r.stat == null -> "$move uses the target's Attack: your SP can't change it"
    !r.alreadyMet -> null
    r.goal == ReverseGoal.SURVIVE -> "Survives already with this spread"
    else -> "KOs already with this spread"
}

/** "No spread survives this hit", "No spread KOs in 2 hits". */
fun noSpread(goal: ReverseGoal, hits: Int): String = when {
    goal == ReverseGoal.KO -> "No spread KOs in $hits hit${if (hits > 1) "s" else ""}"
    hits == 1 -> "No spread survives this hit"
    else -> "No spread survives $hits hits"
}

/** "Closest: Calm · 32 HP 32 SpD takes 122.8–145.1%"; over more than one hit the percent is that of each. */
fun nearLine(r: ReverseResult, near: NearBuild): String =
    "Closest: ${near.plan.nature.displayName} \u00b7 ${spNeeds(near.plan.sp, searchedStats(r.goal, r.stat))} ${if (r.goal == ReverseGoal.SURVIVE) "takes" else "does"} " +
        formatRange(near.minPercent, near.maxPercent) + if (r.hits > 1) " a hit" else ""

/** The stats a goal spends SP on. */
fun searchedStats(goal: ReverseGoal, stat: Stat?): List<Stat> = listOfNotNull(Stat.HP.takeIf { goal == ReverseGoal.SURVIVE }, stat)

/** "1 HP 12 Def": the SP in [stats], zero ones left out; "None" when all are. */
fun spNeeds(sp: Stats, stats: List<Stat>): String = stats.distinct().filter { sp[it] > 0 }.joinToString(" ") { "${sp[it]} ${it.short}" }.ifEmpty { "None" }

/** "Impish: 20 HP, 12 Def SP → 190 HP, 134 Def" or "Adamant: 28 Atk SP → 195 Atk". */
fun planLine(plan: SpPlan, stat: Stat, goal: ReverseGoal, base: Stats, maxSpPerStat: Int): String {
    val s = statsAt50(base, plan.sp, plan.nature, maxSpPerStat)
    return if (goal == ReverseGoal.SURVIVE) "${plan.nature.displayName}: ${plan.sp.hp} HP, ${plan.sp[stat]} ${stat.short} SP → ${s.hp} HP, ${s[stat]} ${stat.short}"
    else "${plan.nature.displayName}: ${plan.sp[stat]} ${stat.short} SP → ${s[stat]} ${stat.short}"
}
