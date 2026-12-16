package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Species
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.CounterRow
import app.pokihelp.feature.teams.countersAgainst

/** The chosen [foe] (null when there is none) against each of the six: both best hits, Speed and who wins. [foeSide] opens the calc. */
data class DamagePart(val foe: Species?, val foeSide: Side?, val rows: List<CounterRow>)

fun damagePart(input: AnalysisInput, checkCancel: () -> Unit): DamagePart {
    val foes = foeThreats(input.data, input.foes)
    val (species, threat) = foes.getOrNull(input.pair.foe) ?: foes.firstOrNull() ?: return DamagePart(null, null, emptyList())
    return DamagePart(species, threat.side, countersAgainst(input.data, input.slots, threat, input.doubles, checkCancel))
}
