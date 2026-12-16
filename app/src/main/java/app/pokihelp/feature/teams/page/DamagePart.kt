package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.domain.damage.MODELLED_ABILITIES
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.CounterRow
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.countersAgainst

/**
 * [foe], the chosen one of [list] (or the one that was picked before it left the list), against each of the six: both best hits,
 * Speed and who wins. Null without a foe. [pair], [foes] and [doubles] are what this was worked out for. [setNote]: which set it uses
 * and where that comes from. [assumed]: see [assumedAbilities].
 */
data class DamagePart(
    val foes: Foes, val pair: DamagePair, val doubles: Boolean, val list: List<Foe>, val foe: Foe?, val rows: List<CounterRow>, val setNote: String? = null,
    val assumed: List<String> = emptyList(),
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
        foe.fromUsage -> "Most used set: " + ((input.foes as Foes.Top).label?.let { "$it, ${monthText(input.foes.usage!!.month)}" } ?: SAMPLE_LABEL)
        else -> DEFAULT_BUILD_NOTE
    }
    return DamagePart(input.foes, input.pair, input.doubles, list, foe, countersAgainst(input.data, input.slots, foe.threat, input.doubles, checkCancel), note, assumedAbilities(input.data, input.slots))
}

/**
 * A calc can't leave an ability out: while the player has not picked one it counts the likeliest ([defaultAbility]). This names it for
 * each member where that changes a number. Intimidate and the weather and
 * terrain setters don't: the finder counts those only when they are picked, or not at all.
 */
fun assumedAbilities(data: GameData, slots: List<TeamSlot>): List<String> = slots.mapNotNull { slot ->
    val form = battleSpecies(data, slot)?.takeIf { slot.ability == null && !it.isMega } ?: return@mapNotNull null
    val ability = defaultAbility(form).takeIf { it in MODELLED_ABILITIES && it != "intimidate" && it !in WEATHER_SETTERS && it !in TERRAIN_SETTERS } ?: return@mapNotNull null
    "${form.name} has no ability yet. Damage counts ${data.abilitiesById[ability]?.name ?: ability}."
}
