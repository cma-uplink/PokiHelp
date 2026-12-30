package app.pokihelp.feature.dex

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.hasSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.LatestWins
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.feature.calc.withSp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import java.io.IOException

/** Everything the detail screen can ask for. Default bodies let previews pass `object : DetailActions {}`. */
interface DetailActions {
    fun onForm(id: String) {}
    fun onShiny(on: Boolean) {}
    fun onTab(tab: DetailTab) {}
    fun onSp(stat: Stat, value: Int) {}
    fun onNature(n: Nature) {}
    /** A whole spread at once ("Style and goals"). */
    fun onSpread(sp: Stats, n: Nature) {}
    fun onMoveTypes(types: Set<String>) {}
    fun onMoveCategory(category: String) {}
    fun onMoveKind(kind: MoveKind) {}
    fun onCommonOnly() {}
    /** Every move filter off; the search text stays. */
    fun onClearMoveFilters() {}
    fun onMoveQuery(query: String) {}
    fun onMoveSort(sort: MoveSort) {}
    fun onFavorite() {}
    /** A Matchups meta row's sheet opened for [otherId]: the page may ask for live sets. */
    fun onMatchupOpen(otherId: String) {}
}

/** The tab a stored name stands for; null for none or a name from another version. */
fun detailTabOf(name: String?): DetailTab? = DetailTab.entries.firstOrNull { it.name == name }

class DetailViewModel(
    private val data: GameData,
    speciesId: String,
    meta: Flow<DetailMeta>,
    favorites: Flow<Set<String>>,
    private val setFavorite: suspend (String, Boolean) -> Boolean,
    addRecent: suspend (String) -> Unit = {},
    /** A tab the navigation asked for (Meta's "open on Usage"): it wins for this open and is not remembered. */
    initialTab: DetailTab? = null,
    loadGraceMs: Long = 3_000L,
    /** MetaRepository.liveDetails: fills a species' live sets (BattleDataSource's day cache and request limits apply). */
    private val liveDetails: (suspend (doubles: Boolean, ids: Collection<String>) -> Unit)? = null,
    /** The Dex rows the user keeps shiny; each row (a Mega too) has its own mark. */
    shinySpecies: Flow<Set<String>> = flowOf(emptySet()),
    private val setShiny: suspend (String, Boolean) -> Unit = { _, _ -> },
    /** The open tab is kept here too, so it comes back after Android ends the app in the background. Null keeps nothing (previews). */
    private val saved: SavedStateHandle? = null,
    /** The last tab the user picked, if this run has read it yet (Preferences.detailTabNow): opens on it without waiting. */
    rememberedTab: DetailTab? = null,
    /** The last tab the user picked, as stored; read once when [rememberedTab] wasn't known yet. */
    lastTab: Flow<DetailTab?> = flowOf(null),
    private val saveLastTab: suspend (DetailTab) -> Unit = {},
    /** Where the page is worked out after an edit; tests pass Dispatchers.Unconfined so it happens in the call. */
    work: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel(), DetailActions {
    // "Open in calc" works only for species the calc's own attacker picker accepts. Worked out once per game data, not per open.
    private val calcAttackers = Rosters.of(data).attackerIds
    private var favoriteIds: Set<String> = emptySet()
    private var shinyIds: Set<String> = emptySet()
    private var detailMeta = DetailMeta()
    private var metaRead = false
    private var settled = false // after a short grace a missing usage file is a real "no data", not a cold start
    private val askedLive = HashSet<Pair<Boolean, String>>() // once per species and format while the page lives, failed or not
    // The usage view walks the movers and every tournament slot: worked out once per meta files and species, not per edit.
    // Volatile: builds run on [work], and a cancelled one may still be finishing while the next starts.
    @Volatile private var usageCache: Triple<DetailMeta, String, UsageView?>? = null
    private fun usageFor(meta: DetailMeta, species: Species): UsageView? =
        usageCache?.takeIf { it.first === meta && it.second == species.id }?.third
            ?: usageView(meta, species, data).also { usageCache = Triple(meta, species.id, it) }
    private val builds = LatestWins<DetailUiState>(viewModelScope, work)
    // Restored (after Android ended the app) first, then a requested tab, then the one the user last picked.
    private val restoredTab = detailTabOf(saved?.get<String>(TAB_KEY))
    private val openTab = restoredTab ?: initialTab ?: rememberedTab
    private var tabPicked = false // the user changed tab on this page: a late read of the remembered one must not move it
    private val _state = MutableStateFlow(build(DetailInputs(speciesId, tab = openTab ?: DetailTab.STATS)))
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        saved?.set(TAB_KEY, _state.value.inputs.tab.name) // so the page comes back on the tab it shows, whatever chose it
        favorites.onEach { ids -> favoriteIds = ids; edit { it } }.launchIn(viewModelScope)
        shinySpecies.onEach { ids -> shinyIds = ids; edit { it.copy(shiny = it.speciesId in ids) } }.launchIn(viewModelScope)
        // Usage follows the top bar's format and the newest meta files.
        meta.onEach { m -> detailMeta = m; metaRead = true; edit { it } }.launchIn(viewModelScope)
        viewModelScope.launch { delay(loadGraceMs); settled = true; edit { it } }
        // Home's Recent row. Once per opened id (the view model is keyed by it); a failed write only loses the shortcut.
        viewModelScope.launch { try { addRecent(speciesId) } catch (e: IOException) { } }
        // The first page of a run may open before the remembered tab is read: it moves there once read, unless the user moved first.
        if (openTab == null) viewModelScope.launch {
            val last = try { lastTab.first() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (last != null && !tabPicked) edit { it.copy(tab = last) }
        }
    }

    private fun build(inputs: DetailInputs) = build(inputs, detailMeta, favoriteIds, usageLoading())
    // Only values passed in: this runs on [work], while the fields above change on the main thread.
    private fun build(inputs: DetailInputs, meta: DetailMeta, favorites: Set<String>, loading: Boolean) =
        buildDetail(inputs, data, meta, favorites, calcAttackers) { usageFor(meta, it) }.copy(usageLoading = loading)
    private fun usageLoading() = !metaRead || (detailMeta.usage == null && !settled)

    /**
     * The new inputs show at once (the slider thumb, the chip, the tab); the page behind them is worked out on [work], and a newer
     * edit replaces one still working (spec item 8).
     */
    private fun edit(change: (DetailInputs) -> DetailInputs) {
        val next = change(_state.value.inputs)
        if (next.tab != _state.value.inputs.tab) saved?.set(TAB_KEY, next.tab.name)
        _state.update { it.copy(inputs = next) }
        val meta = detailMeta
        val favorites = favoriteIds
        val loading = usageLoading()
        builds.run({ build(next, meta, favorites, loading) }, { _state.value = it })
        askLiveSets()
    }

    /** On the Usage tab over live ranks, asks once for this species' live sets; until they arrive the tab shows Smogon's. */
    private fun askLiveSets() {
        val fetch = liveDetails ?: return
        val inputs = _state.value.inputs
        val meta = detailMeta
        val id = liveSetsWanted(meta, data.speciesById.getValue(inputs.speciesId), inputs.tab) ?: return
        if (!askedLive.add(meta.doubles to id)) return
        viewModelScope.launch {
            try { fetch(meta.doubles, listOf(id)) } catch (e: CancellationException) { throw e } catch (e: Exception) { } // a failure keeps the Smogon sets
        }
    }

    override fun onForm(id: String) {
        if (_state.value.group.any { it.id == id }) edit { it.copy(speciesId = id, shiny = id in shinyIds) }
    }

    /**
     * A meta row's matchup sheet opened: over live ranks, asks once for the live sets of this species and [otherId] when the list
     * has their ranks only, so the sheet uses the same sets the Usage tab would (it shows Smogon's or a typical build meanwhile).
     */
    override fun onMatchupOpen(otherId: String) {
        val fetch = liveDetails ?: return
        val meta = detailMeta
        val f = meta.shown?.takeIf { it.live }?.format ?: return
        val ids = listOf(_state.value.inputs.speciesId, otherId).filter { id ->
            f.pokemon.firstOrNull { it.id == id }?.let { !hasSets(it) } == true && askedLive.add(meta.doubles to id)
        }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try { fetch(meta.doubles, ids) } catch (e: CancellationException) { throw e } catch (e: Exception) { } // a failure keeps the Smogon sets
        }
    }

    override fun onShiny(on: Boolean) {
        val id = _state.value.inputs.speciesId
        edit { it.copy(shiny = on) }
        viewModelScope.launch { try { setShiny(id, on) } catch (e: IOException) { _messages.trySend("Couldn't save that shiny mark. Try again.") } }
    }
    /** A tab the user picks is kept for this page (saved state) and for the next page opened (preferences). */
    override fun onTab(tab: DetailTab) {
        tabPicked = true
        if (tab == _state.value.inputs.tab) return
        edit { it.copy(tab = tab) }
        viewModelScope.launch { try { saveLastTab(tab) } catch (e: IOException) { } } // only the next page's opening tab is lost
    }
    override fun onSp(stat: Stat, value: Int) = edit { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onNature(n: Nature) = edit { it.copy(plus = n.plus, minus = n.minus, picked = n) }

    override fun onSpread(sp: Stats, n: Nature) = edit { it.copy(sp = sp, plus = n.plus, minus = n.minus, picked = n) }

    override fun onMoveTypes(types: Set<String>) = edit { it.copy(moveTypes = types) }
    override fun onMoveCategory(category: String) = edit {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    override fun onMoveKind(kind: MoveKind) = edit { it.copy(kinds = it.kinds.toggled(kind)) }
    override fun onCommonOnly() = edit { it.copy(commonOnly = !it.commonOnly) }
    override fun onClearMoveFilters() = edit { it.copy(moveTypes = emptySet(), categories = emptySet(), kinds = emptySet(), commonOnly = false) }
    override fun onMoveQuery(query: String) = edit { it.copy(moveQuery = query) }
    override fun onMoveSort(sort: MoveSort) = edit { it.copy(moveSort = sort) }

    override fun onFavorite() {
        val s = _state.value
        viewModelScope.launch { if (!setFavorite(s.rootId, !s.favorite)) _messages.trySend("Couldn't save that favorite. Try again.") }
    }

    private companion object {
        const val TAB_KEY = "detail-tab"
    }
}
