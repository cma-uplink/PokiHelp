package app.pokihelp.feature.search

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.RANK_EXACT
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.search

/** What TalkBack hears for a group header: "Pokémon, 20 of 64". */
internal fun groupSpoken(label: String, count: String): String = "$label, $count"

/** The field's hint. */
internal const val SEARCH_HINT_ALL = "Search ${AppIdentity.APP_NAME}"

/** Two searches with filters, offered while the field is empty. */
internal val SEARCH_EXAMPLES = listOf("type:fire speed>100", "move:trick room")

/** Recent searches shown, and rows of a group before "Show all". */
internal const val SEARCH_ROWS = 3

/** How many of a group's results a search keeps when they are only close to what was typed; real matches are all kept. */
internal const val SEARCH_GROUP_LIMIT = 20

/** [found] (best match first) without the far matches: every real match of [query], and typo matches only up to [SEARCH_GROUP_LIMIT]. */
internal fun <T> realMatches(query: String, found: List<T>, name: (T) -> String): List<T> {
    val q = SearchQuery.of(query)
    return found.take(maxOf(SEARCH_GROUP_LIMIT, found.count { x -> q.rank(name(x))?.let(::isDirect) == true }))
}

/** Pokémon in the order people use them ([ranks], 1 is the most used): the one typed in full first, unranked ones last, typo matches after every real one. */
internal fun byUsage(query: String, found: List<Species>, ranks: Map<String, Int>, filtered: Boolean): List<Species> {
    val q = SearchQuery.of(query)
    return found.sortedWith(
        compareBy({ s -> if (filtered) 1 else when (val r = q.rank(s.name)) { RANK_EXACT -> 0; else -> if (r == null || isDirect(r)) 1 else r } }, { ranks[it.id] ?: Int.MAX_VALUE }),
    )
}

/** Everything the search page lists for [query]: every real match, Pokémon by usage. */
internal fun searchEverything(query: String, data: GameData, ranks: Map<String, Int>): SearchResults {
    val r = search(query, data, limitPerGroup = Int.MAX_VALUE)
    if (r.filters.isNotEmpty()) return r.copy(species = byUsage(query, r.species, ranks, filtered = true))
    val species = byUsage(query, realMatches(query, r.species) { it.name }, ranks, filtered = false)
    return r.copy(
        species = species, moves = realMatches(query, r.moves) { it.name }, abilities = realMatches(query, r.abilities) { it.name },
        items = realMatches(query, r.items) { it.name }, speciesTotal = species.size,
    )
}
