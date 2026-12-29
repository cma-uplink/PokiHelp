package app.pokihelp.feature.collection

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Species
import app.pokihelp.feature.teams.filterByName

/**
 * Spec 6.5: [ticked] is the whole owned set wanted after saving. Kept entries keep their builds and addedAt; new ids are
 * added at [now], in id order. Ids the list never showed (not in this data) stay ticked, so they are kept.
 */
fun applyTicks(entries: List<OwnedEntry>, ticked: Set<String>, now: Long): List<OwnedEntry> {
    val have = entries.mapTo(HashSet()) { it.speciesId }
    return entries.filter { it.speciesId in ticked } + ticked.filter { it !in have }.sorted().map { OwnedEntry(it, addedAt = now) }
}

/** How many Pokémon a save would add or remove. */
fun tickChanges(owned: Set<String>, ticked: Set<String>): Int = (owned - ticked).size + (ticked - owned).size

/** Pokémon a save would remove and their builds; the save asks first when [builds] is above 0. */
data class Removal(val pokemon: Int, val builds: Int)

fun removal(entries: List<OwnedEntry>, ticked: Set<String>): Removal =
    entries.filter { it.speciesId !in ticked }.let { gone -> Removal(gone.size, gone.sumOf { it.builds.size }) }

/** "Remove 2 Pokémon and their 3 builds?" */
fun removalQuestion(r: Removal): String =
    if (r.pokemon == 1) "Remove 1 Pokémon and its ${if (r.builds == 1) "build" else "${r.builds} builds"}?"
    else "Remove ${r.pokemon} Pokémon and their ${if (r.builds == 1) "1 build" else "${r.builds} builds"}?"

fun changesLabel(n: Int): String = when (n) { 0 -> "No changes"; 1 -> "Save 1 change"; else -> "Save $n changes" }

/** The tick list's rows: species with every chosen type, then the name search (as the team species picker ranks it). */
fun bulkRows(roster: List<Species>, query: String, types: List<String>): List<Species> =
    filterByName(roster.filter { s -> types.all { it in s.types } }, query) { it.name }

/** What leaving with changes says: "14 changes are not saved." */
fun unsavedText(n: Int): String = if (n == 1) "1 change is not saved." else "$n changes are not saved."
