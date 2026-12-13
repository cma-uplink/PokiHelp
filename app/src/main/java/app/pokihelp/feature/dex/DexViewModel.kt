package app.pokihelp.feature.dex

import androidx.lifecycle.ViewModel
import app.pokihelp.core.domain.DexSort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DexViewModel : ViewModel() {
    private val _filters = MutableStateFlow(DexFilters())
    val filters: StateFlow<DexFilters> = _filters.asStateFlow()

    // Each tab searches different things, so switching clears the query (the type filters stay).
    fun onTab(t: DexTab) = _filters.update { it.copy(tab = t, query = "") }
    fun onQuery(q: String) = _filters.update { it.copy(query = q) }
    fun onSort(s: DexSort) = _filters.update { it.copy(sort = s) }
    fun onType(t: String) = _filters.update { it.copy(types = it.types.toggle(t)) }
    fun onCategory(c: String) = _filters.update { it.copy(categories = it.categories.toggle(c)) }
    fun clearFilters() = _filters.update { it.copy(types = emptySet(), categories = emptySet()) }

    private fun Set<String>.toggle(v: String) = if (v in this) this - v else this + v
}
