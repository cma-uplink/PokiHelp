package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Species
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.CounterRow
import app.pokihelp.feature.teams.countersAgainst

/** The chosen one of [foes] against each of the six: both best hits, Speed and who wins. [foeSide] opens the calc; null without a foe. */
data class DamagePart(val foes: List<Species>, val foeIndex: Int, val foeSide: Side?, val rows: List<CounterRow>) {
    val foe: Species? get() = foes.getOrNull(foeIndex)
}

fun damagePart(input: AnalysisInput, checkCancel: () -> Unit): DamagePart {
    val foes = foeThreats(input.data, input.foes)
    val at = input.pair.foe.takeIf { it in foes.indices } ?: 0
    val threat = foes.getOrNull(at)?.second ?: return DamagePart(emptyList(), 0, null, emptyList())
    return DamagePart(foes.map { it.first }, at, threat.side, countersAgainst(input.data, input.slots, threat, input.doubles, checkCancel))
}
