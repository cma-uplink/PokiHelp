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

/** Exact, then prefix, then substring, then typo matches (fewest edits first); ties by name. */
internal fun <T> rankByName(items: List<T>, q: String, limit: Int, name: (T) -> String): List<T> =
    items.mapNotNull { item ->
        val n = normalizedName(name(item))
        matchRank(n, q)?.let { Triple(it, n, item) }
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }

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
        species = rankByName(data.species, q, limitPerGroup) { it.name },
        moves = rankByName(data.moves, q, limitPerGroup) { it.name },
        abilities = rankByName(data.abilities, q, limitPerGroup) { it.name },
        items = rankByName(data.items, q, limitPerGroup) { it.name },
        filters = parsed.filters,
    )
}
