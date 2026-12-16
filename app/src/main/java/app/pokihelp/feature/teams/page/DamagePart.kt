package app.pokihelp.feature.teams.page

import app.pokihelp.feature.teams.CounterRow
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.countersAgainst

/**
 * [foe], the chosen one of [list] (or the one that was picked before it left the list), against each of the six: both best hits,
 * Speed and who wins. Null without a foe. [pair], [foes] and [doubles] are what this was worked out for. [setNote]: which set it uses.
 */
data class DamagePart(
    val foes: Foes, val pair: DamagePair, val doubles: Boolean, val list: List<Foe>, val foe: Foe?, val rows: List<CounterRow>, val setNote: String? = null,
)

fun damagePart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit): DamagePart {
    val list = cache.foes(input)
    val picked = input.pair.foe
    val foe = list.firstOrNull { it.key == picked }
        ?: (input.foes as? Foes.Top)?.let { top -> picked?.let { topFoe(input.data, top, it) } }
        ?: list.firstOrNull()
        ?: return DamagePart(input.foes, input.pair, input.doubles, emptyList(), null, emptyList())
    val note = when {
        input.foes is Foes.Team -> null // its own set
        foe.fromUsage -> "Most used set"
        else -> DEFAULT_BUILD_NOTE
    }
    return DamagePart(input.foes, input.pair, input.doubles, list, foe, countersAgainst(input.data, input.slots, foe.threat, input.doubles, checkCancel), note)
}
