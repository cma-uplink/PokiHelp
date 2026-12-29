package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.domain.damage.koWord
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.core.domain.displayName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

const val MAX_SAVED_CALCS = 100
const val MAX_HISTORY = 30
const val SAVE_CALC_FAILED = "Couldn't save the calc. Try again."
const val DELETE_CALC_FAILED = "Couldn't delete the calc. Try again."

/** One saved or recent calc (spec 2). Its title comes from the inputs, so a data update renames it correctly, until the player gives it a [name]. */
@Serializable
data class SavedCalc(val id: String, val savedAt: Long, val inputs: CalcInputs, val name: String? = null)

/** Readable entries, newest first, plus raw entries this version can't read (kept, so a save never destroys them). */
data class SavedCalcList(val entries: List<SavedCalc> = emptyList(), val unreadable: List<JsonElement> = emptyList())

enum class SaveOutcome { SAVED, DUPLICATE, FULL }

/** A row on the Saved tab: both builds and what the hit does. [named]: the player's own title. */
data class SavedCalcRow(
    val id: String, val title: String, val subtitle: String, val inputs: CalcInputs, val range: String = "", val ko: String = "", val band: KoBand = KoBand.SURVIVES, val named: Boolean = false,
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

/** The saved list with [id] called [name]; a blank name brings the made one back. Null when there is no such calc. */
fun renamed(list: SavedCalcList, id: String, name: String): SavedCalcList? =
    if (list.entries.none { it.id == id }) null else list.copy(entries = list.entries.map { if (it.id == id) it.copy(name = name.trim().take(MAX_CALC_NAME).ifEmpty { null }) else it })

const val MAX_CALC_NAME = 60

/** Rows for the entries whose ids the data still has; the rest stay stored but hidden. [recent]: titles name the move too. Works out every hit: call it off the main thread. */
fun savedRows(list: SavedCalcList?, data: GameData, recent: Boolean = false): List<SavedCalcRow> = list?.entries.orEmpty().mapNotNull { e ->
    withKnownIds(e.inputs, data)?.takeIf { it.attacker.moveId != null }?.let {
        val hit = damageOf(data, it)
        val ko = koOf(hit, it.defender.item == "sitrusberry")
        SavedCalcRow(
            e.id, e.name ?: calcTitle(it, data, recent), calcSubtitle(it, data), it, formatRange(hit.minPercent, hit.maxPercent), koWord(ko, uses = hit.hits.size > 1, immune = hit.effectiveness == 0.0),
            koBadgeBand(verdictKind(ko), ko?.hits), named = e.name != null,
        )
    }
}

/** "Garchomp into Incineroar"; [withMove]: "Garchomp Dragon Claw into Garchomp". */
fun calcTitle(i: CalcInputs, data: GameData, withMove: Boolean = false): String {
    fun name(s: Side) = displayName(data.speciesById.getValue(s.speciesId))
    return name(i.attacker) + (if (withMove) " ${data.movesById.getValue(i.attacker.moveId!!).name}" else "") + " into ${name(i.defender)}"
}

/** "Life Orb Adamant vs Sitrus Impish": each side's item in short, then its nature. */
fun calcSubtitle(i: CalcInputs, data: GameData): String = "${buildWords(i.attacker, data)} vs ${buildWords(i.defender, data)}"

private fun buildWords(s: Side, data: GameData): String = listOfNotNull(shortItem(data, s), s.nature.displayName).joinToString(" ")

/** "Sitrus", "Scarf", "Life Orb"; null for no item and for a Mega's own stone, which its name says. */
private fun shortItem(data: GameData, s: Side): String? =
    if (s.item == null || isOwnMegaStone(data, s.item, data.speciesById.getValue(s.speciesId))) null else itemName(data, s.item).removeSuffix(" Berry").removePrefix("Choice ")
