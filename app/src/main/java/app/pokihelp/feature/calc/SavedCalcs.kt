package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

const val MAX_SAVED_CALCS = 100
const val MAX_HISTORY = 30
const val SAVE_CALC_FAILED = "Couldn't save the calc. Try again."
const val DELETE_CALC_FAILED = "Couldn't delete the calc. Try again."

/** One saved or recent calc (spec 2). No name: the title comes from the inputs, so a data update renames it correctly. */
@Serializable
data class SavedCalc(val id: String, val savedAt: Long, val inputs: CalcInputs)

/** Readable entries, newest first, plus raw entries this version can't read (kept, so a save never destroys them). */
data class SavedCalcList(val entries: List<SavedCalc> = emptyList(), val unreadable: List<JsonElement> = emptyList())

enum class SaveOutcome { SAVED, DUPLICATE, FULL }

/** A row on the Saved tab. */
data class SavedCalcRow(
    val id: String, val title: String, val subtitle: String, val inputs: CalcInputs,
    val spriteId: String? = null, val type: String = "normal", // the attacker's sprite and first type, for the row's sprite slot
)

// Own Json, as LastCalc: defaults are written so a later change of a default never changes what a saved calc means.
private val savedJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Null when the stored text is not a JSON array: the caller must not write then (never overwrite what we failed to read). */
fun decodeSavedCalcs(raw: String?): SavedCalcList? {
    if (raw == null) return SavedCalcList()
    val array = runCatching { savedJson.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
    val decoded = array.map { it to runCatching { savedJson.decodeFromJsonElement(SavedCalc.serializer(), it) }.getOrNull() }
    return SavedCalcList(decoded.mapNotNull { it.second }, decoded.filter { it.second == null }.map { it.first })
}

fun encodeSavedCalcs(list: SavedCalcList): String = savedJson.encodeToString(
    JsonArray.serializer(),
    JsonArray(list.entries.map { savedJson.encodeToJsonElement(SavedCalc.serializer(), it) } + list.unreadable),
)

/** [entry] on top, unless the same inputs are saved already or the list is full (unreadable entries count toward the cap). */
fun addSaved(list: SavedCalcList, entry: SavedCalc): Pair<SavedCalcList, SaveOutcome> = when {
    list.entries.any { it.inputs == entry.inputs } -> list to SaveOutcome.DUPLICATE
    list.entries.size + list.unreadable.size >= MAX_SAVED_CALCS -> list to SaveOutcome.FULL
    else -> list.copy(entries = listOf(entry) + list.entries) to SaveOutcome.SAVED
}

/** The calc on screen is in the saved list (same test as [addSaved]'s duplicate), so the Save button can read "Saved". */
fun isSaved(saved: List<SavedCalcRow>, inputs: CalcInputs): Boolean = saved.any { it.inputs == inputs }

/** Attacker, move and defender: what makes two history entries the same calc. */
private fun matchup(i: CalcInputs) = Triple(i.attacker.speciesId, i.attacker.moveId, i.defender.speciesId)

/** [entry] on top; an older entry with the same matchup goes; at most [MAX_HISTORY]. Unreadable history is dropped: it is disposable. */
fun pushHistory(list: SavedCalcList, entry: SavedCalc): SavedCalcList =
    SavedCalcList((listOf(entry) + list.entries.filter { matchup(it.inputs) != matchup(entry.inputs) }).take(MAX_HISTORY))

/**
 * Undo of "Clear" on the recent list (item 31): the [cleared] entries come back under any calc made since ([now] stays on top),
 * a matchup only once, at most [MAX_HISTORY].
 */
fun restoreHistory(now: SavedCalcList, cleared: SavedCalcList): SavedCalcList {
    val kept = now.entries.mapTo(HashSet()) { matchup(it.inputs) }
    return SavedCalcList((now.entries + cleared.entries.filter { matchup(it.inputs) !in kept }).take(MAX_HISTORY))
}

/** Rows for the entries whose ids the data still has (ids only, cheap); the rest stay stored but hidden. */
fun savedRows(list: SavedCalcList?, data: GameData): List<SavedCalcRow> = list?.entries.orEmpty().mapNotNull { e ->
    withKnownIds(e.inputs, data)?.let {
        val attacker = data.speciesById.getValue(it.attacker.speciesId)
        SavedCalcRow(e.id, calcTitle(it, data), calcSubtitle(it, data), it, attacker.spriteId, attacker.types.firstOrNull()?.lowercase() ?: "normal")
    }
}

/** "Garchomp Earthquake vs Incineroar". */
fun calcTitle(i: CalcInputs, data: GameData): String =
    "${data.speciesById.getValue(i.attacker.speciesId).name} ${data.movesById.getValue(i.attacker.moveId!!).name} vs " +
        data.speciesById.getValue(i.defender.speciesId).name

/** "Adamant \u00b7 Life Orb \u2192 Impish \u00b7 Sitrus Berry". */
fun calcSubtitle(i: CalcInputs, data: GameData): String =
    "${i.attacker.nature.displayName} \u00b7 ${itemName(data, i.attacker.item)} \u2192 ${i.defender.nature.displayName} \u00b7 ${itemName(data, i.defender.item)}"
