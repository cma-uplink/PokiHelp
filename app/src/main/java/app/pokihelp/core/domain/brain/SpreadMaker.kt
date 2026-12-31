package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.feature.calc.firstTrue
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
    /**
     * S1: live the threat's [moveId] at its top roll (only when it moves first, [foeFirst], read on the team when the goal was offered),
     * then OHKO it with [myMoveId] at the lowest roll.
     */
    data class LiveThenKo(override val threatId: String, val moveId: String, val myMoveId: String, val foeFirst: Boolean) : SpreadGoal
    /** S2: live the threat's [moveId] and [partnerId]'s [partnerMoveId] in one turn (both top rolls together under 100%). */
    data class TwoHits(override val threatId: String, val moveId: String, val partnerId: String, val partnerMoveId: String) : SpreadGoal
}

/** Where a goal stands for the set as it is: [REACH] Stat Points can meet it, [MET] it already holds, [NO] no legal spread meets it. */
enum class GoalState { REACH, MET, NO }

/**
 * A goal to offer, with its label ("Survive Sneasler's Close Combat"), where the set stands now ("now 112%"), its [chip]: the short
 * name a one-line goal row shows ("Sneasler"), its [state] and, for [GoalState.NO], [why] ("No spread survives Sneasler's Dire Claw:
 * top roll 131% at full bulk, 4× weak"). [detail]: the threat's attack or the Speed it is about, for the full list ("Dire Claw").
 */
data class GoalOption(
    val goal: SpreadGoal, val label: String, val now: String, val chip: String = label, val state: GoalState = GoalState.REACH,
    val why: String? = null, val detail: String = "",
)

/** One goal's result: [met], with the numbers ("Survives Sneasler's Close Combat: top roll 91%"), or why not; [hint]: S3's near miss for a miss. */
data class GoalResult(val goal: SpreadGoal, val met: Boolean, val text: String, val hint: String? = null)

/**
 * The made spread (legal: each stat at most the rules' cap, the total at most the rules' total), its results and where the rest went.
 * [need]: the points the met goals need; [spare]: the rest, which [rest] placed (so [sp] is always the full spread).
 */
data class MadeSpread(val sp: Stats, val results: List<GoalResult>, val rest: String, val spare: Int = 0, val need: Stats = sp)

/** The most threats a goal list reads (the shared Top 10–50 choice). */
const val SPREAD_THREATS_MAX = 50

private fun Stats.with(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

/** The first [top] threats as members (the brain's scored 20 when that is enough). */
internal fun topThreats(b: DefaultTeamBrain, top: Int): List<Member> =
    if (top <= b.threats.size) b.threats.take(top) else b.allThreats.take(minOf(top, SPREAD_THREATS_MAX)).mapNotNull(b::member)

internal fun threat(b: DefaultTeamBrain, id: String): Member? =
    b.threats.firstOrNull { it.id == id } ?: topThreats(b, SPREAD_THREATS_MAX).firstOrNull { it.id == id }

private fun hit(b: DefaultTeamBrain, att: Member, def: Member, move: Move) = calcMoveDamage(
    if (def.ability == INTIMIDATE) att.attackerIntimidated else att.attacker, def.defender, move,
    Field(doubles = b.doubles, weather = duelWeather(att, def)), b.data.typeChart,
)

/** [att]'s hit with [move] on [def] as a percent of HP: (lowest roll, top roll). Intimidate on [def] lowers a physical hit, as in duels. */
private fun hitPercent(b: DefaultTeamBrain, att: Member, def: Member, move: Move): Pair<Double, Double> =
    hit(b, att, def, move).let { it.minPercent to it.maxPercent }

/** The stat whose points make [m] hit harder: Final Gambit deals the user's HP. */
private fun statFor(m: Move): Stat = when { m.id == FINAL_GAMBIT -> Stat.HP; m.category == "Physical" -> Stat.ATK; else -> Stat.SPA }

private fun pct(v: Double) = "${v.roundToInt()}%"

/** [slot] with Stat Points [sp] as a member; null when it is not in the data. */
private fun withSp(b: DefaultTeamBrain, slot: TeamSlot, sp: Stats): Member? = memberFacts(b.data, slot.copy(sp = sp))

/** How [me] reads Speed on team [ms]: the team's mode, but a member too fast for Trick Room (not its setter) plays outside it. */
internal fun memberSpeedMode(me: Member, ms: List<Member>): SpeedMode = when (speedPlan(ms)) {
    SpeedPlan.TRICK_ROOM -> if (me.planSpeed < TRICK_ROOM_TOO_FAST || Role.TRICK_ROOM in me.roles) SpeedMode.TRICK_ROOM else SpeedMode.PLAIN
    SpeedPlan.TAILWIND -> SpeedMode.TAILWIND
    else -> if (!isDual(ms)) SpeedMode.PLAIN else if (me.slow) SpeedMode.TRICK_ROOM else SpeedMode.TAILWIND
}

private class SpeedGoal(val label: String, val met: Boolean, val reach: Boolean, val why: String)

/**
 * Every goal for slot [i] against the first [top] threats (owner 2026-12-27: all three kinds, every threat, never capped): survive
 * each threat's strongest live attack, move before it under the member's speed mode (under Trick Room: be slower), and KO it with
 * the member's best move (OHKO when full investment reaches it, else 2HKO). Each says whether it already holds, Stat Points can meet
 * it, or it can't be met and why. Within a kind: reachable first, then met, then impossible, most used first in each.
 */
fun spreadGoals(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, top: Int = SCORED_THREATS): List<GoalOption> {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return emptyList()
    val me = b.member(slot) ?: return emptyList()
    val ms = b.membersOf(team)
    val max = b.data.rules.maxSpPerStat
    val zero = Stats.ZERO
    val threats = topThreats(b, top).filter { it.id != me.id }
    val survive = ArrayList<GoalOption>()
    val speed = ArrayList<GoalOption>()
    val ko = ArrayList<GoalOption>()
    // Survive: each threat's strongest live move into the set as it is; full HP and the matching defence is the most any spread does.
    val bulkyPhys = withSp(b, slot, zero.copy(hp = max, def = max)) ?: return emptyList()
    val bulkySpec = withSp(b, slot, zero.copy(hp = max, spd = max)) ?: return emptyList()
    for (th in threats) {
        val move = th.damaging.filter { liveMove(b, th, it.id) }.maxByOrNull { hitPercent(b, th, me, it).second } ?: continue
        val now = hitPercent(b, th, me, move).second
        val best = hit(b, th, if (move.category == "Physical") bulkyPhys else bulkySpec, move)
        val label = "Survive ${th.name}'s ${move.name}"
        val goal = SpreadGoal.Survive(th.id, move.id)
        survive += when {
            now < 100.0 -> GoalOption(goal, label, "top roll ${pct(now)}", th.name, GoalState.MET, detail = move.name)
            best.maxPercent < 100.0 -> GoalOption(goal, label, "now ${pct(now)}", th.name, detail = move.name)
            else -> {
                val eff = best.hits.firstOrNull()?.effectiveness ?: 1.0
                val weak = if (eff >= 4.0) ", 4× weak" else if (eff >= 2.0) ", 2× weak" else ""
                val why = "No spread survives ${th.name}'s ${move.name}: top roll ${pct(best.maxPercent)} at full bulk$weak"
                GoalOption(goal, label, "now ${pct(now)}", th.name, GoalState.NO, why, move.name)
            }
        }
    }
    // Move before, by the member's speed mode (Trick Room: be slower; Tailwind: doubled).
    val mode = memberSpeedMode(me, ms)
    val slowest = withSp(b, slot, slot.sp.copy(spe = 0))?.speed ?: me.speed
    val fastest = withSp(b, slot, slot.sp.copy(spe = max))?.speed ?: me.speed
    for (th in threats) {
        val s = th.speed
        val goal = SpreadGoal.Outspeed(th.id, mode)
        val g = when (mode) {
            SpeedMode.TRICK_ROOM -> SpeedGoal(
                "Move before ${th.name} under Trick Room", me.speed < s, slowest < s,
                "Can't be slower than ${th.name}: Speed $slowest at 0 SP vs $s" + if (slot.nature.minus != Stat.SPE) "; a −Speed nature helps" else "",
            )
            SpeedMode.TAILWIND -> SpeedGoal("Outspeed ${th.name} under Tailwind", me.speed * 2 > s, fastest * 2 > s, "Can't outspeed ${th.name} under Tailwind: ${fastest * 2} at 32 SP vs $s")
            SpeedMode.PLAIN -> SpeedGoal("Outspeed ${th.name}", me.speed > s, fastest > s, "Can't outspeed ${th.name}: Speed $fastest at 32 SP vs $s")
        }
        val numbers = "Speed ${me.speed} vs $s"
        speed += when {
            g.met -> GoalOption(goal, g.label, numbers, th.name, GoalState.MET, detail = "Speed $s")
            g.reach -> GoalOption(goal, g.label, numbers, th.name, detail = "Speed $s")
            else -> GoalOption(goal, g.label, numbers, th.name, GoalState.NO, g.why, "Speed $s")
        }
    }
    // KO: its best damaging move into each threat by lowest roll at full investment in that move's stat (Fake Out left out).
    val moves = me.damaging.filter { it.id != FAKE_OUT }
    fun statOf(m: Move) = if (m.category == "Physical") Stat.ATK else Stat.SPA
    val strong = listOf(Stat.ATK, Stat.SPA).associateWith { st -> withSp(b, slot, legalTotal(b, slot.sp.with(st, max), keep = st)) }
    for (th in threats) {
        val move = moves.maxByOrNull { m -> strong[statOf(m)]?.let { hitPercent(b, it, th, m).first } ?: 0.0 } ?: break
        val stat = statOf(move)
        val nowMin = hitPercent(b, me, th, move).first
        val top2 = strong[stat]?.let { hitPercent(b, it, th, move) } ?: (nowMin to nowMin)
        val hits = if (top2.first >= 100.0) 1 else 2
        val goal = SpreadGoal.Ko(th.id, move.id, hits)
        val label = "${if (hits == 1) "OHKO" else "2HKO"} ${th.name} with ${move.name}"
        ko += when {
            nowMin * hits >= 100.0 -> GoalOption(goal, label, "lowest roll ${pct(nowMin)}", th.name, GoalState.MET, detail = move.name)
            top2.first * hits >= 100.0 -> GoalOption(goal, label, "now ${pct(nowMin)}", th.name, detail = move.name)
            else -> GoalOption(
                goal, label, "now ${pct(nowMin)}", th.name, GoalState.NO,
                "No 2HKO on ${th.name}: ${move.name} does ${pct(top2.first)}–${pct(top2.second)} at 32 ${stat.short}", move.name,
            )
        }
    }
    // Final Gambit has no power of its own, so it is offered beside the best move: it deals the user's HP, once.
    me.moves.firstOrNull { it.id == FINAL_GAMBIT }?.let { gambit ->
        val full = withSp(b, slot, slot.sp.copy(hp = max)) ?: me
        for (th in threats) {
            // Held at 1 HP by its sash or Sturdy, it does not trade.
            if (th.slot.item == "focussash" || th.ability == "sturdy") continue
            val now = hitPercent(b, me, th, gambit).first
            val best = hitPercent(b, full, th, gambit).first
            val goal = SpreadGoal.Ko(th.id, gambit.id, 1)
            val label = "OHKO ${th.name} with ${gambit.name}"
            ko += when {
                now >= 100.0 -> GoalOption(goal, label, "${pct(now)} from full HP", th.name, GoalState.MET, detail = gambit.name)
                best >= 100.0 -> GoalOption(goal, label, "now ${pct(now)}", th.name, detail = gambit.name)
                else -> GoalOption(
                    goal, label, "now ${pct(now)}", th.name, GoalState.NO,
                    if (best <= 0.0) "${th.name} is immune to ${gambit.name}" else "${gambit.name} does ${pct(best)} to ${th.name} at 32 HP", gambit.name,
                )
            }
        }
    }
    fun List<GoalOption>.ordered() = sortedBy { it.state.ordinal }
    return survive.ordered() + speed.ordered() + ko.ordered()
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

/** Up to this many goals every subset is tried; more go to [mostGoals]. */
private const val FEW_GOALS = 3

/** Missed goals of a long list that are asked for a near miss, the most used first. */
private const val HINTS_MAX = 5

/**
 * The cheapest legal spread for slot [i] that meets [goals] (any number, the first matters most), nature kept: each goal's least SP read
 * off the calc (HP traded against Def or Sp. Def for survive goals), the smallest total wins. When the goals can't all fit, the largest set
 * of them that fits is kept, earlier goals first, and the rest say why. The SP left over go to useful stats: the attacking stat its
 * moves use (attackers only), then HP, then the defences; never Speed.
 */
fun makeSpread(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, goals: List<SpreadGoal>): MadeSpread? {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return null
    val me = b.member(slot) ?: return null
    val max = b.data.rules.maxSpPerStat
    val total = b.data.rules.maxSpTotal
    val wanted = goals.distinct()
    val many = if (wanted.size > FEW_GOALS) mostGoals(b, slot, me, wanted, max, total) else null
    val (met, base) = if (many != null) many.met to many.sp else {
        // Largest subsets first, earlier goals first: the first that fits is the answer.
        (wanted.size downTo 0).asSequence().flatMap { k -> combinations(wanted.indices.toList(), k).asSequence() }
            .firstNotNullOfOrNull { sub -> sub.map { wanted[it] }.let { g -> cheapest(b, slot, me, g, max, total)?.let { g to it } } }
            ?: (emptyList<SpreadGoal>() to Stats.ZERO)
    }
    val (sp, rest) = fillRest(b, me, base, max, total, speedMode(wanted))
    val final = withSp(b, slot, sp) ?: return null
    val results = wanted.map { g -> result(b, final, g, g in met || (many?.alone?.get(g) ?: (cheapest(b, slot, me, listOf(g), max, total) != null)), slot) }
    var hints = 0
    val told = results.map { r -> if (r.met || hints++ >= HINTS_MAX) r else r.copy(hint = missHint(b, team, i, team[i].copy(sp = sp), final, r.goal)) }
    return MadeSpread(sp, told, rest, total - base.total, base)
}

private fun speedMode(goals: List<SpreadGoal>): SpeedMode? = goals.filterIsInstance<SpreadGoal.Outspeed>().firstOrNull()?.mode

/** S1 as its parts: live the hit (only when the foe moves first) and the OHKO; other goals as they are. */
private fun expand(g: SpreadGoal): List<SpreadGoal> = when (g) {
    is SpreadGoal.LiveThenKo -> listOfNotNull(SpreadGoal.Survive(g.threatId, g.moveId).takeIf { g.foeFirst }, SpreadGoal.Ko(g.threatId, g.myMoveId, 1))
    else -> listOf(g)
}

/** A goal no number of points meets. */
private const val NEVER = Int.MAX_VALUE / 4

/** A goal kept counts this much; its place in the list only settles ties (earlier wins). */
private const val GOAL_WEIGHT = 100_000

/** [mostGoals]' answer: the goals [met] by [sp], and for each simple goal whether some spread meets it [alone]. */
private class Most(val met: List<SpreadGoal>, val sp: Stats, val alone: Map<SpreadGoal, Boolean>)

/** What one simple goal needs: points in one stat, or for a survive goal the points in its defence for each HP value. */
private class Need(val goal: SpreadGoal, val stat: Stat, val weight: Int, val byHp: IntArray)

/**
 * The spread that meets the most of [goals], however many ("Select all"), then the one with the fewest points. Every goal's need is
 * read off the calc once; then all attack, Speed and bulk splits that change something are compared, so the count is the best there is.
 * Hit-back and two-hit goals tie several stats together: each set of them (the first [FEW_GOALS]) is tried as a floor for the rest.
 */
private fun mostGoals(b: DefaultTeamBrain, slot: TeamSlot, me: Member, goals: List<SpreadGoal>, max: Int, total: Int): Most {
    val members = HashMap<Stats, Member?>()
    fun member(sp: Stats) = members.getOrPut(sp) { withSp(b, slot, sp) }
    val zero = Stats.ZERO
    fun flat(v: Int?) = IntArray(max + 1) { v ?: NEVER }
    val tied = goals.filter { it is SpreadGoal.LiveThenKo || it is SpreadGoal.TwoHits }.take(FEW_GOALS)
    val needs = goals.mapIndexedNotNull { place, g ->
        val th = threat(b, g.threatId) ?: return@mapIndexedNotNull null
        val weight = GOAL_WEIGHT + goals.size - place
        when (g) {
            is SpreadGoal.Outspeed -> Need(g, Stat.SPE, weight, flat(when (g.mode) {
                SpeedMode.TRICK_ROOM -> 0.takeIf { (member(zero)?.speed ?: NEVER) < th.speed }
                SpeedMode.TAILWIND -> firstTrue(0, max) { (member(zero.copy(spe = it))?.speed ?: 0) * 2 > th.speed }
                SpeedMode.PLAIN -> firstTrue(0, max) { (member(zero.copy(spe = it))?.speed ?: 0) > th.speed }
            }))
            is SpreadGoal.Ko -> b.data.movesById[g.moveId]?.let { move ->
                val stat = statFor(move)
                Need(g, stat, weight, flat(firstTrue(0, max) { v -> member(zero.with(stat, v))?.let { hitPercent(b, it, th, move).first * g.hits >= 100.0 } == true }))
            }
            is SpreadGoal.Survive -> b.data.movesById[g.moveId]?.let { move ->
                val stat = if (move.category == "Physical") Stat.DEF else Stat.SPD
                // More HP never needs more defence, so the need only walks down.
                val byHp = IntArray(max + 1) { NEVER }
                var v = max
                for (hp in 0..max) {
                    fun lives(d: Int) = member(zero.copy(hp = hp).with(stat, d))?.let { hitPercent(b, th, it, move).second < 100.0 } == true
                    if (!lives(v)) continue
                    while (v > 0 && lives(v - 1)) v--
                    byHp[hp] = v
                }
                Need(g, stat, weight, byHp)
            }
            else -> null
        }
    }
    // A Trick Room goal wants no Speed at all.
    val slow = goals.any { it is SpreadGoal.Outspeed && it.mode == SpeedMode.TRICK_ROOM }
    var bestScore = -1
    var best = emptyList<SpreadGoal>() to zero
    val floors = (tied.size downTo 0).flatMap { k -> combinations(tied.indices.toList(), k) }.map { sub -> sub.map { tied[it] } }
    for (kept in floors) {
        val floor = if (kept.isEmpty()) zero else cheapest(b, slot, me, kept, max, total) ?: continue
        if (slow && floor.spe > 0) continue
        val sure = kept.sumOf { GOAL_WEIGHT + goals.size - goals.indexOf(it) }
        fun gained(stat: Stat, v: Int, hp: Int = 0) = needs.sumOf { if (it.stat == stat && it.byHp[hp] <= v) it.weight else 0 }
        // The best bulk within each budget, the fewest points on a tie.
        val budget = total
        val bulkScore = IntArray(budget + 1) { -1 }
        val bulk = arrayOfNulls<Stats>(budget + 1)
        for (hp in floor.hp..max) {
            val trade = gained(Stat.HP, hp)
            val def = IntArray(max + 1) { trade + gained(Stat.DEF, it, hp) }
            val spd = IntArray(max + 1) { gained(Stat.SPD, it, hp) }
            for (d in floor.def..max) for (p in floor.spd..max) {
                val sum = hp + d + p
                if (sum <= budget && def[d] + spd[p] > bulkScore[sum]) { bulkScore[sum] = def[d] + spd[p]; bulk[sum] = Stats(hp, 0, d, 0, p, 0) }
            }
        }
        for (s in 1..budget) if (bulkScore[s - 1] >= bulkScore[s]) { bulkScore[s] = bulkScore[s - 1]; bulk[s] = bulk[s - 1] }
        fun values(stat: Stat) = (listOf(floor[stat]) + needs.filter { it.stat == stat && it.byHp[0] in floor[stat]..max }.map { it.byHp[0] }).distinct().sorted().map { it to gained(stat, it) }
        val speeds = if (slow) listOf(0 to gained(Stat.SPE, 0)) else values(Stat.SPE)
        for ((atk, a) in values(Stat.ATK)) for ((spa, c) in values(Stat.SPA)) for ((spe, f) in speeds) {
            val left = total - atk - spa - spe
            if (left < 0 || bulkScore[left] < 0) continue
            val score = sure + a + c + f + bulkScore[left]
            val sp = bulk[left]!!.copy(atk = atk, spa = spa, spe = spe)
            if (score < bestScore || score == bestScore && sp.total >= best.second.total) continue
            bestScore = score
            best = kept + needs.filter { it.byHp[sp.hp] <= sp[it.stat] }.map { it.goal } to sp
        }
    }
    return Most(best.first, best.second, needs.associate { n -> n.goal to n.byHp.indices.any { it + n.byHp[it] <= total } })
}

/** The least-SP spread meeting every goal in [goals0], or null when none fits the rules. */
private fun cheapest(b: DefaultTeamBrain, slot: TeamSlot, me: Member, goals0: List<SpreadGoal>, max: Int, total: Int): Stats? {
    val goals = goals0.flatMap(::expand)
    val two = goals.filterIsInstance<SpreadGoal.TwoHits>().map { g ->
        val a = threat(b, g.threatId) ?: return null
        val c = threat(b, g.partnerId) ?: return null
        Triple(a, b.data.movesById[g.moveId] ?: return null, c to (b.data.movesById[g.partnerMoveId] ?: return null))
    }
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
    var minHp = 0
    for (g in goals.filterIsInstance<SpreadGoal.Ko>()) {
        val th = threat(b, g.threatId) ?: return null
        val move = b.data.movesById[g.moveId] ?: return null
        val stat = statFor(move)
        val need = (0..max).firstOrNull { v -> member(zero.with(stat, v))?.let { hitPercent(b, it, th, move).first * g.hits >= 100.0 } == true } ?: return null
        when (stat) { Stat.HP -> minHp = maxOf(minHp, need); Stat.ATK -> atk = maxOf(atk, need); else -> spa = maxOf(spa, need) }
    }
    // Survive: for each HP, the least Def and Sp. Def that keep every hit under 100% at its top roll.
    val survive = goals.filterIsInstance<SpreadGoal.Survive>().map { g ->
        val th = threat(b, g.threatId) ?: return null
        th to (b.data.movesById[g.moveId] ?: return null)
    }
    var bestSp: Stats? = null
    for (hp in minHp..max) {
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
        var sp = Stats(if (survive.isEmpty() && two.isEmpty()) minHp else hp, atk, def, spa, spd, spe)
        // S2: both hits together, from the defences the single goals already need.
        for ((a, ma, cm) in two) { sp = cheapestTwo(b, slot, sp, a, ma, cm.first, cm.second, hpOverride = hp) ?: break }
        if (two.isNotEmpty() && two.any { (a, ma, cm) -> memberFacts(b.data, slot.copy(sp = sp))?.let { m -> twoTop(b, m, a, ma, cm.first, cm.second).let { it.first + it.second >= 100.0 } } != false }) continue
        if (sp.total <= total && (bestSp == null || sp.total < bestSp.total)) bestSp = sp
        if (survive.isEmpty() && two.isEmpty()) break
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
        is SpreadGoal.LiveThenKo -> {
            val move = b.data.movesById[g.moveId]!!
            val mine = b.data.movesById[g.myMoveId]!!
            val top = hitPercent(b, th, me, move).second
            val low = hitPercent(b, me, th, mine).first
            val met = (!g.foeFirst || top < 100.0) && low >= 100.0
            val text = when {
                met && g.foeFirst -> "Lives ${th.name}'s ${move.name} (top roll ${pct(top)}), then OHKOs it with ${mine.name} (lowest roll ${pct(low)})"
                met -> "Moves first: OHKOs ${th.name} with ${mine.name} (lowest roll ${pct(low)})"
                g.foeFirst -> whyNot(possible, "Live ${th.name}'s ${move.name}, then OHKO it", "top roll ${pct(top)}, lowest roll ${pct(low)}")
                else -> whyNot(possible, "OHKO ${th.name} with ${mine.name}", "lowest roll ${pct(low)}")
            }
            GoalResult(g, met, text)
        }
        is SpreadGoal.TwoHits -> {
            val c = threat(b, g.partnerId) ?: return GoalResult(g, false, "Not in the top threats any more")
            val ma = b.data.movesById[g.moveId]!!
            val mc = b.data.movesById[g.partnerMoveId]!!
            val (x, y) = twoTop(b, me, th, ma, c, mc)
            val met = x + y < 100.0
            val what = "${th.name}'s ${ma.name} + ${c.name}'s ${mc.name}"
            GoalResult(g, met, if (met) "Lives $what together: top rolls ${pct(x)} + ${pct(y)} = ${pct(x + y)}" else whyNot(possible, "Live $what together", "top rolls ${pct(x + y)}"))
        }
    }
}

/** S3 for a missed goal: the item swap or teammate's support that fixes it ([goalHint]), or null. */
private fun missHint(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, slot: TeamSlot, me: Member, g: SpreadGoal): String? {
    val th = threat(b, g.threatId) ?: return null
    val moves = b.data.movesById
    return when (g) {
        is SpreadGoal.Survive -> goalHint(b, team, i, slot, me, th, moves[g.moveId], null)
        is SpreadGoal.Ko -> if (g.hits == 1 && g.moveId != FINAL_GAMBIT) goalHint(b, team, i, slot, me, th, null, moves[g.moveId]) else null
        is SpreadGoal.LiveThenKo -> goalHint(b, team, i, slot, me, th, moves[g.moveId].takeIf { g.foeFirst }, moves[g.myMoveId])
        is SpreadGoal.TwoHits -> threat(b, g.partnerId)?.let { c -> moves[g.partnerMoveId]?.let { goalHint(b, team, i, slot, me, th, moves[g.moveId], null, c to it) } }
        is SpreadGoal.Outspeed -> null
    }
}

/** "Not with the other goals: Outspeed Dragapult (Speed 120 vs 169)" when it fits alone, else "Not possible within the SP rules: …". */
private fun whyNot(possible: Boolean, what: String, numbers: String): String =
    if (possible) "Not with the other goals: $what ($numbers)" else "Not possible within the SP rules: $what ($numbers)"
