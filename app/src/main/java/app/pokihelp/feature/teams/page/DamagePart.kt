package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Species
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.CounterRow
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.countersAgainst

/** The chosen one of [foes] against each of the six: both best hits, Speed and who wins. [foeSide] opens the calc; null without a foe. [setNote]: which set the foe uses. */
data class DamagePart(val foes: List<Species>, val foeIndex: Int, val foeSide: Side?, val rows: List<CounterRow>, val setNote: String? = null) {
    val foe: Species? get() = foes.getOrNull(foeIndex)
}

fun damagePart(input: AnalysisInput, checkCancel: () -> Unit): DamagePart {
    val foes = foeThreats(input.data, input.foes)
    val at = input.pair.foe.takeIf { it in foes.indices } ?: 0
    val foe = foes.getOrNull(at) ?: return DamagePart(emptyList(), 0, null, emptyList())
    val note = when {
        input.foes is Foes.Team -> null // its own set
        foe.fromUsage -> "Most used set"
        else -> DEFAULT_BUILD_NOTE
    }
    return DamagePart(foes.map { it.species }, at, foe.threat.side, countersAgainst(input.data, input.slots, foe.threat, input.doubles, checkCancel), note)
}
