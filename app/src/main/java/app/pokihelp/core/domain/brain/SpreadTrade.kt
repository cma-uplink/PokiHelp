package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.effectivePriority
import kotlin.math.roundToInt

/** Live-it-then-KO and two-hit goal rows' list length: the most used first. */
const val TRADE_GOALS_MAX = 12

private fun pct(v: Double) = "${v.roundToInt()}%"

private fun hitOf(b: DefaultTeamBrain, att: Member, def: Member, move: Move, helping: Boolean = false) = calcMoveDamage(
    if (def.ability == INTIMIDATE) att.attackerIntimidated else att.attacker, def.defender, move,
    Field(doubles = b.doubles, weather = duelWeather(att, def), helpingHand = helping && b.doubles), b.data.typeChart,
)

/** [att]'s [move] into [def] as percent of HP: (lowest roll, top roll), doubles spread moves at ×0.75 as in duels. */
internal fun tradeHit(b: DefaultTeamBrain, att: Member, def: Member, move: Move): Pair<Double, Double> = hitOf(b, att, def, move).let { it.minPercent to it.maxPercent }

/**
 * Whether [th]'s [move] lands before [me]'s [mine] (S1), on [team]: priority first, a priority move into a member guarded by Armor Tail,
 * Queenly Majesty or Dazzling (its own or a partner's, Mold Breaker aside) or by its team's Psychic Terrain does nothing (then the foe
 * never hits: no need to survive); then Speed by the member's speed mode (Trick Room: the slower first; Tailwind doubles it). A tie
 * counts as the foe first. Second: the words.
 */
internal fun foeFirst(b: DefaultTeamBrain, me: Member, team: List<Member>, th: Member, move: Move, mine: Move): Pair<Boolean, String> {
    val terrain = if (team.any { it.ability == "psychicsurge" }) Terrain.PSYCHIC else Terrain.NONE
    val fp = effectivePriority(move, th.ability, 100.0, terrain)
    val mp = effectivePriority(mine, me.ability, 100.0, terrain)
    if (fp > 0 && th.ability !in MOLD_BREAKERS) {
        val guard = team.firstOrNull { it.ability in PRIORITY_BLOCKERS }
        if (guard != null) return false to "${move.name} is blocked by ${guard.name}'s ${b.data.abilitiesById[guard.ability]?.name ?: guard.ability}"
        if (terrain == Terrain.PSYCHIC && me.grounded) return false to "${move.name} is blocked by Psychic Terrain"
    }
    if (fp != mp) return (fp > mp) to (if (fp > mp) "${move.name} has priority" else "${mine.name} has priority")
    val mode = memberSpeedMode(me, team)
    val mySpeed = if (mode == SpeedMode.TAILWIND) me.speed * 2 else me.speed
    val tr = mode == SpeedMode.TRICK_ROOM
    val first = if (tr) th.speed <= mySpeed else th.speed >= mySpeed
    val room = if (tr) ", Trick Room" else ""
    return first to (if (first) "${th.name} moves first (${th.speed} vs $mySpeed$room)" else "moves first ($mySpeed vs ${th.speed}$room)")
}

/** The member's best move into [th] by lowest roll at full investment (Fake Out left out). */
private fun bestBack(b: DefaultTeamBrain, slot: TeamSlot, me: Member, th: Member): Move? {
    val max = b.data.rules.maxSpPerStat
    return me.damaging.filter { it.id != FAKE_OUT }.maxByOrNull { m ->
        val st = if (m.category == "Physical") Stat.ATK else Stat.SPA
        val strong = memberFacts(b.data, slot.copy(sp = clampTotal(b, slot.sp.withStat(st, max), st))) ?: me
        tradeHit(b, strong, th, m).first
    }
}

internal fun Stats.withStat(stat: Stat, v: Int): Stats = when (stat) {
    Stat.HP -> copy(hp = v); Stat.ATK -> copy(atk = v); Stat.DEF -> copy(def = v)
    Stat.SPA -> copy(spa = v); Stat.SPD -> copy(spd = v); Stat.SPE -> copy(spe = v)
}

/** [sp] cut to the rules' total, taking from every stat but [keep] (Speed first, HP last). */
private fun clampTotal(b: DefaultTeamBrain, sp: Stats, keep: Stat): Stats {
    var s = sp
    for (st in listOf(Stat.SPE, Stat.ATK, Stat.SPA, Stat.SPD, Stat.DEF, Stat.HP)) {
        val over = s.total - b.data.rules.maxSpTotal
        if (over <= 0) break
        if (st != keep) s = s.withStat(st, maxOf(0, s[st] - over))
    }
    return s
}

/**
 * S1 and S2 goals for slot [i] (the Make spread rows "Hit back" and "2 foes"): per top threat, live its strongest live attack (only
 * when it moves first) then OHKO it with the member's best move; and per most used pair (a top threat and its most paired teammate in
 * the top N, both with a live attack into the member), live both hits together. Each says whether it holds, can be met, or why not.
 */
fun tradeGoals(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, top: Int = SCORED_THREATS): List<GoalOption> {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return emptyList()
    val me = b.member(slot) ?: return emptyList()
    val ms = b.membersOf(team)
    val threats = topThreats(b, top).filter { it.id != me.id }
    val max = b.data.rules.maxSpPerStat
    fun bulky(physical: Boolean) = memberFacts(b.data, slot.copy(sp = Stats(max, 0, if (physical) max else 0, 0, if (physical) 0 else max, 0)))
    fun strongest(th: Member) = th.damaging.filter { liveMove(b, th, it.id) }.maxByOrNull { tradeHit(b, th, me, it).second }
    val out = ArrayList<GoalOption>()
    for (th in threats) {
        if (out.size >= TRADE_GOALS_MAX) break
        val move = strongest(th) ?: continue
        val mine = bestBack(b, slot, me, th) ?: break
        val (first, why) = foeFirst(b, me, ms, th, move, mine)
        val goal = SpreadGoal.LiveThenKo(th.id, move.id, mine.id, first)
        val label = if (first) "Live ${th.name}'s ${move.name}, then OHKO it with ${mine.name}" else "OHKO ${th.name} with ${mine.name} (it ${why})"
        val top1 = tradeHit(b, th, me, move).second
        val low = tradeHit(b, me, th, mine).first
        val now = if (first) "top roll ${pct(top1)}, lowest ${pct(low)}" else "lowest ${pct(low)}"
        val st = if (mine.category == "Physical") Stat.ATK else Stat.SPA
        val strong = memberFacts(b.data, slot.copy(sp = clampTotal(b, slot.sp.withStat(st, max), st))) ?: me
        val canKo = tradeHit(b, strong, th, mine).first >= 100.0
        val canLive = !first || (bulky(move.category == "Physical")?.let { tradeHit(b, th, it, move).second < 100.0 } ?: false)
        out += when {
            (!first || top1 < 100.0) && low >= 100.0 -> GoalOption(goal, label, now, th.name, GoalState.MET, detail = "${move.name} → ${mine.name}")
            !canKo -> GoalOption(goal, label, now, th.name, GoalState.NO, "No OHKO on ${th.name}: ${mine.name} does ${pct(tradeHit(b, strong, th, mine).first)}+ at 32 ${st.short}", "${move.name} → ${mine.name}")
            !canLive -> GoalOption(goal, label, now, th.name, GoalState.NO, "No spread lives ${th.name}'s ${move.name} (${why})", "${move.name} → ${mine.name}")
            else -> GoalOption(goal, label, now, th.name, detail = "${move.name} → ${mine.name}")
        }
    }
    // Two hits: the top threats' most paired teammates in the same top N, both with a live attack into the member.
    val byId = threats.associateBy { it.id }
    val seen = HashSet<Set<String>>()
    var pairs = 0
    for (a in threats) {
        if (pairs >= TRADE_GOALS_MAX) break
        val mate = b.builds.usageOf(a.slot)?.teammates.orEmpty().firstNotNullOfOrNull { id -> byId[id]?.takeIf { it.id != a.id } } ?: continue
        if (!seen.add(setOf(a.id, mate.id))) continue
        val ma = strongest(a) ?: continue
        val mb = strongest(mate) ?: continue
        val goal = SpreadGoal.TwoHits(a.id, ma.id, mate.id, mb.id)
        val sum = tradeHit(b, a, me, ma).second + tradeHit(b, mate, me, mb).second
        val label = "Live ${a.name}'s ${ma.name} + ${mate.name}'s ${mb.name}"
        val full = cheapestTwo(b, slot, Stats.ZERO, a, ma, mate, mb) != null
        out += when {
            sum < 100.0 -> GoalOption(goal, label, "top rolls ${pct(sum)}", "${a.name} + ${mate.name}", GoalState.MET, detail = "${ma.name} + ${mb.name}")
            full -> GoalOption(goal, label, "now ${pct(sum)}", "${a.name} + ${mate.name}", detail = "${ma.name} + ${mb.name}")
            else -> GoalOption(goal, label, "now ${pct(sum)}", "${a.name} + ${mate.name}", GoalState.NO, "No spread lives ${ma.name} + ${mb.name} together", "${ma.name} + ${mb.name}")
        }
        pairs++
    }
    return out.sortedBy { it.state.ordinal }
}

/** Both top rolls together under 100% (S2: the worst pair of the 16×16 rolls), as percent: (a, b). */
internal fun twoTop(b: DefaultTeamBrain, me: Member, a: Member, ma: Move, c: Member, mc: Move): Pair<Double, Double> =
    tradeHit(b, a, me, ma).second to tradeHit(b, c, me, mc).second

/**
 * The least Def / Sp. Def on top of [base] (its HP and the rest kept) so [a]'s [ma] and [c]'s [mc] together never KO: one stat when both
 * hit the same defence, else the cheapest pair. Null when none fits the rules.
 */
internal fun cheapestTwo(b: DefaultTeamBrain, slot: TeamSlot, base: Stats, a: Member, ma: Move, c: Member, mc: Move, hpOverride: Int? = null): Stats? {
    val r = b.data.rules
    val start = hpOverride?.let { base.withStat(Stat.HP, it) } ?: base.withStat(Stat.HP, r.maxSpPerStat)
    fun lives(sp: Stats) = memberFacts(b.data, slot.copy(sp = sp))?.let { m -> twoTop(b, m, a, ma, c, mc).let { it.first + it.second < 100.0 } } == true
    val stats = listOf(if (ma.category == "Physical") Stat.DEF else Stat.SPD, if (mc.category == "Physical") Stat.DEF else Stat.SPD).distinct()
    if (stats.size == 1) {
        val st = stats[0]
        for (v in start[st]..r.maxSpPerStat) { val sp = start.withStat(st, v); if (sp.total <= r.maxSpTotal && lives(sp)) return sp }
        return null
    }
    var best: Stats? = null
    for (d in start.def..r.maxSpPerStat) {
        val withD = start.withStat(Stat.DEF, d)
        if (withD.total > r.maxSpTotal) break
        if (best != null && d - start.def >= best.def - start.def + best.spd - start.spd) break
        val lo = start.spd
        val hi = minOf(r.maxSpPerStat, r.maxSpTotal - (withD.total - withD.spd))
        if (hi < lo || !lives(withD.withStat(Stat.SPD, hi))) continue
        var x = lo; var y = hi
        while (x < y) { val m = (x + y) / 2; if (lives(withD.withStat(Stat.SPD, m))) y = m else x = m + 1 }
        val sp = withD.withStat(Stat.SPD, x)
        if (best == null || sp.def + sp.spd < best.def + best.spd) best = sp
    }
    return best
}

/**
 * S3 for a goal the made spread misses: the one item swap (Item Clause: no teammate holds it; never off a Mega Stone) or teammate's
 * support that fixes it: "Holding Occa Berry: lives it", "With Incineroar's Intimidate: lives it", "With Helping Hand: OHKOs it". Null when
 * none does.
 */
internal fun goalHint(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, slot: TeamSlot, me: Member, th: Member, foeMove: Move?, mine: Move?, other: Pair<Member, Move>? = null): String? {
    val held = team.filterIndexed { j, _ -> j != index }.mapNotNull { it.item }.toSet()
    val ms = b.membersOf(team.filterIndexed { j, _ -> j != index })
    fun lives(m: Member, att: Member = th): Boolean {
        val one = foeMove?.let { tradeHit(b, att, m, it).second } ?: 0.0
        val two = other?.let { (c, mc) -> tradeHit(b, c, m, mc).second } ?: 0.0
        return one + two < 100.0
    }
    if (foeMove != null && !lives(me)) {
        if (!me.isMega) {
            val items = listOfNotNull(RESIST_BERRY[foeMove.type], "assaultvest".takeIf { foeMove.category == "Special" && me.status.isEmpty() })
                .filter { it !in held && it != slot.item && it in b.data.itemsById }
            for (id in items) {
                val m = memberFacts(b.data, slot.copy(item = id)) ?: continue
                if (lives(m)) return "Holding ${b.data.itemsById[id]?.name ?: id}: lives it"
            }
        }
        val intim = ms.firstOrNull { it.ability == INTIMIDATE }
        if (intim != null && foeMove.category == "Physical" && me.ability != INTIMIDATE) {
            val one = calcMoveDamage(th.attackerIntimidated, me.defender, foeMove, Field(doubles = b.doubles, weather = duelWeather(th, me)), b.data.typeChart).maxPercent
            val two = other?.let { (c, mc) -> tradeHit(b, c, me, mc).second } ?: 0.0
            if (one + two < 100.0) return "With ${intim.name}'s Intimidate: lives it"
        }
        return null
    }
    if (mine != null && tradeHit(b, me, th, mine).first < 100.0) {
        val helper = ms.firstOrNull { "helpinghand" in it.moveIds }
        if (helper != null && b.doubles && hitOf(b, me, th, mine, helping = true).minPercent >= 100.0) return "With ${helper.name}'s Helping Hand: OHKOs it"
    }
    return null
}
