package app.pokihelp.core.domain

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import java.text.Normalizer

private val MARKS = Regex("\\p{M}+")

fun normalizeForSearch(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase().filter { it.isLetterOrDigit() }

private val APOSTROPHES = Regex("['\u2019]")

/**
 * The words of [s] for search: accents and case dropped, apostrophes removed inside a word ("Farfetch'd" is one word), any
 * other mark (space, hyphen, dot) splits. Joined, they equal [normalizeForSearch].
 */
fun searchWords(s: String): List<String> =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").replace(APOSTROPHES, "").lowercase()
        .splitWhere { !it.isLetterOrDigit() }

private inline fun String.splitWhere(isBreak: (Char) -> Boolean): List<String> {
    val out = ArrayList<String>(4)
    var start = -1
    for (i in indices) {
        if (isBreak(this[i])) { if (start >= 0) { out += substring(start, i); start = -1 } } else if (start < 0) start = i
    }
    if (start >= 0) out += substring(start)
    return out
}

data class SearchResults(
    val species: List<Species>,
    val moves: List<Move>,
    val abilities: List<Ability>,
    val items: List<Item>,
    /** Filters found in the query, for the chips above the results. */
    val filters: List<QueryFilter> = emptyList(),
    /** How many Pokémon matched before the cut to the group limit. */
    val speciesTotal: Int = species.size,
    /** Only a half-typed filter ("spe >", "type:"): the screen keeps what it showed before. */
    val incomplete: Boolean = false,
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

/**
 * [query] as typed. Exact, prefix, word start, substring, nickname, then typo matches (fewest edits first); ties by name.
 * Typo matches only fill what is left under [limit].
 */
internal fun <T> rankByName(items: List<T>, query: String, limit: Int, name: (T) -> String): List<T> {
    val q = SearchQuery.of(query)
    return items.mapNotNull { item ->
        val key = searchKey(name(item))
        q.rank(key)?.let { Triple(it, key.text, item) }
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }
}

/**
 * [query] may hold filters (see [parseQuery]). Filters are about Pokémon, so a filtered search shows only the Pokémon the Dex
 * lists: by match then name when there is name text, else strongest (BST) first.
 */
fun search(query: String, data: GameData, limitPerGroup: Int = 20): SearchResults {
    val parsed = parseQuery(query, data)
    val q = normalizeForSearch(parsed.text)
    if (q.isEmpty() && !parsed.hasFilters) {
        return SearchResults(emptyList(), emptyList(), emptyList(), emptyList(), parsed.filters, incomplete = parsed.pending)
    }
    if (parsed.hasFilters) {
        val matched = matchSpecies(data.species.filter { it.inDex }, parsed)
        val sorted = if (q.isEmpty()) matched.map { it.first }.sortedWith(compareByDescending<Species> { it.baseStats.total }.thenBy { it.num })
        else matched.sortedWith(compareBy({ it.second }, { normalizedName(it.first.name) })).map { it.first }
        return SearchResults(sorted.take(limitPerGroup), emptyList(), emptyList(), emptyList(), parsed.filters, speciesTotal = sorted.size)
    }
    return SearchResults(
        species = rankByName(data.species, parsed.text, limitPerGroup) { it.name },
        moves = rankByName(data.moves, parsed.text, limitPerGroup) { it.name },
        abilities = rankByName(data.abilities, parsed.text, limitPerGroup) { it.name },
        items = rankByName(data.items, parsed.text, limitPerGroup) { it.name },
        filters = parsed.filters,
    )
}
