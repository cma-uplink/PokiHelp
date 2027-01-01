package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.MORE_SPEED_DROPS
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.brainui.partEnds
import app.pokihelp.feature.teams.brainui.pointsText

/*
 * The one line of advice at the top of each team tab, and the Summary's next step. Everything is read from what the tabs already worked
 * out, so a line never says anything its own tab doesn't show; a tab with nothing to improve has no line.
 */

/** What a grade means in a few words. */
internal fun gradeMeaning(g: Grade): String = when (g) {
    Grade.S -> "Stands up to the top teams"
    Grade.A -> "Strong: one or two gaps left"
    Grade.B -> "Good base, a few gaps to close"
    Grade.C -> "Playable, but several gaps"
    Grade.D -> "Early draft: fix the basics first"
}

private fun countWord(n: Int): String = listOf("None", "One", "Two", "Three", "Four", "Five", "Six").getOrElse(n) { "$n" }

private fun article(word: String): String = if (word.first().lowercaseChar() in "aeiou") "An" else "A"

/** "Three are weak to Ice. A Steel or Fire type helps.": the worst shared weakness and the types that take it, those that also take the other open types first. */
internal fun defenseAdvice(part: DefensePart, chart: TypeChart): String? {
    val open = part.open
    val worst = open.firstOrNull() ?: return null
    fun takes(type: String, by: String) = multiplier(chart, by, listOf(type))
    val help = ALL_TYPES.filter { takes(it, worst.type) < 1.0 }.sortedWith(
        compareByDescending<String> { t -> open.count { takes(t, it.type) < 1.0 } - open.count { takes(t, it.type) > 1.0 } }.thenBy { t -> ALL_TYPES.count { takes(t, it) > 1.0 } },
    ).take(2)
    val fix = if (help.isEmpty()) "" else " ${article(help[0])} ${help.joinToString(" or ")} type helps."
    return "${countWord(worst.counts.weak)} are weak to ${worst.type}.$fix"
}

/** The attacking type that closes the most gaps, one somebody on the team has first among equals, with the gaps it closes. */
private fun gapCloser(part: OffensePart, chart: TypeChart): Pair<String, List<String>>? {
    val gaps = part.gaps.map { it.type }
    if (!part.attacks || gaps.isEmpty()) return null
    val own = part.types.first().hits.flatMap { it.form.types }.toSet()
    return ALL_TYPES.map { t -> t to gaps.filter { multiplier(chart, t, listOf(it)) > 1.0 } }.filter { it.second.isNotEmpty() }
        .maxWithOrNull(compareBy({ it.second.size }, { it.first in own }))
}

/** "Add an Electric move: it is super effective on Water and Flying." */
internal fun offenseAdvice(part: OffensePart, chart: TypeChart): String? =
    gapCloser(part, chart)?.let { (type, closes) -> "Add ${article(type).lowercase()} $type move: it is super effective on ${nameList(closes, 3)}." }

/** The foe to work on first: nobody beats it, and it is the most used of those (a team's foes: the first listed). */
internal fun topOpenFoe(part: ThreatsPart): ThreatRow? = part.rows.filter { it.level == ThreatLevel.DANGER }.minByOrNull { it.place }

/** Where to start on Threats when several foes are unbeaten (a single one already stands first under its heading); else the member most foes hang on. */
internal fun threatsAdvice(part: ThreatsPart): String? = topOpenFoe(part)?.takeIf { part.foes is Foes.Top && part.unanswered > 1 }?.let { r ->
    "Start with ${displayName(r.species)}: the most used foe nobody on your team beats."
} ?: onlyAnswer(part)

/** What the team's own Tailwind or Trick Room does to the pairs, or what would help a slow team; null when Speed is fine or one of the two is already on. */
internal fun speedAdvice(part: SpeedPart, s: SpeedSwitches): String? {
    if (s.myTailwind || s.trickRoom) return null
    val (wins, pairs) = firstPairs(speedOrder(part.lines, s, part.turnOne), false)
    if (pairs == 0) return null
    val mine = part.lines.filter { it.slot != null }
    fun has(move: String) = mine.any { move in it.moves }
    val wind = if (has("tailwind")) firstPairs(speedOrder(part.lines, s.copy(myTailwind = true), part.turnOne), false).first else 0
    val room = if (has("trickroom")) firstPairs(speedOrder(part.lines, s.copy(trickRoom = true), part.turnOne), true).first else 0
    return when {
        maxOf(wind, room) > wins -> if (wind >= room) "Your Tailwind lifts that to $wind of $pairs." else "Under your Trick Room it is $room of $pairs."
        wins * 2 >= pairs || mine.any { l -> l.battler.item == "choicescarf" || l.moves.any { it in SPEED_CONTROL || it in MORE_SPEED_DROPS } } -> null
        else -> "Most foes move before you. Tailwind, Trick Room or Icy Wind helps."
    }
}

/** When the picked one does not beat the foe: who on the team does, as Threats counts it; null when it wins, or Threats has no answer for the foe. */
internal fun damageAdvice(part: DamagePart, threats: ThreatsPart?): String? {
    val foe = part.foe?.takeIf { !it.edited } ?: return null
    val mine = part.mine ?: return null
    if (threats == null || threats.foes != part.foes || part.pair.conditions != Conditions()) return null
    if (part.duel?.verdict?.matchup != Matchup.LOSES) return null
    val row = threats.rows.firstOrNull { it.foe == foe.key } ?: return null
    if (row.duels.any { it.duel.slot == mine.slot && it.beats == true }) return null // its other sets: too close for a line
    val best = row.duels.firstOrNull { it.beats == true } ?: return "Nobody on your team beats it one on one."
    return "${displayName(best.duel.species)} beats it one on one."
}

/** Where the next step leads. */
internal sealed interface StepGo {
    data class Edit(val slot: Int, val field: SheetField?) : StepGo
    data class Fill(val slot: Int) : StepGo
    /** The builder, with the [problem] filled in; a null one asks for a better team. */
    data class Improve(val problem: BuilderProblem?, val tab: TeamTab) : StepGo
}

/** The one thing to do next; [go] is null when there is nothing left to point at. */
internal data class NextStep(val text: String, val go: StepGo?)

private fun more(n: Int, one: String, many: String): String = if (n <= 0) "" else if (n == 1) " 1 more $one." else " $n more $many."

/** "Pelipper has no item yet." */
private fun openChoice(t: Todo, name: String): String = when (t.field) {
    SheetField.MOVES -> "$name has ${t.value} moves."
    SheetField.STAT_POINTS -> "$name has ${t.value.orEmpty().substringBefore(" ")} Stat Points left."
    else -> "$name has no ${t.label.lowercase()} yet."
}

/** A few Stat Points left over: worth spending, but no reason to keep quiet about a real gap. */
private const val FEW_POINTS = 10
private fun fewPoints(t: Todo): Boolean = t.field == SheetField.STAT_POINTS && (t.value?.substringBefore(" ")?.toIntOrNull() ?: 0) <= FEW_POINTS

/**
 * The Summary's next step, the most important first: a broken rule, an empty place, an open choice (a few points left over wait until the gaps), attackers that all lean one way, the most
 * used foe nobody beats, one lone attacker of a kind, a shared weakness, a type without a super effective move, missing speed control, then the weakest
 * part of a grade below A. Null while a part it has to look at is still on its way: it never says "nothing left" too early.
 */
internal fun nextStep(a: TeamAnalysis, chart: TypeChart, nameOf: (Int) -> String?): NextStep? {
    val part = a.summary ?: return null
    part.todo.firstOrNull { it.broken }?.let { return NextStep(it.label.trimEnd('.') + ".", StepGo.Edit(it.slot, it.field)) }
    val empty = part.todo.filter { it.field == null }
    if (empty.isNotEmpty()) return NextStep(if (empty.size == 1) "Fill the last place." else "Fill the ${empty.size} empty places.", StepGo.Fill(empty[0].slot))
    fun choice(t: Todo) = NextStep(openChoice(t, nameOf(t.slot) ?: "Slot ${t.slot + 1}") + more(part.todo.size - 1, "choice is open", "choices are open"), StepGo.Edit(t.slot, t.field))
    part.todo.firstOrNull { !fewPoints(it) }?.let { return choice(it) }
    part.mix?.takeIf { it.oneSided }?.let { return NextStep(it.step, StepGo.Improve(null, TeamTab.OFFENSE)) }
    if (a.threats == null && TeamTab.THREATS !in a.failed) return null
    a.threats?.let { th ->
        topOpenFoe(th)?.let { r ->
            return NextStep("Nobody on your team beats ${displayName(r.species)} one on one." + more(th.unanswered - 1, "foe is unbeaten", "foes are unbeaten"), StepGo.Improve(foeProblem(th.foes, r), TeamTab.THREATS))
        }
    }
    part.mix?.let { return NextStep(it.step, StepGo.Improve(null, TeamTab.OFFENSE)) }
    if (a.defense == null && TeamTab.DEFENSE !in a.failed || a.offense == null && TeamTab.OFFENSE !in a.failed) return null
    a.defense?.let { d -> defenseAdvice(d, chart)?.let { return NextStep(it, StepGo.Improve(BuilderProblem.Type(d.open.first().type), TeamTab.DEFENSE)) } }
    a.offense?.let { o -> gapCloser(o, chart)?.let { (type, closes) -> return NextStep("No super effective move vs ${nameList(closes, 3)}. Add ${article(type).lowercase()} $type move.", StepGo.Improve(null, TeamTab.OFFENSE)) } }
    part.jobs.firstOrNull { it.kind == JobKind.SPEED && it.status == JobStatus.MISSING && it.note != null }?.let { return NextStep("Add speed control. ${it.note}", StepGo.Improve(null, TeamTab.SPEED)) }
    part.todo.firstOrNull()?.let { return choice(it) }
    if (part.score == null && part.brainPending) return null
    part.score?.takeIf { it.grade != null && it.grade > Grade.A }?.let(::weakestStep)?.let { return it }
    return NextStep("No clear gap left. Try the team in a few games.", null)
}

private fun weakestStep(score: TeamScore): NextStep? = partEnds(score)?.second?.let { p ->
    NextStep("The weakest part is ${p.part.label}: ${pointsText(p.points)} of ${pointsText(p.max)} points.", StepGo.Improve(null, TeamTab.SUMMARY))
}

/** True when a team of six just earned a better letter than [before]; the first grade ever seen is no rise. */
internal fun gradeRose(before: Grade?, now: TeamScore?): Boolean = before != null && now?.grade != null && now.filled == TEAM_SIZE && now.grade < before
