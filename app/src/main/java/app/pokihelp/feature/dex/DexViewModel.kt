package app.pokihelp.feature.dex

import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.feature.teams.page.ItemCategory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.ParsedQuery
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the Dex list is built from besides the filters: the game data, My Pokémon ids, the starred ids and the usage ranks (B6). */
data class DexSources(val data: GameData, val owned: Set<String>, val favourites: Set<String>, val ranks: Map<String, Int> = emptyMap(), val usage: UsageFormat? = null)

/** The parsed query and the rows for [filters], worked out together so they always agree, and the [usage] they are ordered by. */
data class DexResults(val filters: DexFilters, val parsed: ParsedQuery, val rows: DexRows, val usage: DexUsage = DexUsage())

/** The Dex list for [f]: only the Pokémon tab understands query filters. What DexContent used to work out on every keystroke. */
fun dexResults(data: GameData, f: DexFilters, owned: Set<String> = emptySet(), favourites: Set<String> = emptySet(), ranks: Map<String, Int> = emptyMap(), usage: DexUsage = DexUsage()): DexResults {
    val parsed = if (f.tab == DexTab.POKEMON) dexParsed(f, data) else ParsedQuery(f.query, emptyList())
    return DexResults(f, parsed, dexRows(data, f, parsed, owned, favourites, ranks, usage.items), usage)
}

/** One key added or removed: typing, which waits for a pause. A paste, a recent search or a filter chip changes more at once. */
internal fun isTypingStep(old: String, new: String): Boolean {
    val (short, long) = if (old.length < new.length) old to new else new to old
    if (long.length - short.length != 1) return false
    val p = short.commonPrefixWith(long).length
    return long.substring(p + 1) == short.substring(p)
}

/** How long to wait before working out the list: a pause after a key typed, nothing for a tab, sort, filter or data change. */
internal fun dexRowsDelay(old: Pair<DexFilters, DexSources>?, new: Pair<DexFilters, DexSources>, typingMs: Long): Long {
    if (old == null || old.second != new.second) return 0
    val (was, now) = old.first to new.first
    return if (was.copy(query = now.query) == now && isTypingStep(was.query, now.query)) typingMs else 0
}

class DexViewModel(
    /** The search, filters and tab are kept here too, so they come back after Android ends the app in the background. Null keeps nothing. */
    private val handle: SavedStateHandle? = null,
    /** Where the list is worked out; tests pass Dispatchers.Unconfined. */
    private val work: CoroutineDispatcher = Dispatchers.Default,
    private val typingMs: Long = TYPING_DEBOUNCE_MS,
) : ViewModel() {
    private val _filters = MutableStateFlow(restoreFilters(handle?.get<String>(KEY)) ?: DexFilters())
    /** Changes at once, so the search box shows every key. */
    val filters: StateFlow<DexFilters> = _filters.asStateFlow()

    private val sources = MutableStateFlow<DexSources?>(null)
    private val _results = MutableStateFlow<DexResults?>(null)
    /**
     * The query parsed and the rows, worked out off the main thread (spec item 9): after a short pause while typing, at once for a
     * tab, sort or filter change. Null until [setSources] is first called.
     */
    val results: StateFlow<DexResults?> = _results.asStateFlow()
    private var job: Job? = null

    /** The screen hands over what the rows also depend on; the first call starts the work (so a bare view model starts none). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun setSources(data: GameData, owned: Set<String>, favourites: Set<String>, ranks: Map<String, Int> = emptyMap(), usage: UsageFormat? = null) {
        sources.value = DexSources(data, owned, favourites, ranks, usage)
        if (job != null) return
        var last: Pair<DexFilters, DexSources>? = null
        var counted: Pair<UsageFormat?, DexUsage> = null to DexUsage() // a filter change must not count the usage again
        job = viewModelScope.launch {
            combine(_filters, sources.filterNotNull(), ::Pair).mapLatest { key ->
                val wait = dexRowsDelay(last, key, typingMs)
                last = key
                if (wait > 0) delay(wait) // a newer key cancels this one, so only the pause after the last key is worked out
                withContext(work) {
                    val s = key.second
                    if (counted.first !== s.usage) counted = s.usage to dexUsageOf(s.usage)
                    dexResults(s.data, key.first, s.owned, s.favourites, s.ranks, counted.second)
                }
            }.collect { _results.value = it }
        }
    }

    private fun change(f: (DexFilters) -> DexFilters) {
        val next = _filters.updateAndGet(f)
        handle?.set(KEY, saveFilters(next))
    }

    // Each tab searches different things: switching puts the query aside and brings back the one the new tab had.
    fun onTab(t: DexTab) = change {
        if (t == it.tab) return@change it
        val saved = (it.savedQueries - t).let { m -> if (it.query.isBlank()) m - it.tab else m + (it.tab to it.query) }
        it.copy(tab = t, query = it.savedQueries[t].orEmpty(), savedQueries = saved)
    }
    fun onQuery(q: String) = change { it.copy(query = q) }
    /** The filters set in the pop-ups, as [DexFilters.picked]. */
    fun onPicked(tokens: String) = change { it.copy(picked = tokens) }
    /** Home's "Open in Dex": the Pokémon tab with that query, and no type chips left over to narrow it further. */
    fun openSearch(q: String) = change { it.copy(tab = DexTab.POKEMON, query = q, picked = "", pokemonTypes = emptyList(), ownedOnly = false, favouritesOnly = false, savedQueries = it.savedQueries - DexTab.POKEMON) }
    /** B6: a stat or usage order shows that value in the right column too. A new order starts its own way round; the same one keeps its own. */
    fun onSort(s: DexOrder) = change { if (it.sort == s) it else it.copy(sort = s, column = s.column ?: it.column, reversed = false) }
    /** What stands at the end of the rows, whatever the order. */
    fun onColumn(c: DexColumn) = change { it.copy(column = c) }
    /** "Low to high" or "High to low". */
    fun onHighFirst(high: Boolean) = change { it.copy(reversed = high != it.sort.startsHigh) }
    /** The Items tab's chip; the chosen one tapped again shows every item. */
    fun onItemCategory(c: ItemCategory?) = change { it.copy(itemCategory = c.takeIf { new -> new != it.itemCategory }) }
    fun onShowForms() = change { it.copy(showForms = !it.showForms) }
    // Each tab keeps its own type filter, so nothing invisible carries over. The type picker caps Pokémon at two.
    fun onTypes(types: Set<String>) = change {
        if (it.tab == DexTab.POKEMON) it.copy(pokemonTypes = ALL_TYPES.filter(types::contains).take(MAX_POKEMON_TYPES)) else it.copy(moveTypes = types)
    }
    fun onCategory(c: String) = change { it.copy(categories = it.categories.toggle(c)) }
    fun onKind(k: MoveKind) = change { it.copy(kinds = it.kinds.toggled(k)) }
    fun onOwnedOnly() = change { it.copy(ownedOnly = !it.ownedOnly) }
    fun onFavouritesOnly() = change { it.copy(favouritesOnly = !it.favouritesOnly) }
    /** Takes the tab's filters off. A name typed in the search stays; the screen takes the filters typed there out ([withoutFilters]). */
    fun clearFilters() = change {
        if (it.tab == DexTab.POKEMON) it.copy(picked = "", pokemonTypes = emptyList(), ownedOnly = false, favouritesOnly = false)
        else it.copy(moveTypes = emptySet(), categories = emptySet(), kinds = emptySet())
    }

    private fun Set<String>.toggle(v: String) = if (v in this) this - v else this + v

    private companion object {
        const val KEY = "dex-filters"
        const val TYPING_DEBOUNCE_MS = 150L
    }
}

/** [DexFilters] as saved state: enum names as text, so a name from another version is dropped instead of crashing. */
@Serializable
private data class SavedDexFilters(
    val tab: String, val query: String, val sort: String, val pokemonTypes: List<String>, val moveTypes: List<String>,
    val categories: List<String>, val kinds: List<String>, val ownedOnly: Boolean, val favouritesOnly: Boolean,
    val savedQueries: Map<String, String>, val column: String = DexColumn.BST.name, val showForms: Boolean = false,
    val reversed: Boolean = false, val itemCategory: String? = ItemCategory.POPULAR.name, val picked: String = "",
)

internal fun saveFilters(f: DexFilters): String = Json.encodeToString(
    SavedDexFilters.serializer(),
    SavedDexFilters(
        f.tab.name, f.query, f.sort.name, f.pokemonTypes, f.moveTypes.toList(), f.categories.toList(), f.kinds.map { it.name },
        f.ownedOnly, f.favouritesOnly, f.savedQueries.mapKeys { it.key.name }, f.column.name, f.showForms, f.reversed, f.itemCategory?.name, f.picked,
    ),
)

/** Null for nothing saved or text that can't be read: the Dex then starts fresh. */
internal fun restoreFilters(raw: String?): DexFilters? {
    val s = raw?.let { runCatching { Json.decodeFromString(SavedDexFilters.serializer(), it) }.getOrNull() } ?: return null
    fun tab(n: String) = DexTab.entries.firstOrNull { it.name == n }
    return DexFilters(
        tab = tab(s.tab) ?: DexTab.POKEMON, query = s.query, picked = s.picked, sort = DexOrder.entries.firstOrNull { it.name == s.sort } ?: DexOrder.NUMBER,
        column = DexColumn.entries.firstOrNull { it.name == s.column } ?: DexColumn.BST, showForms = s.showForms, reversed = s.reversed,
        itemCategory = ItemCategory.entries.firstOrNull { it.name == s.itemCategory },
        pokemonTypes = s.pokemonTypes.filter { it in ALL_TYPES }.take(MAX_POKEMON_TYPES), moveTypes = s.moveTypes.filter { it in ALL_TYPES }.toSet(),
        categories = s.categories.toSet(), kinds = s.kinds.mapNotNull { n -> MoveKind.entries.firstOrNull { it.name == n } }.toSet(),
        ownedOnly = s.ownedOnly, favouritesOnly = s.favouritesOnly,
        savedQueries = s.savedQueries.mapNotNull { (k, v) -> tab(k)?.let { it to v } }.toMap(),
    )
}
