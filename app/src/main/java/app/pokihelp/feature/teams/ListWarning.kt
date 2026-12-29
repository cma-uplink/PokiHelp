package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.answeredName
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.defensePart

/** The one word at the end of a team's name in the list: its worst open point, with [tone]'s mark. */
data class ListWarning(val text: String, val tone: StatusTone)

/** This many threats without an answer are a problem of their own, named by their number. */
private const val MANY_THREATS = 3

/**
 * A full team's worst open point: "3 threats" when that many have no answer, else the threat that costs the score most, else the
 * worst open type ([openType], asked only then). Null when nothing is open or the team has no grade yet.
 */
fun teamWarning(score: TeamScore, name: (speciesId: String) -> String, openType: () -> String?): ListWarning? {
    if (score.grade == null) return null
    val open = score.parts.firstOrNull { it.part == Part.THREATS }?.reasons.orEmpty().filter { it.key.startsWith("threat:") && it.key.endsWith(":0") }
    if (open.size >= MANY_THREATS) return ListWarning("${open.size} threats", StatusTone.BAD)
    open.minByOrNull { it.points }?.let { r ->
        return ListWarning(answeredName(r.text) ?: name(r.key.removePrefix("threat:").substringBeforeLast(':')), StatusTone.WARN)
    }
    return openType()?.let { ListWarning(it, StatusTone.WARN) }
}

/** [teamWarning] for a saved team: names from [data], the open type as the Defense tab ranks it. */
internal fun teamWarning(score: TeamScore, slots: List<TeamSlot>, data: GameData): ListWarning? = teamWarning(score, { displayName(data, it) }) {
    defensePart(AnalysisInput(data, emptySet(), slots, true, null, Foes.Top(emptyList()))).open.firstOrNull()?.type
}
