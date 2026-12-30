package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.size
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GoalOption
import app.pokihelp.core.domain.brain.INTIMIDATE
import app.pokihelp.core.domain.brain.MadeSpread
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.SpeedMode
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.duelWeather
import app.pokihelp.core.domain.brain.foeFirst
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.threat
import app.pokihelp.core.domain.brain.topThreats
import app.pokihelp.core.domain.brain.tradeHit
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.feature.teams.brainui.spreadText
import kotlin.math.roundToInt

/** What "Make spread" calls its parts. */
internal const val GOALS_IN_LINES = 4 // more goals than this are told as one line per kind

/** The goal rows, in order (T19). */
internal enum class GoalRow(val label: String) { SURVIVE("Survive"), MOVE_BEFORE("Move before"), HIT_BACK("Hit back"), KO("KO") }

/** The row a goal stands in: two hits in one turn count as a hit to survive. */
internal fun goalRow(g: SpreadGoal): GoalRow = when (g) {
    is SpreadGoal.Survive, is SpreadGoal.TwoHits -> GoalRow.SURVIVE
    is SpreadGoal.Outspeed -> GoalRow.MOVE_BEFORE
    is SpreadGoal.LiveThenKo -> GoalRow.HIT_BACK
    is SpreadGoal.Ko -> GoalRow.KO
}

/** What a goal row says: the one Pokémon it is about, how many goals it holds, or null while it is empty. */
internal fun goalRowValue(row: GoalRow, goals: List<SpreadGoal>, name: (String) -> String): String? {
    val mine = goals.filter { goalRow(it) == row }
    return when (mine.size) { 0 -> null; 1 -> name(mine[0].threatId); else -> "${mine.size} goals" }
}

/** [goals] with [g] put in or taken out. */
internal fun toggleGoal(goals: List<SpreadGoal>, g: SpreadGoal): List<SpreadGoal> =
    if (g in goals) goals - g else goals + g

/** "Select all" and "Clear" of a goal list: every goal of [shown] put in behind the ones picked before, or all of them taken out. */
internal fun toggleAll(goals: List<SpreadGoal>, shown: List<SpreadGoal>): List<SpreadGoal> =
    if (goals.containsAll(shown)) goals - shown.toSet() else (goals + shown).distinct()

/** One kind of goal in a long result: "KOs 31 of 50 (OHKO 12)" and the foes it misses, the most used first. */
internal data class GoalKindLine(val text: String, val missed: String?, val allMet: Boolean)

/** A long result, one line per kind of goal in the order of the rows. */
internal fun goalKindLines(m: MadeSpread, name: (String) -> String): List<GoalKindLine> = GoalRow.entries.mapNotNull { row ->
    val mine = m.results.filter { goalRow(it.goal) == row }.ifEmpty { return@mapNotNull null }
    val met = mine.filter { it.met }
    val word = when (row) { GoalRow.SURVIVE -> "Survives"; GoalRow.MOVE_BEFORE -> "Moves before"; GoalRow.HIT_BACK -> "Lives and hits back at"; GoalRow.KO -> "KOs" }
    val once = if (row == GoalRow.KO) " (OHKO ${met.count { (it.goal as SpreadGoal.Ko).hits == 1 }})" else ""
    GoalKindLine("$word ${met.size} of ${mine.size}$once", namesLine("Not", mine.filter { !it.met }.map { name(it.goal.threatId) }), met.size == mine.size)
}

/** "Not Heatran, Kingambit, Garchomp, Incineroar +8"; null without names. */
internal fun namesLine(lead: String, names: List<String>): String? {
    val all = names.distinct().ifEmpty { return null }
    return "$lead ${all.take(NAMES_SHOWN).joinToString(", ")}" + if (all.size > NAMES_SHOWN) " +${all.size - NAMES_SHOWN}" else ""
}
private const val NAMES_SHOWN = 4

/** A goal as one line of the result: "Survives Garchomp’s Dragon Claw". The words stay the same when it is missed; the mark says so. */
internal fun goalLine(g: SpreadGoal, name: (String) -> String, move: (String) -> String): String = when (g) {
    is SpreadGoal.Survive -> "Survives ${name(g.threatId)}’s ${move(g.moveId)}"
    is SpreadGoal.Outspeed -> "Moves before ${name(g.threatId)}" + when (g.mode) {
        SpeedMode.PLAIN -> ""; SpeedMode.TAILWIND -> " under Tailwind"; SpeedMode.TRICK_ROOM -> " under Trick Room"
    }
    is SpreadGoal.Ko -> "${if (g.hits == 1) "OHKOs" else "2HKOs"} ${name(g.threatId)} with ${move(g.moveId)}"
    is SpreadGoal.LiveThenKo ->
        if (g.foeFirst) "Lives ${name(g.threatId)}’s ${move(g.moveId)}, then OHKOs back" else "Moves first and OHKOs ${name(g.threatId)} with ${move(g.myMoveId)}"
    is SpreadGoal.TwoHits -> "Survives ${name(g.threatId)}’s ${move(g.moveId)} and ${name(g.partnerId)}’s ${move(g.partnerMoveId)} in one turn"
}

/** The result's head: "2 of 3 goals met · Goals need HP 20 · Def 12". */
internal fun madeSpreadLine(m: MadeSpread): String {
    val need = if (m.need.total == 0) "Goals need no points" else "Goals need ${spreadText(m.need)}"
    return "${m.results.count { it.met }} of ${m.results.size} goals met · $need"
}

/** The one near miss under the goals: the most important missed goal that a small change would meet. */
internal fun nearestMiss(m: MadeSpread): String? = m.results.firstOrNull { !it.met && it.hint != null }?.hint?.let { "Near miss: $it" }

/** Goals as saved state keeps them, one text each. */
internal fun goalKey(g: SpreadGoal): String = when (g) {
    is SpreadGoal.Survive -> listOf("survive", g.threatId, g.moveId)
    is SpreadGoal.Outspeed -> listOf("before", g.threatId, g.mode.name)
    is SpreadGoal.Ko -> listOf("ko", g.threatId, g.moveId, "${g.hits}")
    is SpreadGoal.LiveThenKo -> listOf("back", g.threatId, g.moveId, g.myMoveId, "${g.foeFirst}")
    is SpreadGoal.TwoHits -> listOf("two", g.threatId, g.moveId, g.partnerId, g.partnerMoveId)
}.joinToString("|")

/** The goal behind [goalKey], or null when the text is not one. */
internal fun goalOf(key: String): SpreadGoal? = key.split('|').let { p ->
    when {
        p[0] == "survive" && p.size == 3 -> SpreadGoal.Survive(p[1], p[2])
        p[0] == "before" && p.size == 3 -> SpeedMode.entries.firstOrNull { it.name == p[2] }?.let { SpreadGoal.Outspeed(p[1], it) }
        p[0] == "ko" && p.size == 4 -> p[3].toIntOrNull()?.let { SpreadGoal.Ko(p[1], p[2], it) }
        p[0] == "back" && p.size == 5 -> SpreadGoal.LiveThenKo(p[1], p[2], p[3], p[4] == "true")
        p[0] == "two" && p.size == 5 -> SpreadGoal.TwoHits(p[1], p[2], p[3], p[4])
        else -> null
    }
}

/** The goals of [row] in the order the pop-up shows them: picked first, then as they stand in [options] (most used first). */
internal fun goalList(options: List<GoalOption>, usage: List<String>, picked: List<SpreadGoal>): List<GoalOption> {
    val place = usage.withIndex().associate { (i, id) -> id to i }
    return options.sortedWith(compareBy({ it.goal !in picked }, { place[it.goal.threatId] ?: Int.MAX_VALUE }))
}

/** A top threat and the attack a question is about. */
internal data class SpreadFoe(val id: String, val moveId: String, val name: String, val move: String, val spriteId: String?, val type: String) {
    val label: String get() = "$name · $move"
}

/** An answer to one of the two questions (T19b, T19c): its badge, the change it needs, the numbers, and the goal it stands for. */
internal data class SpreadAnswer(val badge: String, val tone: StatusTone, val change: String, val line: String, val goal: SpreadGoal, val note: String? = null)

private fun range(low: Double, high: Double) = "${low.roundToInt()}–${high.roundToInt()}%"

/** What it takes to meet [goal] alone: nothing, a spread, or no spread at all. */
private fun changeFor(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, goal: SpreadGoal): MadeSpread? =
    makeSpread(b, team, index, listOf(goal))?.takeIf { it.results.firstOrNull()?.met == true }

private const val NO_CHANGE = "No change needed"
private const val NO_SPREAD = "No spread gets there"

/** Can slot [index] live [foe]'s attack and OHKO back with [mineId] (T19b)? Null when a part of the question is gone. */
internal fun hitBackAnswer(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, foe: SpreadFoe, mineId: String): SpreadAnswer? {
    val me = team.getOrNull(index)?.let(b::member) ?: return null
    val th = threat(b, foe.id) ?: return null
    val move = b.data.movesById[foe.moveId] ?: return null
    val mine = b.data.movesById[mineId] ?: return null
    val takes = tradeHit(b, th, me, move)
    val does = tradeHit(b, me, th, mine)
    val (first, _) = foeFirst(b, me, b.membersOf(team), th, move, mine)
    val goal = SpreadGoal.LiveThenKo(foe.id, foe.moveId, mineId, first)
    val line = if (first) "Takes ${range(takes.first, takes.second)}, then does ${range(does.first, does.second)}" else "Moves first and does ${range(does.first, does.second)}"
    if ((!first || takes.second < 100) && does.first >= 100) return SpreadAnswer("Yes", StatusTone.GOOD, NO_CHANGE, line, goal)
    val made = changeFor(b, team, index, goal) ?: return SpreadAnswer("No", StatusTone.BAD, NO_SPREAD, line, goal)
    return SpreadAnswer("Not yet", StatusTone.WARN, "Needs ${spreadText(made.need)}", line, goal)
}

/** One foe's hit on [me], its Attack lowered when a partner brings [intimidate]. */
private fun hitOn(b: DefaultTeamBrain, foe: Member, me: Member, move: Move, intimidate: Boolean): Pair<Double, Double> = calcMoveDamage(
    if (intimidate || me.ability == INTIMIDATE) foe.attackerIntimidated else foe.attacker, me.defender, move,
    Field(doubles = b.doubles, weather = duelWeather(foe, me)), b.data.typeChart,
).let { it.minPercent to it.maxPercent }

/**
 * Can slot [index] live both hits in one turn (T19c)? [intimidate]: a partner's, on both foes. [tailwind] changes who moves first, not the
 * damage. The goal itself is counted without a partner's Intimidate, and [SpreadAnswer.note] says so.
 */
internal fun twoHitAnswer(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, one: SpreadFoe, two: SpreadFoe, intimidate: Boolean, tailwind: Boolean): SpreadAnswer? {
    val me = team.getOrNull(index)?.let(b::member) ?: return null
    val a = threat(b, one.id) ?: return null
    val c = threat(b, two.id) ?: return null
    val ma = b.data.movesById[one.moveId] ?: return null
    val mc = b.data.movesById[two.moveId] ?: return null
    val x = hitOn(b, a, me, ma, intimidate)
    val y = hitOn(b, c, me, mc, intimidate)
    val goal = SpreadGoal.TwoHits(one.id, one.moveId, two.id, two.moveId)
    val line = "Takes ${range(x.first + y.first, x.second + y.second)} from both together"
    val note = listOfNotNull(
        if (tailwind) tailwindOrder(me, listOf(a, c)) else null,
        "The goal is counted without a partner’s Intimidate.".takeIf { intimidate },
    ).joinToString(" ").ifEmpty { null }
    if (x.second + y.second < 100) return SpreadAnswer("Survives", StatusTone.GOOD, NO_CHANGE, line, goal, note)
    val made = changeFor(b, team, index, goal) ?: return SpreadAnswer("Not possible", StatusTone.BAD, NO_SPREAD, line, goal, note)
    return SpreadAnswer("Not yet", StatusTone.WARN, "Needs ${spreadText(made.need)}", line, goal, note)
}

/** Who [me] moves before with its side's Tailwind up. */
internal fun tailwindOrder(me: Member, foes: List<Member>): String {
    val before = foes.filter { me.speed * 2 > it.speed }.map { it.name }.distinct()
    return "With Tailwind it moves before " + when (before.size) { 0 -> "neither."; foes.distinctBy { it.id }.size -> "both."; else -> "${before.joinToString(" and ")}." }
}

/** The foes a question can be about: every top threat with the attack that hits this slot hardest, most used first. */
internal fun spreadFoes(b: DefaultTeamBrain, options: List<GoalOption>, top: Int): List<SpreadFoe> {
    val byId = options.mapNotNull { it.goal as? SpreadGoal.Survive }.associateBy { it.threatId }
    return topThreats(b, top).mapNotNull { th ->
        val move = byId[th.id]?.let { b.data.movesById[it.moveId] } ?: return@mapNotNull null
        SpreadFoe(th.id, move.id, th.name, move.name, th.form.spriteId, th.types.firstOrNull() ?: "normal")
    }
}
