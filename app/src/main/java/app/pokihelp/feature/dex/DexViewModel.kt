package app.pokihelp.feature.dex

import androidx.lifecycle.ViewModel
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.DexSort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DexViewModel : ViewModel() {
    private val _filters = MutableStateFlow(DexFilters())
    val filters: StateFlow<DexFilters> = _filters.asStateFlow()

    // Each tab searches different things: switching puts the query aside and brings back the one the new tab had.
    fun onTab(t: DexTab) = _filters.update {
        if (t == it.tab) return@update it
        val saved = (it.savedQueries - t).let { m -> if (it.query.isBlank()) m - it.tab else m + (it.tab to it.query) }
        it.copy(tab = t, query = it.savedQueries[t].orEmpty(), savedQueries = saved)
    }
    fun onQuery(q: String) = _filters.update { it.copy(query = q) }
    /** Home's "Open in Dex": the Pokémon tab with that query, and no type chips left over to narrow it further. */
    fun openSearch(q: String) = _filters.update { it.copy(tab = DexTab.POKEMON, query = q, pokemonTypes = emptyList(), ownedOnly = false, favouritesOnly = false, savedQueries = it.savedQueries - DexTab.POKEMON) }
    fun onSort(s: DexSort) = _filters.update { it.copy(sort = s) }
    // Each tab keeps its own type filter, so nothing invisible carries over. The type picker caps Pokémon at two.
    fun onTypes(types: Set<String>) = _filters.update {
        if (it.tab == DexTab.POKEMON) it.copy(pokemonTypes = ALL_TYPES.filter(types::contains).take(MAX_POKEMON_TYPES)) else it.copy(moveTypes = types)
    }
    fun onCategory(c: String) = _filters.update { it.copy(categories = it.categories.toggle(c)) }
    fun onKind(k: MoveKind) = _filters.update { it.copy(kinds = it.kinds.toggled(k)) }
    fun onOwnedOnly() = _filters.update { it.copy(ownedOnly = !it.ownedOnly) }
    fun onFavouritesOnly() = _filters.update { it.copy(favouritesOnly = !it.favouritesOnly) }
    fun clearFilters() = _filters.update { it.copy(query = "", pokemonTypes = emptyList(), moveTypes = emptySet(), categories = emptySet(), kinds = emptySet(), ownedOnly = false, favouritesOnly = false) }

    private fun Set<String>.toggle(v: String) = if (v in this) this - v else this + v
}
