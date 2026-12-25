package app.pokihelp.core.domain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species

data class DexFilter(
    val query: String = "",
    val types: Set<String> = emptySet(),
    val megaOnly: Boolean = false,
    val upcomingOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
)

enum class DexSort { NUMBER, NAME, BST, SPEED }

fun dexList(data: GameData, filter: DexFilter, sort: DexSort, favorites: Set<String> = emptySet()): List<Species> {
    val q = SearchQuery.of(filter.query)
    val ranks = HashMap<String, Int>()
    val filtered = data.species.filter { s ->
        (q.isEmpty || q.rank(s.name)?.also { ranks[s.id] = it } != null) &&
            s.types.containsAll(filter.types) &&
            (!filter.megaOnly || s.isMega) &&
            (!filter.upcomingOnly || s.isUpcoming) &&
            (!filter.favoritesOnly || s.id in favorites)
    }
    val byNumber = compareBy<Species>({ it.num }, { it.forme != null }, { it.name })
    return filtered.sortedWith(
        when (sort) {
            DexSort.NUMBER -> byNumber
            DexSort.NAME -> compareBy { normalizeForSearch(it.name) }
            DexSort.BST -> compareByDescending<Species> { it.baseStats.total }.then(byNumber)
            DexSort.SPEED -> compareByDescending<Species> { it.baseStats.spe }.then(byNumber)
        }
    ).sortedBy { ranks[it.id]?.takeIf { r -> !isDirect(r) } ?: 0 } // typo matches after the real ones, closest first
}
