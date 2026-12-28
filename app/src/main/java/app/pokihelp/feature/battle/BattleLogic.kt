package app.pokihelp.feature.battle

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.GridSide
import app.pokihelp.core.designsystem.percentText
import app.pokihelp.core.domain.brain.LEAD_DOUBLES
import app.pokihelp.core.domain.brain.LEAD_SINGLES
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.OpponentAnswer
import app.pokihelp.core.domain.brain.PICK_DOUBLES
import app.pokihelp.core.domain.brain.PICK_SINGLES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.battleName
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.core.designsystem.components.StatusTone

fun pickCount(doubles: Boolean) = if (doubles) PICK_DOUBLES else PICK_SINGLES
fun leadCount(doubles: Boolean) = if (doubles) LEAD_DOUBLES else LEAD_SINGLES

/** Shown instead of a plan when the team can't fill a bring (spec 9.3 edge cases). */
fun tooFewMessage(doubles: Boolean) = "Add at least ${pickCount(doubles)} Pokémon to your team."

fun filledCount(slots: List<TeamSlot>) = slots.count { it.speciesId != null }

/** [slots] padded or cut to six, so slot indices always match a team. */
fun sixSlots(slots: List<TeamSlot>): List<TeamSlot> = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

val EMPTY_SIX: List<TeamSlot> = sixSlots(emptyList())

/**
 * Undo of the planner's "Clear" (item 31): [before]'s Pokémon come back in their slots. A slot filled since the clear keeps its
 * new Pokémon, so the latest pick wins.
 */
fun restoredOpponents(now: List<TeamSlot>, before: List<TeamSlot>): List<TeamSlot> =
    sixSlots(now).mapIndexed { i, slot -> if (slot.speciesId != null) slot else before.getOrNull(i) ?: slot }

/** A Pokémon of either side as the reasons name it: "Mega Garchomp Z" with its stone. */
fun nameOf(data: GameData, slot: TeamSlot): String = battleName(data, slot)

/** What the picker offers for their slot [index]: [roster] minus species sharing a num with another of their slots (Species Clause). */
fun opponentChoices(data: GameData, roster: List<Species>, opponents: List<TeamSlot>, index: Int): List<Species> {
    val taken = opponents.filterIndexed { i, _ -> i != index }.mapNotNullTo(HashSet()) { s -> s.speciesId?.let(data.speciesById::get)?.num }
    return roster.filter { it.num !in taken }
}

/** Sample team [index]'s six slots (their sample builds), or null when there is no such team. */
fun samplePreset(metaTeams: List<MetaTeam>, index: Int?): List<TeamSlot>? = index?.let(metaTeams::getOrNull)?.slots?.let(::sixSlots)

data class AnswerTag(val text: String, val tone: StatusTone)

/**
 * "Beaten by Rotom-Wash" GOOD, "Speed tie with Garchomp" WARN, "No answer" BAD (spec 9.2). [mine]: the user's six. Your own
 * six hold one of each species, so the tag keeps the short name and stays on the row's line.
 */
fun answerTag(data: GameData, answer: OpponentAnswer, mine: List<TeamSlot>): AnswerTag {
    val best = answer.bestSlot?.let(mine::getOrNull)?.speciesId?.let { displayName(data, it) }
    return when {
        best != null && answer.outcome == Matchup.WINS -> AnswerTag("Beaten by $best", StatusTone.GOOD)
        best != null && answer.outcome == Matchup.SPEED_TIE -> AnswerTag("Speed tie with $best", StatusTone.WARN)
        else -> AnswerTag("No answer", StatusTone.BAD)
    }
}

/** One of the user's members in a plan section, with the reasons that name it. */
data class MemberLine(val slot: Int, val reasons: List<Reason>)

/** A [BringPlan] laid out for the result card: reasons sorted into Bring, Lead and Leave, and attached to members. */
data class PlanView(
    val bring: List<MemberLine>,
    val lead: List<Int>,
    val back: List<Int>,
    val leave: List<MemberLine>,
    val leadReasons: List<Reason>,
    /** Bring and Leave reasons that name no single member. */
    val otherReasons: List<Reason>,
    /** Why the back pair: what they beat once they come in (coach item 2). */
    val backReasons: List<Reason> = emptyList(),
)

private enum class Section { BRING, LEAD, BACK, LEAVE }

private fun sectionOf(r: Reason) = when {
    r.key.startsWith("lead", ignoreCase = true) || r.text.startsWith("Lead ") -> Section.LEAD
    r.key.startsWith("back", ignoreCase = true) || r.text.startsWith("Back ") -> Section.BACK
    r.key.startsWith("leave", ignoreCase = true) || r.text.startsWith("Leave ") -> Section.LEAVE
    else -> Section.BRING
}

/**
 * The reason names member [slot] when its key has the species id as a ":" part ("bring:incineroar"), or its text starts
 * with "Bring Incineroar"/"Leave Incineroar" (spec 5.12 wording). The engine's key format is not fixed, so both are read.
 */
private fun names(data: GameData, r: Reason, slot: TeamSlot, section: Section): Boolean {
    val id = slot.speciesId ?: return false
    if (id in r.key.split(':')) return true
    val verb = if (section == Section.LEAVE) "Leave " else "Bring "
    return r.text.startsWith(verb + nameOf(data, slot))
}

fun planView(data: GameData, plan: BringPlan, mine: List<TeamSlot>): PlanView {
    val leave = mine.indices.filter { mine[it].speciesId != null && it !in plan.bring }
    val bySection = plan.reasons.groupBy(::sectionOf)
    val other = mutableListOf<Reason>()
    fun attach(section: Section, slots: List<Int>): List<MemberLine> {
        val lines = slots.associateWith { mutableListOf<Reason>() }
        bySection[section].orEmpty().forEach { r ->
            val owner = slots.firstOrNull { names(data, r, mine[it], section) }
            if (owner != null) lines.getValue(owner) += r.withoutWho() else other += r
        }
        return slots.map { MemberLine(it, lines.getValue(it)) }
    }
    val bring = attach(Section.BRING, plan.bring)
    val left = attach(Section.LEAVE, leave)
    return PlanView(
        bring, plan.lead, plan.back, left, bySection[Section.LEAD].orEmpty().map { it.withoutWho() }, other,
        bySection[Section.BACK].orEmpty().map { it.withoutWho() },
    )
}

/** "Bring Garchomp: beats Kingambit" shown under Garchomp reads "Beats Kingambit": the row already names who (density pass). */
private fun Reason.withoutWho(): Reason {
    val cut = text.indexOf(": ")
    if (cut < 0 || listOf("Bring ", "Leave ", "Lead ", "Back ").none { text.startsWith(it) }) return this
    return copy(text = text.substring(cut + 2).replaceFirstChar { it.uppercaseChar() })
}

/** "Incineroar, Garchomp, Rotom-Wash, Whimsicott": an alternative's bring line. */
fun bringLine(data: GameData, plan: BringPlan, mine: List<TeamSlot>): String =
    plan.bring.mapNotNull(mine::getOrNull).joinToString(", ") { nameOf(data, it) }

/** Bad first, then Even, then Good (spec 9.3); worst value first within a verdict (wave 2), else the engine's order. */
fun sortedMatchups(list: List<MetaMatchup>): List<MetaMatchup> = list.sortedWith(compareByDescending<MetaMatchup> { it.verdict.ordinal }.thenBy { it.value })

/** The meta-check hero leans to the bigger side: Bad when more bad than good, Good when more good, else neutral (null). */
fun metaCheckTone(good: Int, bad: Int): StatusTone? = when {
    bad > good -> StatusTone.BAD
    good > bad -> StatusTone.GOOD
    else -> null
}

/** "2 good, 3 even, 1 bad". */
fun metaSummary(list: List<MetaMatchup>): String {
    fun n(v: MatchVerdict) = list.count { it.verdict == v }
    return "${n(MatchVerdict.GOOD)} good, ${n(MatchVerdict.EVEN)} even, ${n(MatchVerdict.BAD)} bad"
}

/** A matchup grid square's side line: "You: Earthquake 85.2%–100%", "They: no damaging move". */
fun gridSideLine(data: GameData, who: String, side: GridSide?): String =
    if (side == null) "$who: no damaging move"
    else "$who: ${data.movesById[side.moveId]?.name ?: side.moveId} ${percentText(side.minPercent)}–${percentText(side.maxPercent)}"

/** What a row's sprite says aloud: "Garchomp, in your 4" for the planner's picks, else the name. */
fun gridRowSpoken(name: String, picked: Boolean, pickSize: Int): String = if (picked) "$name, in your $pickSize" else name

/** The Meta check's hero line for tournament teams: "How your team does against the top 20 tournament teams from Limitless, worst first. Each card says which 4 to bring." */
fun topIntro(teams: Int, pick: Int): String =
    "How your team does against the top $teams tournament teams from Limitless, worst first. Each card says which $pick to bring."
