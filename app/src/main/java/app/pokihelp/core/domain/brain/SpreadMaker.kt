package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcMoveDamage
import kotlin.math.roundToInt

/** How an Outspeed goal reads Speed: plain, under the team's own Tailwind (×2), or under Trick Room (move before = be slower). */
enum class SpeedMode { PLAIN, TAILWIND, TRICK_ROOM }

/** One benchmark a spread can aim for (coach item 4). [threatId]: the top threat it is about. */
sealed interface SpreadGoal {
    val threatId: String
    /** Survive [moveId] from the threat once, at its top roll. */
    data class Survive(override val threatId: String, val moveId: String) : SpreadGoal
    data class Outspeed(override val threatId: String, val mode: SpeedMode) : SpreadGoal
    /** KO the threat in [hits] (1 or 2) uses of [moveId] at its lowest roll. */
    data class Ko(override val threatId: String, val moveId: String, val hits: Int) : SpreadGoal
}

/**
 * A goal to offer, with its label ("Survive Sneasler's Close Combat"), where the set stands now ("now 112%") and its [chip]: the short
 * name a one-line goal row shows ("Sneasler").
 */
data class GoalOption(val goal: SpreadGoal, val label: String, val now: String, val chip: String = label)

/** One goal's result: [met], with the numbers ("Survives Sneasler's Close Combat: top roll 91%"), or why not. */
data class GoalResult(val goal: SpreadGoal, val met: Boolean, val text: String)

/** The made spread (legal: each stat at most the rules' cap, the total at most the rules' total), its results and where the rest went. */
data class MadeSpread(val sp: Stats, val results: List<GoalResult>, val rest: String)

/** Goals offered per kind at most. */
private const val GOALS_PER_KIND = 8

/** How the spread maker sees one goal: the least SP in the stat(s) it needs, read off the calc. */
private class Need(val goal: SpreadGoal, val label: String)

private fun Stats.with(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

private fun threat(b: DefaultTeamBrain, id: String): Member? = b.threats.firstOrNull { it.id == id }

/** [th]'s hit with [move] on [def] as a percent of HP: (lowest roll, top roll). Intimidate on [def] lowers a physical hit, as in duels. */
private fun hitPercent(b: DefaultTeamBrain, att: Member, def: Member, move: Move): Pair<Double, Double> {
    val attacker = if (def.ability == INTIMIDATE) att.attackerIntimidated else att.attacker
    val d = calcMoveDamage(attacker, def.defender, move, Field(doubles = b.doubles, weather = duelWeather(att, def)), b.data.typeChart)
    return d.minPercent to d.maxPercent
}

private fun pct(v: Double) = "${v.roundToInt()}%"

/** [slot] with Stat Points [sp] as a member; null when it is not in the data. */
private fun withSp(b: DefaultTeamBrain, slot: TeamSlot, sp: Stats): Member? = memberFacts(b.data, slot.copy(sp = sp))

/**
 * The goals to offer for slot [i] (top threats only, live top moves only): survive a top threat's strongest live attack that KOs it now
 * and that some spread can survive; outspeed a top threat it can pass with Speed SP (under the team's Tailwind, or move before it under
 * the team's Trick Room); KO a top threat it can reach an OHKO or 2HKO on with its best move. Most used threats first.
 */
fun spreadGoals(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int): List<GoalOption> {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return emptyList()
    val me = b.member(slot) ?: return emptyList()
    val ms = b.membersOf(team)
    val max = b.data.rules.maxSpPerStat
    val zero = Stats.ZERO
    val out = ArrayList<GoalOption>()
    // Survive: the strongest live move of each threat, OHKO now, survivable at full HP and defence investment.
    val bulkyPhys = withSp(b, slot, zero.copy(hp = max, def = max)) ?: return emptyList()
    val bulkySpec = withSp(b, slot, zero.copy(hp = max, spd = max)) ?: return emptyList()
    for (th in b.threats) {
        if (out.size >= GOALS_PER_KIND) break
        if (th.id == me.id) continue
        val move = th.damaging.filter { liveMove(b, th, it.id) }.maxByOrNull { hitPercent(b, th, me, it).second } ?: continue
        val now = hitPercent(b, th, me, move).second
        val bulky = if (move.category == "Physical") bulkyPhys else bulkySpec
        if (now < 100.0 || hitPercent(b, th, bulky, move).second >= 100.0) continue
        out += GoalOption(SpreadGoal.Survive(th.id, move.id), "Survive ${th.name}'s ${move.name}", "now ${pct(now)}", th.name)
    }
    // Outspeed, by the team's mode.
    val mode = when (speedPlan(ms)) { SpeedPlan.TRICK_ROOM -> SpeedMode.TRICK_ROOM; SpeedPlan.TAILWIND -> SpeedMode.TAILWIND; else -> SpeedMode.PLAIN }
    val slowest = withSp(b, slot, slot.sp.copy(spe = 0))?.speed ?: return out
    val fastest = withSp(b, slot, slot.sp.copy(spe = max))?.speed ?: return out
    var speedGoals = 0
    for (th in b.threats) {
        if (speedGoals >= GOALS_PER_KIND) break
        if (th.id == me.id) continue
        val s = th.speed
        val (ok, label) = when (mode) {
            SpeedMode.TRICK_ROOM -> (me.planSpeed < TRICK_ROOM_TOO_FAST && Role.TRICK_ROOM !in me.roles && slowest < s && me.speed >= s) to "Move before ${th.name} under Trick Room"
            SpeedMode.TAILWIND -> (me.speed * 2 <= s && fastest * 2 > s) to "Outspeed ${th.name} under Tailwind"
            SpeedMode.PLAIN -> (me.speed <= s && fastest > s) to "Outspeed ${th.name}"
        }
        if (!ok) continue
        out += GoalOption(SpreadGoal.Outspeed(th.id, mode), label, "Speed ${me.speed} vs ${s}", th.name)
        speedGoals++
    }
    // KO: its best move by lowest roll, reachable with full investment in that move's stat, not reached now.
    if (!me.support) {
        var koGoals = 0
        val stat = if (me.physical) Stat.ATK else Stat.SPA
        val strong = withSp(b, slot, slot.sp.with(stat, max).let { legalTotal(b, it, keep = stat) }) ?: return out
        for (th in b.threats) {
            if (koGoals >= GOALS_PER_KIND) break
            if (th.id == me.id) continue
            val moves = me.damaging.filter { it.category == (if (stat == Stat.ATK) "Physical" else "Special") && it.id != FAKE_OUT }
            val move = moves.maxByOrNull { hitPercent(b, strong, th, it).first } ?: continue
            val nowMin = hitPercent(b, me, th, move).first
            val topMin = hitPercent(b, strong, th, move).first
            val hits = when { topMin >= 100.0 && nowMin < 100.0 -> 1; topMin >= 50.0 && nowMin < 50.0 -> 2; else -> continue }
            out += GoalOption(SpreadGoal.Ko(th.id, move.id, hits), "${if (hits == 1) "OHKO" else "2HKO"} ${th.name} with ${move.name}", "now ${pct(nowMin)}", th.name)
            koGoals++
        }
    }
    return out
}

/** [sp] cut to the rules' total, taking points off the stats other than [keep] (HP last). */
private fun legalTotal(b: DefaultTeamBrain, sp: Stats, keep: Stat? = null): Stats {
    var s = sp
    val total = b.data.rules.maxSpTotal
    for (st in listOf(Stat.SPE, Stat.ATK, Stat.SPA, Stat.SPD, Stat.DEF, Stat.HP)) {
        if (s.total <= total) break
        if (st == keep) continue
        s = s.with(st, maxOf(0, s[st] - (s.total - total)))
    }
    return s
}

/**
 * The cheapest legal spread for slot [i] that meets [goals] (up to 3, the first matters most), nature kept: each goal's least SP read off
 * the calc (HP traded against Def or Sp. Def for survive goals), the smallest total wins. When the goals can't all fit, the largest set
 * of them that fits is kept, earlier goals first, and the rest say why. The SP left over go to useful stats: the attacking stat its
 * moves use (attackers only), then HP, then the defences; never Speed.
 */
fun makeSpread(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, goals: List<SpreadGoal>): MadeSpread? {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return null
    val me = b.member(slot) ?: return null
    val max = b.data.rules.maxSpPerStat
    val total = b.data.rules.maxSpTotal
    val wanted = goals.take(3)
    var best: Pair<List<SpreadGoal>, Stats>? = null
    // Largest subsets first, earlier goals first: the first that fits is the answer.
    val subsets = (wanted.size downTo 0).flatMap { k -> combinations(wanted.indices.toList(), k) }
    for (sub in subsets) {
        val sp = cheapest(b, slot, me, sub.map { wanted[it] }, max, total) ?: continue
        best = sub.map { wanted[it] } to sp
        break
    }
    val (met, base) = best ?: (emptyList<SpreadGoal>() to Stats.ZERO)
    val (sp, rest) = fillRest(b, me, base, max, total, speedMode(wanted))
    val final = withSp(b, slot, sp) ?: return null
    val results = wanted.map { g -> result(b, final, g, g in met || cheapest(b, slot, me, listOf(g), max, total) != null, slot) }
    return MadeSpread(sp, results, rest)
}

private fun speedMode(goals: List<SpreadGoal>): SpeedMode? = goals.filterIsInstance<SpreadGoal.Outspeed>().firstOrNull()?.mode

/** The least-SP spread meeting every goal in [goals], or null when none fits the rules. */
private fun cheapest(b: DefaultTeamBrain, slot: TeamSlot, me: Member, goals: List<SpreadGoal>, max: Int, total: Int): Stats? {
    val zero = Stats.ZERO
    fun member(sp: Stats) = withSp(b, slot, sp)
    // Speed: the least Spe SP (Trick Room: 0, and it must already be slower).
    var spe = 0
    for (g in goals.filterIsInstance<SpreadGoal.Outspeed>()) {
        val th = threat(b, g.threatId) ?: return null
        spe = when (g.mode) {
            SpeedMode.TRICK_ROOM -> if ((member(zero)?.speed ?: return null) < th.speed) spe else return null
            SpeedMode.TAILWIND -> maxOf(spe, (0..max).firstOrNull { (member(zero.copy(spe = it))?.speed ?: 0) * 2 > th.speed } ?: return null)
            SpeedMode.PLAIN -> maxOf(spe, (0..max).firstOrNull { (member(zero.copy(spe = it))?.speed ?: 0) > th.speed } ?: return null)
        }
    }
    if (goals.any { it is SpreadGoal.Outspeed && it.mode == SpeedMode.TRICK_ROOM }) spe = 0
    // KO: the least points in the move's stat.
    var atk = 0
    var spa = 0
    for (g in goals.filterIsInstance<SpreadGoal.Ko>()) {
        val th = threat(b, g.threatId) ?: return null
        val move = b.data.movesById[g.moveId] ?: return null
        val stat = if (move.category == "Physical") Stat.ATK else Stat.SPA
        val need = (0..max).firstOrNull { v -> member(zero.with(stat, v))?.let { hitPercent(b, it, th, move).first * g.hits >= 100.0 } == true } ?: return null
        if (stat == Stat.ATK) atk = maxOf(atk, need) else spa = maxOf(spa, need)
    }
    // Survive: for each HP, the least Def and Sp. Def that keep every hit under 100% at its top roll.
    val survive = goals.filterIsInstance<SpreadGoal.Survive>().map { g ->
        val th = threat(b, g.threatId) ?: return null
        th to (b.data.movesById[g.moveId] ?: return null)
    }
    var bestSp: Stats? = null
    for (hp in 0..max) {
        var def = 0
        var spd = 0
        var ok = true
        for ((th, move) in survive) {
            val stat = if (move.category == "Physical") Stat.DEF else Stat.SPD
            val other = if (stat == Stat.DEF) spd else def
            val need = (0..max).firstOrNull { v ->
                val sp = zero.copy(hp = hp).with(stat, v).with(if (stat == Stat.DEF) Stat.SPD else Stat.DEF, other)
                member(sp)?.let { hitPercent(b, th, it, move).second < 100.0 } == true
            }
            if (need == null) { ok = false; break }
            if (stat == Stat.DEF) def = maxOf(def, need) else spd = maxOf(spd, need)
        }
        if (!ok) continue
        val sp = Stats(if (survive.isEmpty()) 0 else hp, atk, def, spa, spd, spe)
        if (sp.total <= total && (bestSp == null || sp.total < bestSp.total)) bestSp = sp
        if (survive.isEmpty()) break
    }
    return bestSp
}

/**
 * [base] with the points left over put where they help: the attacking stat its moves use (attackers only), then HP, then the defences
 * by the spread's lean; never Speed, never an attacking stat it doesn't use. Returns the spread and a line saying where they went.
 */
private fun fillRest(b: DefaultTeamBrain, me: Member, base: Stats, max: Int, total: Int, mode: SpeedMode?): Pair<Stats, String> {
    var sp = base
    val order = buildList {
        if (!me.support) add(if (me.physical) Stat.ATK else Stat.SPA)
        add(Stat.HP)
        if (me.stats.def <= me.stats.spd) { add(Stat.DEF); add(Stat.SPD) } else { add(Stat.SPD); add(Stat.DEF) }
    }
    val added = LinkedHashMap<Stat, Int>()
    for (st in order) {
        val left = total - sp.total
        if (left <= 0) break
        val add = minOf(left, max - sp[st])
        if (add > 0) { sp = sp.with(st, sp[st] + add); added[st] = add }
    }
    val words = added.entries.joinToString(", ") { "${it.value} ${it.key.short}" }
    val tail = if (mode == SpeedMode.TRICK_ROOM) "; no Speed under Trick Room" else ""
    return sp to (if (words.isEmpty()) "No points left over" else "Rest: $words$tail")
}

/** [possible]: the goal fits the rules on its own, so a miss comes from the other goals. */
private fun result(b: DefaultTeamBrain, me: Member, g: SpreadGoal, possible: Boolean, slot: TeamSlot): GoalResult {
    val th = threat(b, g.threatId) ?: return GoalResult(g, false, "Not in the top threats any more")
    return when (g) {
        is SpreadGoal.Survive -> {
            val move = b.data.movesById[g.moveId]!!
            val top = hitPercent(b, th, me, move).second
            val met = top < 100.0
            GoalResult(g, met, if (met) "Survives ${th.name}'s ${move.name}: top roll ${pct(top)}" else whyNot(possible, "Survive ${th.name}'s ${move.name}", "top roll ${pct(top)}"))
        }
        is SpreadGoal.Outspeed -> {
            val met = when (g.mode) { SpeedMode.TRICK_ROOM -> me.speed < th.speed; SpeedMode.TAILWIND -> me.speed * 2 > th.speed; SpeedMode.PLAIN -> me.speed > th.speed }
            val what = when (g.mode) {
                SpeedMode.TRICK_ROOM -> "Moves before ${th.name} under Trick Room"
                SpeedMode.TAILWIND -> "Outspeeds ${th.name} under Tailwind"
                SpeedMode.PLAIN -> "Outspeeds ${th.name}"
            }
            val numbers = "Speed ${me.speed} vs ${th.speed}"
            val noReach = g.mode == SpeedMode.TRICK_ROOM && !met && slot.nature.minus != Stat.SPE
            GoalResult(g, met, if (met) "$what ($numbers)" else if (noReach) "Can't move before ${th.name} under Trick Room with ${slot.nature.displayName}: $numbers at 0 Speed SP; a −Speed nature helps" else whyNot(possible, what.replace("Outspeeds", "Outspeed").replace("Moves", "Move"), numbers))
        }
        is SpreadGoal.Ko -> {
            val move = b.data.movesById[g.moveId]!!
            val low = hitPercent(b, me, th, move).first
            val met = low * g.hits >= 100.0
            val ko = if (g.hits == 1) "OHKO" else "2HKO"
            GoalResult(g, met, if (met) "${ko}s ${th.name} with ${move.name}: lowest roll ${pct(low)}" else whyNot(possible, "$ko ${th.name} with ${move.name}", "lowest roll ${pct(low)}"))
        }
    }
}

/** "Not with the other goals: Outspeed Dragapult (Speed 120 vs 169)" when it fits alone, else "Not possible within the SP rules: …". */
private fun whyNot(possible: Boolean, what: String, numbers: String): String =
    if (possible) "Not with the other goals: $what ($numbers)" else "Not possible within the SP rules: $what ($numbers)"
