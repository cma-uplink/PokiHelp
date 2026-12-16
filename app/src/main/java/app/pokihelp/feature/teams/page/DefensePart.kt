package app.pokihelp.feature.teams.page

import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense

/** The 18 attacking types with how many of the team are weak, resist or are immune. */
data class DefensePart(val types: List<TypeCoverage>)

fun defensePart(input: AnalysisInput) = DefensePart(teamDefense(input.data.typeChart, teamDefenders(input.data, input.slots)))
