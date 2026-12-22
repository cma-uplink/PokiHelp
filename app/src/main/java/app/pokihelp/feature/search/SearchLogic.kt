package app.pokihelp.feature.search

import app.pokihelp.core.domain.SearchResults

/** "20 of 64" when the Pokémon group was cut to its limit, else how many there are. */
internal fun speciesCountText(r: SearchResults): String =
    if (r.speciesTotal > r.species.size) "${r.species.size} of ${r.speciesTotal}" else "${r.species.size}"

/** What TalkBack hears for a group header: "Pokémon, 20 of 64". */
internal fun groupSpoken(label: String, count: String): String = "$label, $count"

/** Field hints, longest first: the field shows the first one that fits, ending on plain "Search". */
internal val SEARCH_HINTS = listOf("Search Pokémon, moves, abilities, items", "Search Pokémon, moves, items", "Search")
