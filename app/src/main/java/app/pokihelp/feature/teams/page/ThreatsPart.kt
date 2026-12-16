package app.pokihelp.feature.teams.page

import app.pokihelp.feature.teams.MAX_META_THREATS
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.ThreatSummary
import app.pokihelp.feature.teams.countersAgainst
import app.pokihelp.feature.teams.threatSummary

/** One foe and how many of the team beat it. [foe] is its [Foe.key], for the Damage pair. */
data class ThreatRow(val foe: String, val summary: ThreatSummary) {
    val level: ThreatLevel get() = summary.level
}

/** One row per foe of [foes], in their order. Empty without a team ([hasTeam] false) or a known foe. */
data class ThreatsPart(val foes: Foes, val hasTeam: Boolean, val rows: List<ThreatRow>)

fun threatsPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit): ThreatsPart {
    val team = input.slots.filter { it.speciesId in input.data.speciesById }
    if (team.isEmpty()) return ThreatsPart(input.foes, false, emptyList())
    return ThreatsPart(input.foes, true, cache.foes(input).take(MAX_META_THREATS).map { foe ->
        ThreatRow(foe.key, threatSummary(foe.species, team.map { member ->
            checkCancel()
            cache.pair(member, foe.slot, input.doubles) { countersAgainst(input.data, listOf(member), foe.threat, input.doubles, checkCancel).single() }
        }))
    })
}
