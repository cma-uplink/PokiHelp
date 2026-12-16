package app.pokihelp.feature.teams.page

import app.pokihelp.feature.teams.MAX_META_THREATS
import app.pokihelp.feature.teams.ThreatSummary
import app.pokihelp.feature.teams.countersAgainst
import app.pokihelp.feature.teams.threatSummary

/** One row per foe, in [foeThreats] order, so a row's position is the pair's `foe`. Empty without a team or a known foe. */
data class ThreatsPart(val rows: List<ThreatSummary>)

fun threatsPart(input: AnalysisInput, checkCancel: () -> Unit): ThreatsPart {
    if (input.slots.none { it.speciesId in input.data.speciesById }) return ThreatsPart(emptyList())
    return ThreatsPart(foeThreats(input.data, input.foes).take(MAX_META_THREATS).map { (species, threat) ->
        checkCancel()
        threatSummary(species, countersAgainst(input.data, input.slots, threat, input.doubles, checkCancel))
    })
}
