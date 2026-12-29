package app.pokihelp.feature.battle

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.brain.CheckItem
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.answeredName
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.displayName
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Compare two teams side by side (wave 2, item 4): grade and its parts, gaps (the team checklist), meta threats with no or one
 * answer, and speed (plan, speed control, fastest and slowest). Pure: the view model runs [compareSide] off the main thread.
 */

/** Which side a row favours. */
enum class Ahead { A, B, NONE }

/** One side-by-side line: [label] over the two values. */
data class CompareRow(val label: String, val a: String, val b: String, val ahead: Ahead = Ahead.NONE)

/** One of [speedFacts]' Pokémon: its name and Speed in battle (Choice Scarf and Iron Ball counted). */
data class SpeedMon(val name: String, val speed: Int)

/** [plan]: "Trick Room", "Tailwind", "Both" or "None". [control]: its speed-control moves and items, by name, no repeats. */
data class SpeedFacts(val plan: String, val control: List<String>, val fastest: SpeedMon?, val slowest: SpeedMon?)

/** One team's side. [noAnswer] / [oneAnswer]: meta threats it has no or only one answer to, by name. [gaps]: checklist items not done. */
data class CompareSide(
    val team: Team,
    val score: TeamScore,
    val gaps: List<CheckItem>,
    val noAnswer: List<String>,
    val oneAnswer: List<String>,
    val speed: SpeedFacts,
)

/** The speed plan in one or two words. */
fun planWord(plan: SpeedPlan, ms: List<Member>): String = when (plan) {
    SpeedPlan.TRICK_ROOM -> "Trick Room"
    SpeedPlan.TAILWIND -> "Tailwind"
    else -> if (ms.any { Role.TRICK_ROOM in it.roles } && ms.any { Role.TAILWIND in it.roles }) "Both" else "None"
}

fun speedFacts(ms: List<Member>): SpeedFacts {
    val plan = speedPlan(ms)
    val control = ms.flatMap { m -> m.speedSources.map { it.label } }.distinct()
    val fastest = ms.maxWithOrNull(compareBy<Member> { it.speed }.thenByDescending { it.name })
    val slowest = ms.minWithOrNull(compareBy<Member> { it.speed }.thenBy { it.name })
    return SpeedFacts(planWord(plan, ms), control, fastest?.let { SpeedMon(it.name, it.speed) }, slowest?.let { SpeedMon(it.name, it.speed) })
}

/** Threat names from the Meta threats part's lines: "threat:<id>:0" has no answer, "threat:<id>:1" one. */
private fun threatNames(data: GameData, score: TeamScore, level: String): List<String> =
    score.parts.firstOrNull { it.part == Part.THREATS }?.reasons.orEmpty()
        .filter { it.key.startsWith("threat:") && it.key.endsWith(":$level") }
        .map { answeredName(it.text) ?: displayName(data, it.key.removePrefix("threat:").substringBeforeLast(':')) }

/** [team]'s side, from [brain]'s score and checklist and the members' own Speed. */
fun compareSide(data: GameData, brain: TeamBrain, team: Team, checkCancel: () -> Unit = {}): CompareSide {
    val slots = sixSlots(team.slots)
    val score = brain.score(slots, checkCancel)
    return CompareSide(
        team, score,
        gaps = brain.checklist(slots).filter { it.status != CheckStatus.DONE },
        noAnswer = threatNames(data, score, "0"),
        oneAnswer = threatNames(data, score, "1"),
        speed = speedFacts(slots.mapNotNull { memberFacts(data, it) }),
    )
}

private fun ahead(a: Double, b: Double, by: Double): Ahead = when {
    abs(a - b) < by -> Ahead.NONE
    a > b -> Ahead.A
    else -> Ahead.B
}

/** "B · 68", or "4/6 · 54" before the team has six. */
fun gradeText(score: TeamScore): String = "${score.grade?.label ?: "${score.filled}/6"} · ${score.total.roundToInt()}"

/** The grade line, then each part that counts in this format: its points of its maximum, the higher side ahead (by 1 or more). */
fun gradeRows(a: CompareSide, b: CompareSide): List<CompareRow> {
    val head = CompareRow("Score", gradeText(a.score), gradeText(b.score), ahead(a.score.total, b.score.total, 1.0))
    val parts = a.score.parts.filter { it.max > 0.0 }.mapNotNull { pa ->
        val pb = b.score.parts.firstOrNull { it.part == pa.part } ?: return@mapNotNull null
        CompareRow(pa.part.label, "${pa.points.roundToInt()}/${pa.max.roundToInt()}", "${pb.points.roundToInt()}/${pb.max.roundToInt()}", ahead(pa.points, pb.points, 1.0))
    }
    return listOf(head) + parts
}

private fun rank(s: CheckStatus?): Int = when (s) { CheckStatus.MISSING -> 0; CheckStatus.PARTIAL -> 1; else -> 2 }

/** One line per checklist kind either team has not done: "Missing", "Partly" or "Done", the more done side ahead. */
fun gapRows(a: CompareSide, b: CompareSide): List<CompareRow> =
    CheckKind.entries.mapNotNull { k ->
        val sa = a.gaps.firstOrNull { it.kind == k }?.status
        val sb = b.gaps.firstOrNull { it.kind == k }?.status
        if (sa == null && sb == null) return@mapNotNull null
        val ra = rank(sa)
        val rb = rank(sb)
        CompareRow(k.label, (sa ?: CheckStatus.DONE).label, (sb ?: CheckStatus.DONE).label, if (ra > rb) Ahead.A else if (rb > ra) Ahead.B else Ahead.NONE)
    }

/** How many threats each side has no answer to and one answer to; fewer is ahead. */
fun threatRows(a: CompareSide, b: CompareSide): List<CompareRow> = listOf(
    // Fewer is better, so B's count goes first: A is ahead when B has more.
    CompareRow("No answer", a.noAnswer.size.toString(), b.noAnswer.size.toString(), ahead(b.noAnswer.size.toDouble(), a.noAnswer.size.toDouble(), 1.0)),
    CompareRow("One answer", a.oneAnswer.size.toString(), b.oneAnswer.size.toString(), ahead(b.oneAnswer.size.toDouble(), a.oneAnswer.size.toDouble(), 1.0)),
)

/** Plan, speed-control count (more is ahead), fastest (the higher Speed is ahead) and slowest (a fact, no side ahead). */
fun speedRows(a: CompareSide, b: CompareSide): List<CompareRow> {
    // A hyphen that does not break: "Basculegion-M" stays in one piece, the Speed goes to the next line.
    fun mon(m: SpeedMon?) = m?.let { "${it.name.replace('-', '\u2011')} ${it.speed}" } ?: "None"
    return listOf(
        CompareRow("Speed plan", a.speed.plan, b.speed.plan),
        CompareRow("Speed control", a.speed.control.size.toString(), b.speed.control.size.toString(), ahead(a.speed.control.size.toDouble(), b.speed.control.size.toDouble(), 1.0)),
        CompareRow("Fastest", mon(a.speed.fastest), mon(b.speed.fastest), ahead((a.speed.fastest?.speed ?: 0).toDouble(), (b.speed.fastest?.speed ?: 0).toDouble(), 1.0)),
        CompareRow("Slowest", mon(a.speed.slowest), mon(b.speed.slowest)),
    )
}

/** What a row says aloud: "Score: Rain B · 68, Sun C · 55, Rain ahead". */
fun compareSpoken(row: CompareRow, nameA: String, nameB: String): String {
    val who = when (row.ahead) { Ahead.A -> ", $nameA ahead"; Ahead.B -> ", $nameB ahead"; Ahead.NONE -> "" }
    return "${row.label}: $nameA ${row.a}, $nameB ${row.b}$who"
}

/** What a score part measures, for the sheet a tap on the grade rows opens; the words follow the scorer's own rules. */
val Part.meaning: String get() = when (this) {
    Part.THREATS -> "How well you answer the most used Pokémon. Two answers to one count in full."
    Part.META_TEAMS -> "How your best four do against the top tournament teams."
    Part.PAIR_PLAY -> "How your best lead does against the leads those teams are likely to pick."
    Part.SPEED_CONTROL -> "Tailwind, Trick Room and other ways to move first."
    Part.TYPE_BALANCE -> "Fewer shared weaknesses, above all to the types the meta attacks with."
    Part.COVERAGE -> "How many types your moves hit super-effectively."
    Part.POWER -> "Your base stats, less unspent Stat Points and drawbacks."
    Part.DISRUPTION -> "Moves such as Taunt and Fake Out that stop the meta's setters and boosters."
    Part.FAKE_OUT -> "Help that lets your Trick Room or Tailwind setter get its move off."
    Part.INTIMIDATE -> "Intimidate, needed only while top physical attackers lack two answers."
    Part.REDIRECTION -> "Follow Me, Rage Powder or an ability that draws attacks away."
    Part.PROTECT -> "Enough members that can Protect."
    Part.SPREAD -> "Two members with a move that hits both foes."
    Part.FIELD -> "Weather and terrain that your own members use, with no conflict."
    Part.MEGA -> "A Pokémon that can Mega Evolve."
    Part.WIN_CONDITION -> "A speed plan with attackers for it, or an attacker that beats much of the meta."
    Part.SWITCH_INS -> "Members that can come in safely on a teammate's threats."
}

/** What a line of the gaps list needs to be done. */
val CheckKind.meaning: String get() = when (this) {
    CheckKind.SPEED_CONTROL -> "A move or item that changes who moves first."
    CheckKind.FAKE_OUT -> "A member that runs Fake Out."
    CheckKind.INTIMIDATE -> "A member with Intimidate."
    CheckKind.REDIRECTION -> "A member that draws attacks away with a move."
    CheckKind.SPREAD -> "Two members with a spread move."
    CheckKind.PROTECT -> "Two thirds of the team can Protect."
    CheckKind.COVERAGE -> "Your moves hit every type super-effectively."
    CheckKind.WEAK_SPOTS -> "No type that much of the team is weak to."
    CheckKind.THREATS -> "An answer to every top threat."
}

/** The team to compare with [a] when none is chosen: the first other team, else [a] itself. */
fun otherTeam(teams: List<Team>, a: String?): String? = teams.firstOrNull { it.id != a }?.id ?: teams.firstOrNull()?.id
