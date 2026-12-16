package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Team
import app.pokihelp.feature.teams.TeamWarning
import app.pokihelp.feature.teams.brainui.BrainOverview
import app.pokihelp.feature.teams.validateTeam
import kotlinx.coroutines.CancellationException

/** [overview]: the grade and the checklist, null when the brain is unavailable or still on its way ([brainPending]). [warnings]: what keeps the team from being legal. */
data class SummaryPart(val overview: BrainOverview?, val warnings: List<TeamWarning>, val brainPending: Boolean = false)

fun summaryPart(input: AnalysisInput, checkCancel: () -> Unit): SummaryPart {
    val warnings = validateTeam(Team("", "", input.slots), input.data, input.rosterIds)
    val overview = input.brain?.let { b ->
        try {
            val score = b.score(input.slots)
            checkCancel()
            BrainOverview(score, b.checklist(input.slots))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null // the grade is unavailable; what is left to fix still shows
        }
    }
    return SummaryPart(overview, warnings, input.brainPending)
}
