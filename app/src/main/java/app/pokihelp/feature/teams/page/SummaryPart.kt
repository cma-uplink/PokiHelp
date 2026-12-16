package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.ThreatLevel
import kotlinx.coroutines.CancellationException

/** [score]: the grade, null when the brain is unavailable. The three headlines come from the other tabs' parts ([headlines]), so they always agree. */
data class SummaryPart(val score: TeamScore?, val jobs: List<Job>, val todo: List<Todo>)

fun summaryPart(input: AnalysisInput, checkCancel: () -> Unit): SummaryPart {
    val jobs = teamJobs(input.data, input.slots, input.doubles)
    val todo = leftToDo(input.data, input.rosterIds, input.slots)
    checkCancel()
    val score = try {
        input.brain?.score(input.slots)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null // the grade is unavailable; what the team brings and what is left still show
    }
    return SummaryPart(score, jobs, todo)
}

/** One tab in a word and a sentence. */
data class Headline(val tab: TeamTab, val word: String, val tone: StatusTone, val text: String)

private const val SHOWN = 3 // type names in a headline before "2 more"

/** Defense, Offense and Threats as their own tabs say it. A part still on its way says so. */
fun headlines(a: TeamAnalysis): List<Headline> = listOf(
    if (TeamTab.DEFENSE in a.failed) unavailable(TeamTab.DEFENSE) else a.defense?.let(::defenseHeadline) ?: checking(TeamTab.DEFENSE),
    if (TeamTab.OFFENSE in a.failed) unavailable(TeamTab.OFFENSE) else a.offense?.let(::offenseHeadline) ?: checking(TeamTab.OFFENSE),
    if (TeamTab.THREATS in a.failed) unavailable(TeamTab.THREATS)
    else a.threats?.let { threatsHeadline(it, a.input.slots.any { s -> s.moves.any { m -> m != null } }) } ?: checking(TeamTab.THREATS),
)

private fun checking(tab: TeamTab) = Headline(tab, "Checking", StatusTone.NEUTRAL, "One moment.")
private fun unavailable(tab: TeamTab) = Headline(tab, "Unknown", StatusTone.NEUTRAL, "This can't be worked out right now.")

internal fun defenseHeadline(part: DefensePart): Headline {
    val open = part.open
    return when {
        part.filled == 0 -> Headline(TeamTab.DEFENSE, "Not yet", StatusTone.NEUTRAL, "Add Pokémon to see this.")
        open.isEmpty() && part.filled < TEAM_SIZE -> Headline(TeamTab.DEFENSE, "Fine so far", StatusTone.NEUTRAL, "No shared weak spot with ${part.filled} of $TEAM_SIZE picked.")
        open.isEmpty() -> Headline(TeamTab.DEFENSE, "Solid", StatusTone.GOOD, "No shared weak spot.")
        else -> Headline(TeamTab.DEFENSE, "Open", if (open.size >= 3) StatusTone.BAD else StatusTone.WARN, "Open to ${nameList(open.map { it.type }, SHOWN)}.")
    }
}

internal fun offenseHeadline(part: OffensePart): Headline {
    val gaps = part.gaps
    val guess = if (part.guessed.isEmpty()) "" else if (part.guessed.size == 1) " One Pokémon is a guess." else " ${part.guessed.size} Pokémon are guesses."
    return when {
        part.filled == 0 -> Headline(TeamTab.OFFENSE, "Not yet", StatusTone.NEUTRAL, "Add Pokémon to see this.")
        !part.attacks -> Headline(TeamTab.OFFENSE, "Not yet", StatusTone.NEUTRAL, "Pick attacking moves to see this.")
        gaps.isEmpty() -> Headline(TeamTab.OFFENSE, "Covered", StatusTone.GOOD, "You hit all 18 types super effectively.$guess")
        else -> Headline(TeamTab.OFFENSE, "Gaps", if (gaps.size >= 3) StatusTone.BAD else StatusTone.WARN, "Nothing super effective into ${nameList(gaps.map { it.type }, SHOWN)}.$guess")
    }
}

internal fun threatsHeadline(part: ThreatsPart, anyMoves: Boolean): Headline {
    val none = part.rows.count { it.level == ThreatLevel.DANGER }
    val one = part.rows.count { it.level == ThreatLevel.WATCH }
    val all = part.rows.size
    return when {
        !anyMoves -> Headline(TeamTab.THREATS, "Not yet", StatusTone.NEUTRAL, "Pick moves to see this.")
        all == 0 -> Headline(TeamTab.THREATS, "Not yet", StatusTone.NEUTRAL, "There is nothing to check against yet.")
        none > 0 -> Headline(TeamTab.THREATS, "At risk", if (none * 4 >= all) StatusTone.BAD else StatusTone.WARN, "$none of $all ${if (none == 1) "has" else "have"} no answer.")
        one > 0 -> Headline(TeamTab.THREATS, "Thin", StatusTone.WARN, "$one of $all ${if (one == 1) "has" else "have"} only one answer.")
        else -> Headline(TeamTab.THREATS, "Handled", StatusTone.GOOD, "All $all have two answers or more.")
    }
}
