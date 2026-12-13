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
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

internal fun <T> rankByName(items: List<T>, q: String, limit: Int, name: (T) -> String): List<T> =
    items.mapNotNull { item ->
        val n = normalizeForSearch(name(item))
        val score = when {
            n == q -> 0
            n.startsWith(q) -> 1
            n.contains(q) -> 2
            else -> return@mapNotNull null
        }
        Triple(score, n, item)
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }

fun search(query: String, data: GameData, limitPerGroup: Int = 20): SearchResults {
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
    return SearchResults(
        species = rankByName(data.species, q, limitPerGroup) { it.name },
        moves = rankByName(data.moves, q, limitPerGroup) { it.name },
        abilities = rankByName(data.abilities, q, limitPerGroup) { it.name },
        items = rankByName(data.items, q, limitPerGroup) { it.name },
    )
}
