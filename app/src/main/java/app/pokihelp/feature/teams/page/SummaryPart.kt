package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.domain.brain.AttackMix
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.attackMix
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.designsystem.components.StatusTone
import kotlinx.coroutines.CancellationException

/**
 * [score]: the grade, null when the brain is unavailable or still on its way ([brainPending]). The three headlines come from the other tabs' parts ([headlines]), so they always agree.
 * [plans] and [pilot]: "How it wins" and its Easy / Medium / Hard badge, read from the members alone ([winPlans], [pilotLevel]); null pilot for an empty team.
 */
data class SummaryPart(
    val score: TeamScore?, val jobs: List<Job>, val todo: List<Todo>, val brainPending: Boolean = false, val threats: BrainThreats? = null,
    val plans: List<WinPlan> = emptyList(), val pilot: PilotLevel? = null,
    /** The Switch-ins row (pivot spec 4): the score's own switch-in cases; null without the real brain or a filled member. */
    val switchIns: app.pokihelp.core.domain.brain.SwitchInReport? = null,
    /** The attackers all lean one way ([attackMix]); null when they are mixed. */
    val mix: AttackMix? = null,
)

fun summaryPart(input: AnalysisInput, checkCancel: () -> Unit): SummaryPart {
    val jobs = teamJobs(
        input.data, input.slots, input.doubles, (input.brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain)?.bans?.moves.orEmpty(),
    )
    val todo = leftToDo(input.data, input.rosterIds, input.slots)
    val plans = winPlans(input.data, input.slots, input.doubles)
    val pilot = pilotLevel(input.data, input.slots, input.doubles)
    checkCancel()
    val score = try {
        input.brain?.score(input.slots, checkCancel)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null // the grade is unavailable; what the team brings and what is left still show
    }
    val switchIns = (input.brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain)?.let { b ->
        try {
            b.membersOf(input.slots).takeIf { it.isNotEmpty() }?.let { b.switches.report(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val mix = input.slots.mapNotNull { memberFacts(input.data, it) }.let { ms -> (input.brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain)?.let { attackMix(it, ms) } ?: attackMix(ms) }
    return SummaryPart(score, jobs, todo, input.brainPending, input.brain?.context?.threatSource(), plans, pilot, switchIns, mix)
}

/** One tab in a word and a sentence ([shorter]: the same with fewer names, for a narrow row); [source] says what it was checked against ("Top 20 · Smogon, Nov 2026"). */
data class Headline(val tab: TeamTab, val word: String, val tone: StatusTone, val text: String, val source: String? = null, val shorter: List<String> = emptyList(), /** The row's name when it isn't the tab's. */ val title: String = tab.label)

private const val SHOWN = 3 // type names in a headline before "+2"

/** Types named in a one-line headline (wave 3 item 8): up to two by name ("No super effective move vs Water"), else how many ("17 types"); the tab lists them. */
internal fun typesShort(types: List<String>): String = if (types.size <= 2) nameList(types) else "${types.size} types"

/** Defense, Offense and Threats as their own tabs say it. A part still on its way says so. */
fun headlines(a: TeamAnalysis): List<Headline> = listOf(
    if (TeamTab.DEFENSE in a.failed) unavailable(TeamTab.DEFENSE) else a.defense?.let(::defenseHeadline) ?: checking(TeamTab.DEFENSE),
    if (TeamTab.OFFENSE in a.failed) unavailable(TeamTab.OFFENSE) else a.offense?.let(::offenseHeadline) ?: checking(TeamTab.OFFENSE),
    if (TeamTab.THREATS in a.failed) unavailable(TeamTab.THREATS)
    else a.threats?.let { threatsHeadline(it, noMoves = a.offense?.let { o -> o.filled > 0 && o.guessed.size == o.filled } == true) } ?: checking(TeamTab.THREATS),
)

/** The word of a check that is still on its way. */
internal const val CHECKING = "Checking"

/** "Attackers: All physical": shown only when there is something to say, under Offense, whose tab it opens. */
internal fun mixHeadline(m: AttackMix) = Headline(TeamTab.OFFENSE, m.word, StatusTone.WARN, m.short.first(), shorter = m.short.drop(1), title = "Attackers")

private fun checking(tab: TeamTab) = Headline(tab, CHECKING, StatusTone.NEUTRAL, "One moment")
private fun unavailable(tab: TeamTab) = Headline(tab, "Unknown", StatusTone.NEUTRAL, "This can't be worked out right now")

internal fun defenseHeadline(part: DefensePart): Headline {
    val open = part.open
    return when {
        part.filled == 0 -> Headline(TeamTab.DEFENSE, "Not yet", StatusTone.NEUTRAL, "Add Pokémon to see this")
        open.isEmpty() && part.filled < TEAM_SIZE -> Headline(TeamTab.DEFENSE, "Fine so far", StatusTone.NEUTRAL, "$NO_WEAKNESS with ${part.filled} of $TEAM_SIZE picked")
        open.isEmpty() -> Headline(TeamTab.DEFENSE, "Solid", StatusTone.GOOD, NO_WEAKNESS)
        else -> Headline(TeamTab.DEFENSE, defenseWord(open.size), if (open.size >= 3) StatusTone.BAD else StatusTone.WARN, weakTo(open.map { it.type }, SHOWN), shorter = (minOf(SHOWN, open.size) - 1 downTo 1).map { n -> weakTo(open.map { it.type }, n) })
    }
}

internal const val NO_WEAKNESS = "No shared weakness"

/** "Weak to Rock, Ice", with "+2" for the types past the first [named]. */
private fun weakTo(types: List<String>, named: Int): String = "Weak to ${types.take(named).joinToString(", ")}${if (types.size > named) " +${types.size - named}" else ""}"

/** Defense's fixed words (UI audit A5): "Solid", then "1 weakness", "2 weaknesses" (Watch) and more (Problem). */
internal fun defenseWord(open: Int): String = when {
    open <= 0 -> "Solid"
    open == 1 -> "1 weakness"
    else -> "$open weaknesses"
}

/** Offense's fixed words: "Covered", then "1 gap", "2 gaps" and more (Problem). */
internal fun offenseWord(gaps: Int): String = when {
    gaps <= 0 -> "Covered"
    gaps == 1 -> "1 gap"
    else -> "$gaps gaps"
}

/** Threats' word when nothing is left to do; else the Summary counts the foes nobody beats ("3 threats") or only one does ("18 at risk"). */
internal const val THREATS_HANDLED = "Handled"

/** The Defense headline warns ("Weak to …", Watch or Problem): the shared weak spot the mascot warns about. */
fun bigWeakness(defense: DefensePart?): Boolean =
    defense != null && defenseHeadline(defense).tone.let { it == StatusTone.WARN || it == StatusTone.BAD }

internal fun offenseHeadline(part: OffensePart): Headline {
    val gaps = part.gaps
    val guess = if (part.guessed.isEmpty()) "" else if (part.guessed.size == 1) ", 1 Pokémon is a guess" else ", ${part.guessed.size} Pokémon are guesses"
    return when {
        part.filled == 0 -> Headline(TeamTab.OFFENSE, "Not yet", StatusTone.NEUTRAL, "Add Pokémon to see this")
        !part.attacks -> Headline(TeamTab.OFFENSE, "Not yet", StatusTone.NEUTRAL, "Pick attacking moves to see this")
        gaps.isEmpty() -> Headline(TeamTab.OFFENSE, "Covered", StatusTone.GOOD, "You hit all 18 types super effectively$guess", shorter = listOf("Hits all 18 types$guess", "Hits all 18 types"))
        else -> Headline(TeamTab.OFFENSE, offenseWord(gaps.size), StatusTone.BAD, "No super effective move vs ${typesShort(gaps.map { it.type })}$guess", shorter = listOf("No strong move vs ${typesShort(gaps.map { it.type })}"))
    }
}

/** [noMoves]: nobody on the team has a move yet, so "nobody beats it" would judge a choice that wasn't made. The words are the Threats tab's own ([threatHeadline]). */
internal fun threatsHeadline(part: ThreatsPart, noMoves: Boolean): Headline = when {
    !part.hasTeam -> Headline(TeamTab.THREATS, "Not yet", StatusTone.NEUTRAL, "Add Pokémon to see this")
    noMoves -> Headline(TeamTab.THREATS, "Not yet", StatusTone.NEUTRAL, "Pick moves to see this")
    part.rows.isEmpty() -> Headline(TeamTab.THREATS, "Not yet", StatusTone.NEUTRAL, "There is nothing to check against yet")
    part.unanswered > 0 -> Headline(TeamTab.THREATS, if (part.unanswered == 1) "1 threat" else "${part.unanswered} threats", StatusTone.BAD, threatHeadline(part), foesLabel(part.foes))
    part.safe && part.ifFirst > 0 -> Headline(
        TeamTab.THREATS, if (part.ifFirst == 1) "1 needs speed" else "${part.ifFirst} need speed", StatusTone.WARN, "${threatHeadline(part)}, ${part.ifFirst} more if you move first", foesLabel(part.foes),
        shorter = listOf(threatHeadline(part)),
    )
    !part.safe -> Headline(TeamTab.THREATS, "${part.thin} at risk", StatusTone.WARN, "Only one of yours beats ${part.thin} of ${part.rows.size} foes", foesLabel(part.foes))
    else -> Headline(TeamTab.THREATS, THREATS_HANDLED, StatusTone.GOOD, threatHeadline(part), foesLabel(part.foes))
}
