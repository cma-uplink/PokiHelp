package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.feature.teams.legalSp
import kotlinx.serialization.json.Json

// Own Json, as TeamsStore: defaults are written so a later change of a default never changes what a saved calc means.
private val lastCalcJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun encodeLastCalc(inputs: CalcInputs): String = lastCalcJson.encodeToString(CalcInputs.serializer(), inputs)

/**
 * The saved calc, or null when there is none, it can't be read, or it names a species, move or item the current data no
 * longer has (data updates over the air). Null means "start from the defaults"; this never throws.
 */
fun decodeLastCalc(json: String?, data: GameData): CalcInputs? =
    json?.let { runCatching { lastCalcJson.decodeFromString(CalcInputs.serializer(), it) }.getOrNull() }?.let { knownInputs(it, data) }

private fun known(s: Side, data: GameData) = s.speciesId in data.speciesById &&
    (s.moveId == null || s.moveId in data.movesById) && (s.item == null || s.item in data.itemsById) &&
    (s.ability == null || s.ability in data.abilitiesById)

/** [inputs] when every id the calc needs still exists; an attacker without a move yet is fine (a gone compare side, foe 2 or ally is dropped alone); else null. Ids only, so it is cheap. */
fun withKnownIds(inputs: CalcInputs, data: GameData): CalcInputs? {
    if (!known(inputs.attacker, data) || !known(inputs.defender, data)) return null
    val compare = inputs.compare
    fun Side.known() = copy(helpers = helpers.filter { it in data.speciesById }, stockpiles = stockpiles.coerceIn(Counter.STOCKPILES.min, Counter.STOCKPILES.max))
    // A gone compare side, foe 2 or ally is dropped alone; the calc itself still opens.
    return inputs.copy(
        attacker = inputs.attacker.known(), defender = inputs.defender.known(),
        compare = compare?.takeIf { it.moveId != null && known(it, data) },
        compareField = inputs.compareField?.takeIf { compare != null && compare.moveId != null && known(compare, data) },
        // Partners are only built in Doubles with a spread move, so knownInputs' build may not reach them: clamp their SP here.
        foe2 = inputs.foe2?.takeIf { known(it, data) }?.let { it.copy(sp = legalSp(data, it.sp)) },
        ally = inputs.ally?.takeIf { known(it, data) }?.let { it.copy(sp = legalSp(data, it.sp)) },
    )
}

/**
 * [withKnownIds] plus a full build, which also rejects what ids can't show, such as SP outside the current rules. A compare side
 * that fails the build is dropped alone, as a gone one is.
 */
fun knownInputs(inputs: CalcInputs, data: GameData): CalcInputs? {
    val known = withKnownIds(inputs, data) ?: return null
    return listOf(known, known.copy(compare = null, compareField = null), known.copy(compare = null, compareField = null, foe2 = null, ally = null)).distinct().firstOrNull { i ->
        // The pinned side's damage alone shows whether it builds; its KO odds are worked out later, off the main thread.
        runCatching { buildState(i, data); pinnedInputs(i)?.let { damageOf(data, it) } }.isSuccess
    }
}
