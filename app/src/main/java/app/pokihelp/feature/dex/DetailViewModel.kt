package app.pokihelp.feature.dex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.withSp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.pokihelp.core.data.Species
import java.io.IOException

/** Everything the detail screen can ask for. Default bodies let previews pass `object : DetailActions {}`. */
interface DetailActions {
    fun onForm(id: String) {}
    fun onShiny(on: Boolean) {}
    fun onTab(tab: DetailTab) {}
    fun onSpStat(stat: Stat) {}
    fun onSp(value: Int) {}
    fun onNatureMod(mod: Int) {}
    fun onMoveType(type: String?) {}
    fun onMoveCategory(category: String) {}
    fun onMoveKind(kind: MoveKind) {}
    fun onFavorite() {}
}

class DetailViewModel(
    private val data: GameData,
    speciesId: String,
    meta: Flow<DetailMeta>,
    favorites: Flow<Set<String>>,
    private val setFavorite: suspend (String, Boolean) -> Boolean,
    addRecent: suspend (String) -> Unit = {},
    initialTab: DetailTab = DetailTab.STATS,
    loadGraceMs: Long = 3_000L,
    /** MetaRepository.liveDetails: fills a species' live sets (BattleDataSource's day cache and request limits apply). */
    private val liveDetails: (suspend (doubles: Boolean, ids: Collection<String>) -> Unit)? = null,
    /** The Dex rows the user keeps shiny; each row (a Mega too) has its own mark. */
    shinySpecies: Flow<Set<String>> = flowOf(emptySet()),
    private val setShiny: suspend (String, Boolean) -> Unit = { _, _ -> },
) : ViewModel(), DetailActions {
    // "Open in calc" works only for species the calc's own attacker picker accepts.
    private val calcAttackers = attackerRoster(data, calcRoster(data)).mapTo(HashSet()) { it.id }
    private var favoriteIds: Set<String> = emptySet()
    private var shinyIds: Set<String> = emptySet()
    private var detailMeta = DetailMeta()
    private var metaRead = false
    private var settled = false // after a short grace a missing usage file is a real "no data", not a cold start
    private val askedLive = HashSet<Pair<Boolean, String>>() // once per species and format while the page lives, failed or not
    // The usage view walks the movers and every tournament slot: worked out once per meta files and species, not per edit.
    private var usageCache: Triple<DetailMeta, String, UsageView?>? = null
    private fun usageFor(species: Species): UsageView? =
        usageCache?.takeIf { it.first === detailMeta && it.second == species.id }?.third
            ?: usageView(detailMeta, species, data).also { usageCache = Triple(detailMeta, species.id, it) }
    private val _state = MutableStateFlow(build(DetailInputs(speciesId, tab = initialTab)))
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        favorites.onEach { ids -> favoriteIds = ids; edit { it } }.launchIn(viewModelScope)
        shinySpecies.onEach { ids -> shinyIds = ids; edit { it.copy(shiny = it.speciesId in ids) } }.launchIn(viewModelScope)
        // Usage follows the top bar's format and the newest meta files.
        meta.onEach { m -> detailMeta = m; metaRead = true; edit { it } }.launchIn(viewModelScope)
        viewModelScope.launch { delay(loadGraceMs); settled = true; edit { it } }
        // Home's Recent row. Once per opened id (the view model is keyed by it); a failed write only loses the shortcut.
        viewModelScope.launch { try { addRecent(speciesId) } catch (e: IOException) { } }
    }

    private fun build(inputs: DetailInputs) = buildDetail(inputs, data, detailMeta, favoriteIds, calcAttackers, ::usageFor)
        .copy(usageLoading = !metaRead || (detailMeta.usage == null && !settled))
    private fun edit(change: (DetailInputs) -> DetailInputs) {
        _state.update { build(change(it.inputs)) }
        askLiveSets()
    }

    /** On the Usage tab over live ranks, asks once for this species' live sets; until they arrive the tab shows Smogon's. */
    private fun askLiveSets() {
        val fetch = liveDetails ?: return
        val s = _state.value
        val meta = detailMeta
        val id = liveSetsWanted(meta, s.species, s.inputs.tab) ?: return
        if (!askedLive.add(meta.doubles to id)) return
        viewModelScope.launch {
            try { fetch(meta.doubles, listOf(id)) } catch (e: CancellationException) { throw e } catch (e: Exception) { } // a failure keeps the Smogon sets
        }
    }

    override fun onForm(id: String) {
        if (_state.value.group.any { it.id == id }) edit { it.copy(speciesId = id, shiny = id in shinyIds) }
    }

    override fun onShiny(on: Boolean) {
        val id = _state.value.inputs.speciesId
        edit { it.copy(shiny = on) }
        viewModelScope.launch { try { setShiny(id, on) } catch (e: IOException) { _messages.trySend("Couldn't save that shiny mark. Try again.") } }
    }
    override fun onTab(tab: DetailTab) = edit { it.copy(tab = tab) }
    override fun onSpStat(stat: Stat) = edit { it.copy(spStat = stat) }
    override fun onSp(value: Int) =
        edit { it.copy(sp = withSp(it.sp, it.spStat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onNatureMod(mod: Int) = edit {
        val (plus, minus) = withNatureMod(it.plus, it.minus, it.spStat, mod)
        it.copy(plus = plus, minus = minus)
    }

    override fun onMoveType(type: String?) = edit { it.copy(moveType = type) }
    override fun onMoveCategory(category: String) = edit {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    override fun onMoveKind(kind: MoveKind) = edit { it.copy(kinds = it.kinds.toggled(kind)) }

    override fun onFavorite() {
        val s = _state.value
        viewModelScope.launch { if (!setFavorite(s.rootId, !s.favorite)) _messages.trySend("Couldn't save that favorite. Try again.") }
    }
}
