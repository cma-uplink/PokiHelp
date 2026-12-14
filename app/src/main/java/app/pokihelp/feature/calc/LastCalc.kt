package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import kotlinx.serialization.json.Json

// Own Json, as TeamsStore: defaults are written so a later change of a default never changes what a saved calc means.
private val lastCalcJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun encodeLastCalc(inputs: CalcInputs): String = lastCalcJson.encodeToString(CalcInputs.serializer(), inputs)

/**
 * The saved calc, or null when there is none, it can't be read, or it names a species, move or item the current data no
 * longer has (data updates over the air). Null means "start from the defaults"; this never throws.
 */
fun decodeLastCalc(json: String?, data: GameData): CalcInputs? {
    val inputs = json?.let { runCatching { lastCalcJson.decodeFromString(CalcInputs.serializer(), it) }.getOrNull() } ?: return null
    val idsKnown = inputs.attacker.moveId != null && listOf(inputs.attacker, inputs.defender).all { s ->
        s.speciesId in data.speciesById &&
            (s.moveId == null || s.moveId in data.movesById) &&
            (s.item == null || s.item in data.itemsById)
    }
    // buildState also rejects what an id check can't see, such as SP outside the current rules.
    return inputs.takeIf { idsKnown && runCatching { buildState(it, data) }.isSuccess }
}
