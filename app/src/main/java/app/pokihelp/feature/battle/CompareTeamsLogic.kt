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

/** Plan, speed-control count (more is ahead), fastest and slowest (facts, no side ahead). */
fun speedRows(a: CompareSide, b: CompareSide): List<CompareRow> {
    fun mon(m: SpeedMon?) = m?.let { "${it.name} ${it.speed}" } ?: "None"
    return listOf(
        CompareRow("Speed plan", a.speed.plan, b.speed.plan),
        CompareRow("Speed control", a.speed.control.size.toString(), b.speed.control.size.toString(), ahead(a.speed.control.size.toDouble(), b.speed.control.size.toDouble(), 1.0)),
        CompareRow("Fastest", mon(a.speed.fastest), mon(b.speed.fastest)),
        CompareRow("Slowest", mon(a.speed.slowest), mon(b.speed.slowest)),
    )
}

/** What a row says aloud: "Score: Rain B · 68, Sun C · 55, Rain ahead". */
fun compareSpoken(row: CompareRow, nameA: String, nameB: String): String {
    val who = when (row.ahead) { Ahead.A -> ", $nameA ahead"; Ahead.B -> ", $nameB ahead"; Ahead.NONE -> "" }
    return "${row.label}: $nameA ${row.a}, $nameB ${row.b}$who"
}

/** The team to compare with [a] when none is chosen: the first other team, else [a] itself. */
fun otherTeam(teams: List<Team>, a: String?): String? = teams.firstOrNull { it.id != a }?.id ?: teams.firstOrNull()?.id
