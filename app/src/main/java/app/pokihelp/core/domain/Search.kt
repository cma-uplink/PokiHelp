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
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

/** Exact, then prefix, then substring, then typo matches (fewest edits first); ties by name. */
internal fun <T> rankByName(items: List<T>, q: String, limit: Int, name: (T) -> String): List<T> =
    items.mapNotNull { item ->
        val n = normalizeForSearch(name(item))
        matchRank(n, q)?.let { Triple(it, n, item) }
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }

/** [query] may hold filters (see [parseQuery]); filters are about Pokémon, so a filtered search shows Pokémon only. */
fun search(query: String, data: GameData, limitPerGroup: Int = 20): SearchResults {
    val parsed = parseQuery(query, data)
    val q = normalizeForSearch(parsed.text)
    if (q.isEmpty() && !parsed.hasFilters) return SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
    val species = rankByName(data.species.filter(parsed::matches), q, limitPerGroup) { it.name }
    if (parsed.hasFilters) return SearchResults(species, emptyList(), emptyList(), emptyList(), parsed.filters)
    return SearchResults(
        species = species,
        moves = rankByName(data.moves, q, limitPerGroup) { it.name },
        abilities = rankByName(data.abilities, q, limitPerGroup) { it.name },
        items = rankByName(data.items, q, limitPerGroup) { it.name },
        filters = parsed.filters,
    )
}
