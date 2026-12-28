package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.effectivePriority

/**
 * Two of your own that tie on Speed although one of them has to move first (preview plan 0.51.0). [first], [second]: their slots, in
 * the order the team wants. [tie]: "Maushold and Terrakion tie at 131". [why]: "Beat Up has to come before Terrakion attacks".
 * [fix]: the smallest Stat Point change that settles it, or null when both sets are kept.
 */
data class OwnOrder(val first: Int, val second: Int, val tie: String, val why: String, val fix: OrderFix?)

/**
 * [slot] as [next]: "1 Speed point less on Maushold makes it move first under Trick Room". [cost]: the benchmark it gives up, when no
 * change of up to [MAX_ORDER_POINTS] points keeps them all; null for none.
 */
data class OrderFix(val slot: Int, val next: TeamSlot, val line: String, val cost: String?)

/** Speed points one fix moves at most: further away it is another set, not a tie-break. */
internal const val MAX_ORDER_POINTS = 8

/**
 * The ties inside [slots] that matter in the mode the team runs ([speedPlan]: slowest first under Trick Room): a setter or helper and
 * the attacker it helps, or the two halves of a combo with an order ([Combo.first]). A move with another priority has its order
 * already. Empty in Singles and below two Pokémon.
 */
fun ownOrder(b: DefaultTeamBrain, slots: List<TeamSlot>): List<OwnOrder> {
    if (!b.doubles) return emptyList()
    val team = slots.indices.mapNotNull { i -> b.member(slots[i])?.let { i to it } }
    if (team.size < 2) return emptyList()
    val ms = team.map { it.second }
    val trickRoom = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    val out = ArrayList<OwnOrder>()
    for ((i, x) in team.withIndex()) for (y in team.drop(i + 1)) {
        val speed = speedOn(x.second, ms)
        if (speed != speedOn(y.second, ms)) continue
        val xFirst = whyFirst(b, x.second, y.second, ms, trickRoom)
        val yFirst = whyFirst(b, y.second, x.second, ms, trickRoom)
        // Each helps the other: no order is the right one.
        if ((xFirst == null) == (yFirst == null)) continue
        val (first, second) = if (xFirst != null) x to y else y to x
        out += OwnOrder(first.first, second.first, "${x.second.name} and ${y.second.name} tie at $speed", (xFirst ?: yFirst)!!,
            orderFix(b, slots, first, second, ms, trickRoom))
    }
    return out
}

/** [m]'s Speed on its own team: its item, and its weather when a teammate sets it. */
private fun speedOn(m: Member, team: List<Member>): Int = duelSpeed(m, false, m.speedWeather?.takeIf { teamSetsSpeedWeather(m, team) } ?: Weather.NONE)

/** Why [a] has to move before [t], or null when it need not. */
private fun whyFirst(b: DefaultTeamBrain, a: Member, t: Member, team: List<Member>, trickRoom: Boolean): String? {
    pairCombos(b, a, t, team).firstOrNull { it.first }?.let { c -> return "${b.data.movesById[c.half]?.name ?: c.half} has to come before ${t.name} attacks" }
    if (t.support) return null
    for (m in a.moves) {
        if (effectivePriority(m, a.ability, 100.0, Terrain.NONE) != 0) continue
        val field = FIELD_SETTER_MOVES[m.id]
        val helps = when {
            m.id == "tailwind" -> !trickRoom
            field != null -> field in t.uses
            m.id == COACHING -> t.physical
            // A drop from an attacker is a side effect of its hit; from a support Pokémon it is the plan.
            a.support -> FOE_DROPS[m.id]?.let { d -> Stat.SPE in d && !trickRoom || (if (t.physical) Stat.DEF else Stat.SPD) in d } == true
            else -> false
        }
        if (helps) return "${m.name} has to come before ${t.name} attacks"
    }
    return null
}

private class Step(val fix: OrderFix, val lost: List<String>, val taken: Boolean)

/**
 * The fewest Speed points that put [first] before [second], on either of them. Points come from the unspent ones, else from another
 * stat. Every benchmark of the set ([benchmarks]) stays when some change allows it; else the smallest change says what it costs. A set
 * with kept moves is never changed.
 */
private fun orderFix(b: DefaultTeamBrain, slots: List<TeamSlot>, first: Pair<Int, Member>, second: Pair<Int, Member>, ms: List<Member>, trickRoom: Boolean): OrderFix? {
    var smallest: Step? = null
    for (k in 1..MAX_ORDER_POINTS) {
        val steps = listOf(first to !trickRoom, second to trickRoom).flatMap { (who, faster) ->
            val (i, m) = who
            if (slots[i].keep.isNotEmpty()) return@flatMap emptyList()
            respent(b, slots[i], if (faster) k else -k).mapNotNull { next ->
                val now = b.member(next) ?: return@mapNotNull null
                val team = ms.map { if (it === m) now else it }
                val other = if (m === first.second) second.second else first.second
                val mine = speedOn(now, team)
                val theirs = speedOn(other, team)
                val f = if (m === first.second) mine else theirs
                val s = if (m === first.second) theirs else mine
                val settled = if (trickRoom) f < s else f > s
                // No new tie that matters, and a set that still makes sense.
                if (!settled || !noNewProblem(b.data, slots[i], next)) return@mapNotNull null
                if (team.any { c -> c !== now && c !== other && speedOn(c, team) == mine && (whyFirst(b, now, c, team, trickRoom) ?: whyFirst(b, c, now, team, trickRoom)) != null }) return@mapNotNull null
                val lost = benchmarks(b, next, slots[i], trickRoom, limit = Int.MAX_VALUE)
                val points = "$k Speed point${if (k == 1) "" else "s"} ${if (faster) "more" else "less"} on ${m.name}"
                val result = "makes ${if (m === first.second) "it" else first.second.name} move first${if (trickRoom) " under Trick Room" else ""}"
                val from = Stat.entries.firstOrNull { it != Stat.SPE && next.sp[it] < slots[i].sp[it] }?.let { ", taken from its ${it.words}" }.orEmpty()
                Step(OrderFix(i, next, "$points$from $result", null), lost, from.isNotEmpty())
            }
        }.sortedBy { it.taken }
        steps.firstOrNull { it.lost.isEmpty() }?.let { return it.fix }
        if (smallest == null) smallest = steps.minByOrNull { it.lost.size }
    }
    return smallest?.let { s -> s.fix.copy(cost = "It gives up: " + s.lost.take(2).joinToString("; ") + if (s.lost.size > 2) " and ${s.lost.size - 2} more" else "") }
}

private val Stat.words: String get() = when (this) {
    Stat.HP -> "HP"
    Stat.ATK -> "Attack"
    Stat.DEF -> "Defense"
    Stat.SPA -> "Sp. Atk"
    Stat.SPD -> "Sp. Def"
    Stat.SPE -> "Speed"
}

/** [slot] with [by] more Speed points: from the unspent ones, else one version per stat that can give them. */
private fun respent(b: DefaultTeamBrain, slot: TeamSlot, by: Int): List<TeamSlot> {
    val rules = b.data.rules
    val sp = slot.sp
    val spe = sp.spe + by
    if (spe !in 0..rules.maxSpPerStat) return emptyList()
    if (sp.total + by <= rules.maxSpTotal) return listOf(slot.copy(sp = sp.copy(spe = spe)))
    return Stat.entries.filter { it != Stat.SPE && sp[it] >= by }.map { from -> slot.copy(sp = sp.withStat(from, sp[from] - by).copy(spe = spe)) }
}
