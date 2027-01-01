package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MORE_SPEED_DROPS
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.displayName

/*
 * The fixer of Threats, Offense and Speed (owner 2027-01-01): the same search and the same rows as Defense, each change read by the tab's own
 * judge, so a fix that is offered also moves the row it was offered on.
 */

/** What a tab wants solved. */
internal sealed interface TeamProblem {
    /** The top foe that battles as [formId] has too few answers; [foes]: that foe alone, with its data. */
    data class Foe(val formId: String, val name: String, val foes: Foes) : TeamProblem
    /** Nobody has a super effective attack on [type]. */
    data class Hole(val type: String) : TeamProblem
    /** Most of [foes] move before the team. */
    data class Speed(val foes: Foes) : TeamProblem
}

/** What a tab needs to fix a problem in place. [full]: no free place, so swaps are looked for. [onBuilder]: the builder, for a free place or more ideas. */
internal class FixHost(
    val full: Boolean, val data: GameData, val formAt: (slot: Int) -> Species?,
    val find: (problem: TeamProblem, checkCancel: () -> Unit) -> Mends?,
    val onBuilder: (() -> Unit)? = null, val onApply: (Mend) -> Unit,
) {
    /** The same, closing the opened problem first. */
    fun closing(close: () -> Unit) = FixHost(full, data, formAt, find, onBuilder?.let { b -> { close(); b() } }) { close(); onApply(it) }
}

/** The changes that solve [problem], null when the engine doesn't know it (a foe outside the top list). Heavy: not for the main thread. */
internal fun fixes(brain: DefaultTeamBrain, slots: List<TeamSlot>, main: String?, problem: TeamProblem, checkCancel: () -> Unit): Mends? {
    val search = fixSearch(brain, slots, main)
    val swaps = slots.all { it.speciesId != null }
    val data = brain.data
    fun input(team: List<TeamSlot>, foes: Foes = Foes.Top(emptyList())) = AnalysisInput(data, emptySet(), team, brain.doubles, brain, foes)
    val order = compareBy<Mend> { -it.fix.gain }
    return when (problem) {
        is TeamProblem.Foe -> {
            val found = search.foe(problem.formId, MEND_BUDGET_MS, swaps, checkCancel) ?: return null
            fun beatenBy(team: List<TeamSlot>) = TeamMatchups(brain, team).of(problem.formId)?.beatenBy?.size ?: 0
            val was = beatenBy(slots)
            judged(brain, slots, found, order, checkCancel) { m, after, _ -> if (beatenBy(after) > was) m.copy(solved = foeLine(m, after, problem, brain, checkCancel), gains = m.gains - "New answer to ${problem.name}") else null }
        }
        is TeamProblem.Hole -> judged(brain, slots, search.hole(problem.type, MEND_BUDGET_MS, swaps, checkCancel), order, checkCancel) { m, after, _ ->
            val hit = offensePart(input(after)).types.first { it.type == problem.type }.hits.firstOrNull { it.hard && !it.guess } ?: return@judged null
            m.copy(solved = "${displayName(hit.form)} hits ${problem.type} with ${hit.move?.name}", gains = m.gains - "Adds a super effective move vs ${problem.type}")
        }
        is TeamProblem.Speed -> {
            val was = bestMode(speedPart(input(slots, problem.foes)))
            judged(brain, slots, search.speed(MEND_BUDGET_MS, swaps, checkCancel), order, checkCancel) { m, after, _ ->
                val now = bestMode(speedPart(input(after, problem.foes)))
                if (now.wins * was.pairs <= was.wins * now.pairs) null else m.copy(solved = "${now.words}, you move first in ${now.wins} of ${now.pairs} pairs, not ${was.wins}")
            }
        }
    }
}

/** "Sneasler beats Mega Froslass: Rock Tomb, KO in 1". */
private fun foeLine(m: Mend, after: List<TeamSlot>, foe: TeamProblem.Foe, brain: DefaultTeamBrain, checkCancel: () -> Unit): String {
    val row = threatsPart(AnalysisInput(brain.data, emptySet(), after, brain.doubles, brain, foe.foes), checkCancel = checkCancel).rows.firstOrNull { it.species.id == foe.formId }
    val who = row?.duels?.firstOrNull { it.duel.slot == m.fix.change.slot && it.beats == true }?.duel ?: row?.best
    val name = who?.species?.let(::displayName) ?: m.fix.change.to
    val hit = who?.mine
    return "$name beats ${foe.name}" + if (hit?.uses == null) "" else ": ${hit.move.name}, ${koIn(hit)}"
}

/** The team's best way to move first: in how many of the [pairs] it does, and what has to be up ("With Tailwind"). */
internal class SpeedMode(val words: String, val wins: Int, val pairs: Int)

private val ICY = SPEED_CONTROL.keys.filter { it in setOf("icywind", "electroweb", "bulldoze", "rocktomb", "lowsweep") } + MORE_SPEED_DROPS

internal fun bestMode(part: SpeedPart): SpeedMode {
    val mine = part.lines.filter { it.slot != null }
    fun has(moves: Collection<String>) = mine.any { l -> moves.any { it in l.moves } }
    fun mode(words: String, s: SpeedSwitches) = firstPairs(speedOrder(part.lines, s, part.turnOne), s.trickRoom).let { (wins, pairs) -> SpeedMode(words, wins, pairs) }
    val off = SpeedSwitches()
    return listOfNotNull(
        mode("With no help", off), if (has(listOf("tailwind"))) mode("With Tailwind", off.copy(myTailwind = true)) else null,
        if (has(listOf("trickroom"))) mode("Under Trick Room", off.copy(trickRoom = true)) else null,
        if (has(ICY)) mode("After lowering their Speed", off.copy(foeIcyWind = true)) else null,
    ).maxBy { it.wins }
}
