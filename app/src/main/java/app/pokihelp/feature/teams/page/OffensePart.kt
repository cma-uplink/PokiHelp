package app.pokihelp.feature.teams.page

import app.pokihelp.feature.teams.OffenseCoverage
import app.pokihelp.feature.teams.teamOffense

/** The 18 defending types with the team's best hit, gaps first; empty when no member has a damaging move. */
data class OffensePart(val types: List<OffenseCoverage>)

fun offensePart(input: AnalysisInput) = OffensePart(teamOffense(input.data, input.slots))
