package app.pokihelp.feature.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.HitRange
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.formatShowdownSet
import app.pokihelp.feature.teams.parseShowdownSet
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CalcSide { ATTACKER, DEFENDER }

/** The two extra Pokémon a doubles spread move hits: the defender's partner and the attacker's ally. */
enum class Partner { FOE2, ALLY }

/** Everything the calc screen can ask for. Default bodies let previews pass `object : CalcActions {}`. */
interface CalcActions {
    fun onSpecies(side: CalcSide, id: String) {}
    fun onMove(id: String) {}
    fun onBoost(delta: Int) {}
    /** One stage up or down on [stat]; the attacker's own attack stat moves its stepper. */
    fun onStage(side: CalcSide, stat: Stat, delta: Int) {}
    fun onHits(delta: Int) {}
    fun onNature(side: CalcSide, nature: Nature) {}
    fun onSp(side: CalcSide, stat: Stat, value: Int) {}
    fun onItem(side: CalcSide, id: String?) {}
    fun onAbility(side: CalcSide, id: String) {}
    fun onStatus(side: CalcSide, status: Status) {}
    fun onHp(side: CalcSide, percent: Int) {}
    fun onAbilityOn(on: Boolean) {}
    fun onCounter(counter: Counter, value: Int) {}
    fun onHitsSet(hits: Int?) {}
    /** The move's own condition ([moveSwitch]). */
    fun onMoveOn(on: Boolean) {}
    /** Beat Up: one more Pokémon that helps, or the one at [index] taken out. */
    fun onAddHelper(id: String) {}
    fun onRemoveHelper(index: Int) {}
    fun onIntimidate(on: Boolean) {}
    fun onField(field: Field) {}
    fun onTailwind(on: Boolean) {}
    fun onSwap() {}
    fun onClearField() {}
    fun onTrickRoom(on: Boolean) {}
    fun onCompare() {}
    fun onSwapCompare() {}
    fun onCloseCompare() {}
    fun onSave() {}
    fun onLoad(inputs: CalcInputs) {}
    fun onClearHistory() {}
    fun onMetaSet(side: CalcSide) {}
    fun onPasteSet(side: CalcSide, text: String) {}
    /** A saved team member picked under "From your teams" (item 30): [set] as built by calcTeamPicks. */
    fun onTeamSet(side: CalcSide, set: Side) {}
    /** A set "Style and goals" made for [side]. */
    fun onGoalsSet(side: CalcSide, set: Side) {}
    fun onPartner(role: Partner, id: String?) {}
    fun onMessage(text: String) {}
    /** The calc as one shareable line; null in previews. */
    fun shareText(): String? = null
    /** [side] as Showdown text; empty in previews. */
    fun showdownText(side: CalcSide): String = ""

    /** Reverse calc for [inputs]; computed off the main thread. Null in previews. */
    suspend fun reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult? = null
    fun onApplyBuild(side: CalcSide, plan: SpPlan) {}
    /** When the defender of [inputs] moves against its attacker and [second]; null in previews. */
    fun turnOrder(inputs: CalcInputs, second: Side, myTailwind: Boolean): String? = null

    /** Reverse's Other ways for [base], computed off the main thread after the answer. Null in previews. */
    suspend fun otherWays(inputs: CalcInputs, goal: ReverseGoal, hits: Int, base: ReverseResult): OtherWays? = null
    /** Use on an Other ways row: its item, ability or setup stage, then its nature and SP. */
    fun onApplyWay(ways: OtherWays, way: OtherWay) {}

    /** S1 for [inputs] (the defender lives the attacker's move, then hits back with its own); off the main thread. Null in previews. */
    suspend fun liveThenKo(inputs: CalcInputs, myTailwind: Boolean): TradeResult? = null
    /** S2's second foes for [inputs] (live first). Empty in previews. */
    suspend fun secondFoes(inputs: CalcInputs): List<SecondFoe> = emptyList()
    /** The second foe the player chose, with [moveId] or its hardest hit; and the attacks to choose from. Null and empty in previews. */
    suspend fun chosenFoe(inputs: CalcInputs, speciesId: String, moveId: String?): SecondFoe? = null
    fun attacksOf(speciesId: String): List<MoveOption> = emptyList()
    /** S2 for [inputs]' defender against its attacker and [second] together; [intimidate]: my partner's Intimidate. Null in previews. */
    suspend fun twoHits(inputs: CalcInputs, second: Side, intimidate: Boolean): TwoHitResult? = null

    /** The Compare card for [inputs]; computed off the main thread. Null when Compare is off, and in previews. */
    suspend fun compare(inputs: CalcInputs): CompareView? = null

    /** The last answer of [compare], to show while a new one is worked out (back from Reverse or Saved), so nothing jumps. */
    fun lastCompare(inputs: CalcInputs): CompareView? = null

    /** The Damage tab's Other ways for [inputs]; computed off the main thread. Empty in previews. */
    suspend fun damageWays(inputs: CalcInputs): List<DamageWay> = emptyList()
    /** What each attack of the attacker does now, by move id; computed off the main thread. Empty in previews. */
    suspend fun moveDamages(inputs: CalcInputs): Map<String, Pair<Double, Double>> = emptyMap()
    /** An Item swaps row, Use on Other ways or an item step: the change at once, and a message with Undo. */
    fun onSwapItem(id: String?, name: String, side: CalcSide = CalcSide.ATTACKER) {}
    fun onChange(way: DamageWay) {}
    /** The Max damage card for [inputs]; computed off the main thread. Null in previews. */
    suspend fun maxDamage(inputs: CalcInputs): MaxDamageView? = null
    /** Use on a Max damage or Optimize vs meta build: its species (a base form's Mega), nature, SP and item on the attacker. */
    fun onApplyDamageBuild(build: DamageBuild) {}
    /** Optimize vs meta for [inputs] against the top [n]; [progress] gets 0..1. Null without usage data, and in previews. */
    suspend fun vsMeta(inputs: CalcInputs, n: Int, progress: (Float) -> Unit, keepMoves: Boolean = false): VsMetaView? = null
}

private const val SAVE_DEBOUNCE_MS = 500L

/**
 * The one calc, kept in [owner]: the app's (activity's) owner, not a back stack entry's. The Calc tab and a Calc
 * pushed on top of a sub-screen by a handoff (Open in calc) are then the same calc, so the tab, Home's "continue calc" card
 * (last_calc) and the prep tools never disagree, and a handed-off set is still there after Back. [create] runs only the first time;
 * new game data reaches the same calc as a new [feed].
 */
fun calcViewModelIn(owner: ViewModelStoreOwner, feed: CalcFeed, create: () -> CalcViewModel): CalcViewModel =
    ViewModelProvider.create(owner.viewModelStore, viewModelFactory { initializer { create() } })["calc", CalcViewModel::class].also { it.onFeed(feed) }

/** The game data the calc works on, and what is read for that data: its usage and the load of its live sets. */
class CalcFeed(val data: GameData, val usage: Flow<BestUsagePair?> = flowOf(null), val loadSets: suspend (doubles: Boolean) -> Unit = {})

/**
 * Runs [block] once while [open] is true: the screen leaving cancels it, and coming back starts it again, so a view model kept
 * on the back stack never starts work for a screen the user is not on. A failure counts as done: the Smogon numbers stay.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun onceWhileOpen(open: Flow<Boolean>, block: suspend () -> Unit) {
    open.distinctUntilChanged().transformLatest { shown ->
        if (shown) {
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { }
            emit(Unit)
        }
    }.first()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CalcViewModel(
    data: GameData,
    format: Flow<BattleFormat>,
    savedCalc: Flow<String?> = flowOf(null),
    private val saveCalc: suspend (String) -> Unit = {},
    savedCalcs: Flow<String?> = flowOf(null),
    private val updateSavedCalcs: suspend ((String?) -> String?) -> Unit = {},
    calcHistory: Flow<String?> = flowOf(null),
    private val updateCalcHistory: suspend ((String?) -> String?) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** MetaRepository.speedUsageFlow for the top 50: live as soon as the ladder's ranks are shown, else the Smogon file. */
    usage: Flow<BestUsagePair?> = flowOf(null),
    /** MetaRepository.loadLiveSets for the top 50: asked once per format while the calc is open ([onScreen]), never in the background. */
    loadSets: suspend (doubles: Boolean) -> Unit = {},
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** The "Don't suggest" list: Optimize vs meta brings in nothing blocked for every team. */
    private val blocks: Flow<Set<app.pokihelp.core.data.Block>> = flowOf(emptySet()),
) : ViewModel(), CalcActions {
    private val feed = MutableStateFlow(CalcFeed(data, usage, loadSets))
    private val data: GameData get() = feed.value.data
    private var best: BestUsagePair? = null
    private val setsAsked = java.util.concurrent.ConcurrentHashMap.newKeySet<Boolean>()
    private val screenOpen = MutableStateFlow(true) // its screen makes it, so it starts open
    private val openScreens = java.util.concurrent.atomic.AtomicInteger(0) // the Calc tab and a pushed Calc can both be started for a moment
    // Worked out once per game data (Rosters): the attacker list finds a default move for every legal species.
    private val roster get() = Rosters.of(data).calc
    private val attackers get() = Rosters.of(data).attackers
    // Each edit's damage calcs (six or more) run on [work]; a newer edit replaces one still working (spec item 8).
    private val builds = LatestWins<CalcUiState>(viewModelScope, work)
    private val _state = MutableStateFlow<CalcUiState?>(null)

    /** Null until the saved format is read, so a Singles user never sees a Doubles result first. */
    val state: StateFlow<CalcUiState?> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val saved: StateFlow<List<SavedCalcRow>> = savedCalcs.catch { emit(null) }.combine(feed) { raw, f -> savedRows(decodeSavedCalcs(raw), f.data) }.flowOn(work)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history: StateFlow<List<SavedCalcRow>> = calcHistory.catch { emit(null) }.combine(feed) { raw, f -> savedRows(decodeSavedCalcs(raw), f.data, recent = true) }.flowOn(work)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            // Read once, before the first state, so a restored calc never flashes the defaults first.
            val restored = decodeLastCalc(savedCalc.catch { emit(null) }.firstOrNull(), data)
            // Doubles/Singles is app-wide (top bar); it decides spread damage and Reflect's strength. The first value seeds the state.
            format.collect { f ->
                val doubles = f == BattleFormat.DOUBLES
                askSets(doubles)
                val s = _state.value
                if (s == null) {
                    val i = latestInputs ?: restored ?: defaultInputs(data)
                    rebuild(withLegalStatuses(i.copy(field = i.field.copy(doubles = doubles)), data))
                } else {
                    edit { i -> i.copy(field = i.field.copy(doubles = doubles)) }
                }
            }
        }
        // Real usage arrives after the bundled file loads: rebuild, so the meta set and speed line appear.
        // From the inputs last sent to a build, so usage that lands while the first build works (no state yet) is not missed.
        feed.flatMapLatest { f -> f.usage.catch { emit(null) } }.onEach { u -> best = u; latestInputs?.let(::rebuild) }.launchIn(viewModelScope)
        // The opening state (restored or default) is not an edit, so it is skipped; Home then shows "Start a damage calc".
        _state.filterNotNull().map { it.inputs }.distinctUntilChanged().drop(1).debounce(SAVE_DEBOUNCE_MS)
            .onEach { i ->
                try { saveCalc(encodeLastCalc(i)) } catch (e: IOException) { /* only Home's shortcut is lost */ }
                if (i.attacker.moveId == null) return@onEach // nothing is worked out yet, so it is no recent calc
                try {
                    updateCalcHistory { raw -> encodeSavedCalcs(pushHistory(decodeSavedCalcs(raw) ?: SavedCalcList(), SavedCalc(newId(), now(), i))) }
                } catch (e: IOException) { /* history is a convenience; the next settled edit tries again */ }
            }
            .launchIn(viewModelScope)
    }

    /** The live sets of a format, asked once for each data. */
    private fun askSets(doubles: Boolean) {
        val load = feed.value.loadSets
        if (setsAsked.add(doubles)) viewModelScope.launch { onceWhileOpen(screenOpen) { load(doubles) } }
    }

    /**
     * New game data (it updates over the air): the calc goes on with the same inputs, checked against it as a restored calc is, and
     * from the defaults when the data no longer has one of them. The same data version changes nothing.
     */
    fun onFeed(next: CalcFeed) {
        if (next.data.dataVersion == data.dataVersion) return
        feed.value = next
        best = null
        lastCompare = null
        setsAsked.clear()
        val now = latestInputs ?: return // nothing is shown yet: the first state reads the new data
        askSets(now.field.doubles)
        _state.value = null // its species and moves are the old data's
        rebuild(withLegalStatuses(knownInputs(now, data) ?: defaultInputs(data).let { it.copy(field = it.field.copy(doubles = now.field.doubles)) }, data))
    }

    /**
     * A calc screen is shown (true) or left (false): the live-set load waits only while one is shown. Counted, because the Calc tab
     * and a Calc pushed by a handoff share this view model ([calcViewModelIn]) and one can start before the other stops.
     */
    fun onScreen(open: Boolean) {
        val n = if (open) openScreens.incrementAndGet() else openScreens.updateAndGet { (it - 1).coerceAtLeast(0) }
        screenOpen.value = n > 0
    }

    /** Works out the screen for [inputs] (already through withLegalStatuses) on [work]; only the newest request lands. */
    private var latestInputs: CalcInputs? = null // the inputs shown, or about to be: what the next build must start from
    private fun rebuild(inputs: CalcInputs) {
        latestInputs = inputs
        val usage = best // read here, on the main thread, where it changes
        val from = data
        builds.run({ buildState(inputs, from, Rosters.of(from).calc, Rosters.of(from).attackers, usage) }, { _state.value = it })
    }

    /** The new inputs show at once (the slider thumb, the chip); the result card follows when [rebuild] lands. */
    private fun edit(change: (CalcInputs) -> CalcInputs) {
        val s = _state.value ?: return
        val next = withLegalStatuses(change(s.inputs), data)
        _state.value = s.copy(inputs = next)
        rebuild(next)
    }
    private fun editSide(side: CalcSide, change: (Side) -> Side) = edit {
        if (side == CalcSide.ATTACKER) it.copy(attacker = change(it.attacker)) else it.copy(defender = change(it.defender))
    }

    override fun onSpecies(side: CalcSide, id: String) {
        val species = data.speciesById[id] ?: return
        if (side == CalcSide.ATTACKER && species !in attackers) return
        // Its meta set, as the Meta set button fills it: the old build (Life Orb, its SP) would make the result meaningless.
        edit { i ->
            val b = best?.of(i.field.doubles)
            if (side == CalcSide.ATTACKER) i.copy(attacker = newSpeciesSide(data, i.attacker, species, b))
            else i.copy(defender = newSpeciesSide(data, i.defender, species, b))
        }
        edit { withSetter(it, data, side) }
    }

    /** A whole build from Teams; ignored unless the species can attack in the calc. */
    fun onAttackerSide(side: Side) {
        if (data.speciesById[side.speciesId] in attackers) editSide(CalcSide.ATTACKER) { side }
    }

    override fun onTeamSet(side: CalcSide, set: Side) {
        if (side == CalcSide.ATTACKER) return onAttackerSide(set)
        if (data.speciesById[set.speciesId] in roster) editSide(CalcSide.DEFENDER) { set }
    }

    // The checks below read the inputs, not the result card: that may still be the last attacker's while a build works.
    override fun onMove(id: String) {
        val attacker = _state.value?.inputs?.attacker ?: return
        if (moveOptions(data, data.speciesById.getValue(attacker.speciesId)).none { it.move.id == id && it.usable }) return
        editSide(CalcSide.ATTACKER) { withMove(data, it, id) }
    }

    override fun onHits(delta: Int) {
        val range = hitRange() ?: return
        editSide(CalcSide.ATTACKER) { it.copy(hits = ((it.hits ?: range.default) + delta).coerceIn(range.min, range.max)) }
    }

    override fun onBoost(delta: Int) = editSide(CalcSide.ATTACKER) { it.copy(boost = (it.boost + delta).coerceIn(-6, 6)) }
    override fun onStage(side: CalcSide, stat: Stat, delta: Int) = editSide(side) {
        val attacker = side == CalcSide.ATTACKER
        withStage(data, it, stat, stageOf(data, it, stat, attacker) + delta, attacker)
    }
    override fun onNature(side: CalcSide, nature: Nature) = editSide(side) { it.copy(nature = nature) }
    override fun onSp(side: CalcSide, stat: Stat, value: Int) =
        editSide(side) { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    /**
     * Owner, 0.43: its own Mega Stone makes the Pokémon its Mega; any other item, or none, on a Mega makes it the base form again
     * ([withItem]). Another Pokémon's stone, an unknown item or a form the side can't use is ignored. A new form's ability may set
     * the weather or terrain (Mega Charizard Y's Drought), as on a species change.
     */
    override fun onItem(side: CalcSide, id: String?) {
        val inputs = _state.value?.inputs ?: return
        val current = if (side == CalcSide.ATTACKER) inputs.attacker else inputs.defender
        val next = withItem(data, current, id) ?: return
        val form = data.speciesById[next.speciesId] ?: return
        if (if (side == CalcSide.ATTACKER) form !in attackers else form !in roster) return
        editSide(side) { next }
        if (next.speciesId != current.speciesId) edit { withSetter(it, data, side) }
    }

    /** Any ability can be tried; one Champions lacks is flagged on the result card. Picking Intimidate switches it on. */
    override fun onAbility(side: CalcSide, id: String) {
        if (id !in data.abilitiesById) return
        edit { withAbility(it, data, side, id) }
    }
    override fun onMessage(text: String) { _messages.trySend(text) }
    override fun shareText(): String? = _state.value?.takeIf { !it.noMove }?.let { calcShareText(it, data) }
    override fun showdownText(side: CalcSide): String = _state.value?.inputs?.let {
        formatShowdownSet(sideToSlot(data, if (side == CalcSide.ATTACKER) it.attacker else it.defender), data)
    }.orEmpty()

    /** A status the game blocks for this Pokémon (B4) is ignored. */
    override fun onStatus(side: CalcSide, status: Status) = editSide(side) {
        val species = data.speciesById.getValue(it.speciesId)
        if (StatusRules.allowed(status, species.types, abilityOf(it, species))) it.copy(status = status, burned = false) else it
    }

    /** B1: the side's top real-usage set; the message names the source. */
    override fun onMetaSet(side: CalcSide) {
        val i = _state.value?.inputs ?: return
        // Worked out for the side as it is now, as buildState does: the card's own set may still be the last Pokémon's.
        val b = best?.of(i.field.doubles) ?: return
        val set = sourcedMetaSet(data, b, if (side == CalcSide.ATTACKER) i.attacker else i.defender) ?: return
        editSide(side) { set.side }
        edit { withSetter(it, data, side) }
        _messages.trySend("Meta set filled · ${metaSourceText(set.from)}") // names Smogon when its live set isn't held yet
    }

    /** The attacker's 2–5 hit range from its move now (null for other moves), as buildState works it out. */
    private fun hitRange(): HitRange? = _state.value?.inputs?.attacker?.moveId?.let { MULTI_HIT[it] }

    /** One Showdown set into a side; what was dropped is said. An attacker needs a move the calc supports. */
    override fun onPasteSet(side: CalcSide, text: String) {
        val s = _state.value ?: return
        val parsed = parseShowdownSet(text, data)
        val current = if (side == CalcSide.ATTACKER) s.inputs.attacker else s.inputs.defender
        val slot = parsed.slot
        val built = slot?.let { calcSideFromSlot(data, it, current) }
        val next = built?.takeIf { side == CalcSide.DEFENDER || data.speciesById[it.speciesId] in attackers }
        if (next == null) {
            val name = slot?.let { battleSpecies(data, it)?.name }
            _messages.trySend(
                when {
                    slot == null -> parsed.notes.firstOrNull() ?: "Copy a Showdown set first, then tap Paste"
                    built == null -> "$name can't be used in the calc"
                    else -> "$name has no attack the calc can work out, so it can't be the attacker"
                },
            )
            return
        }
        editSide(side) { next }
        edit { withSetter(it, data, side) }
        _messages.trySend((listOf("Pasted ${data.speciesById.getValue(next.speciesId).name}") + parsed.notes).joinToString(" "))
    }

    /** Foe 2 or the ally for a spread move: its top meta set when there is one, else a plain build. Null removes it. */
    override fun onPartner(role: Partner, id: String?) {
        val species = id?.let(data.speciesById::get)
        if (id != null && species !in roster) return
        edit { i ->
            val side = species?.let { sp ->
                val blank = withSpecies(Side(sp.id, Nature.SERIOUS, Stats.ZERO, null, null), sp, data)
                sourcedMetaSet(data, best?.of(i.field.doubles), blank)?.side ?: blank
            }
            if (role == Partner.FOE2) i.copy(foe2 = side) else i.copy(ally = side)
        }
    }
    override fun onHp(side: CalcSide, percent: Int) = editSide(side) { it.copy(hpPercent = percent.coerceIn(1, 100)) }
    override fun onAbilityOn(on: Boolean) = editSide(CalcSide.ATTACKER) { it.copy(abilityOn = on) }
    override fun onCounter(counter: Counter, value: Int) = editSide(CalcSide.ATTACKER) { withCounter(it, counter, value) }
    override fun onMoveOn(on: Boolean) = editSide(CalcSide.ATTACKER) { it.copy(moveOn = on) }
    override fun onAddHelper(id: String) {
        if (data.speciesById[id] !in roster) return
        edit { i -> i.copy(attacker = i.attacker.copy(helpers = (i.attacker.helpers + id).take(maxHelpers(i.field.doubles)))) }
    }
    override fun onRemoveHelper(index: Int) = editSide(CalcSide.ATTACKER) { it.copy(helpers = it.helpers.filterIndexed { i, _ -> i != index }) }

    /** A fixed hit count for a 2–5 hit move, or null for Showdown's odds. */
    override fun onHitsSet(hits: Int?) {
        val range = hitRange() ?: return
        if (hits != null && hits !in range.min..range.max) return
        editSide(CalcSide.ATTACKER) { it.copy(hits = hits) }
    }
    override fun onIntimidate(on: Boolean) = editSide(CalcSide.DEFENDER) { it.copy(intimidate = on) }
    override fun onField(field: Field) = edit { it.copy(field = field.copy(doubles = it.field.doubles)) }
    override fun onTailwind(on: Boolean) = edit { it.copy(tailwind = on) }
    override fun onSwap() = edit { swapSides(it, data) }
    override fun onClearField() = edit(::clearField)
    override fun onTrickRoom(on: Boolean) = edit { it.copy(trickRoom = on) }
    /** The button reads as on while Compare is open, so a tap then closes it. */
    override fun onCompare() = edit(::toggleCompare)
    override fun onSwapCompare() = edit(::swapCompare)
    override fun onCloseCompare() = edit { it.copy(compare = null, compareField = null) }
    override suspend fun compare(inputs: CalcInputs): CompareView? =
        withContext(work) { compareView(data, inputs) { ensureActive() } } // a newer edit cancels this one
            .also { v -> lastCompare = v?.let { inputs to it } }

    @Volatile private var lastCompare: Pair<CalcInputs, CompareView>? = null
    /** Only for the same pinned A: a Compare opened afresh never shows the one before it. */
    override fun lastCompare(inputs: CalcInputs): CompareView? =
        lastCompare?.takeIf { (i, _) -> i.compare == inputs.compare && i.compareField == inputs.compareField }?.second

    override suspend fun reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int): ReverseResult =
        withContext(work) { reverseCalc(data, inputs, goal, hits) { ensureActive() } } // a newer input cancels this search

    override suspend fun liveThenKo(inputs: CalcInputs, myTailwind: Boolean): TradeResult? =
        withContext(work) { liveThenKo(data, inputs, myTailwind) { ensureActive() } }

    override suspend fun secondFoes(inputs: CalcInputs): List<SecondFoe> {
        val usage = best?.of(inputs.field.doubles) // read on the main thread, where it changes
        return withContext(work) { secondFoes(data, inputs, usage?.let { u -> app.pokihelp.core.data.meta.setsWithFallback(u) }).map { secondFoe(data, it) } }
    }

    override suspend fun chosenFoe(inputs: CalcInputs, speciesId: String, moveId: String?): SecondFoe? {
        val usage = best?.of(inputs.field.doubles)
        val species = data.speciesById[speciesId] ?: return null
        return withContext(work) { app.pokihelp.feature.calc.chosenFoe(data, inputs, usage?.let { u -> app.pokihelp.core.data.meta.setsWithFallback(u) }, species, moveId)?.let { secondFoe(data, it) } }
    }

    override fun attacksOf(speciesId: String): List<MoveOption> = data.speciesById[speciesId]?.let { moveOptions(data, it) }.orEmpty()

    override suspend fun twoHits(inputs: CalcInputs, second: Side, intimidate: Boolean): TwoHitResult? =
        withContext(work) {
            twoHitSurvive(data, inputs.defender, inputs.attacker, second, inputs.field.copy(spreadHitsMultiple = true, helpingHand = false), intimidate) { ensureActive() }
        }

    override suspend fun damageWays(inputs: CalcInputs): List<DamageWay> =
        withContext(work) { app.pokihelp.feature.calc.damageWays(data, inputs) { ensureActive() } }
    override suspend fun moveDamages(inputs: CalcInputs): Map<String, Pair<Double, Double>> =
        withContext(work) { app.pokihelp.feature.calc.moveDamages(data, inputs) { ensureActive() } }
    override fun onSwapItem(id: String?, name: String, side: CalcSide) = onItem(side, id)
    override fun onChange(way: DamageWay) = edit { withSingleChange(data, it, way.change) }
    /** Undo of one tap that turned [before] into [after] ([undoChange]). */
    fun undoTo(before: CalcInputs, after: CalcInputs) = edit { now -> undoChange(data, now, before, after).takeIf { withKnownIds(it, data) != null } ?: now }
    override suspend fun maxDamage(inputs: CalcInputs): MaxDamageView? {
        val usage = best?.of(inputs.field.doubles) // read on the main thread, where it changes
        return withContext(work) { maxDamageView(data, inputs, usage) { ensureActive() } } // the card says when it fails
    }

    override suspend fun vsMeta(inputs: CalcInputs, n: Int, progress: (Float) -> Unit, keepMoves: Boolean): VsMetaView? {
        val usage = best?.of(inputs.field.doubles) // read on the main thread, where it changes
        val bans = app.pokihelp.core.domain.brain.Bans.of(blocks.first(), null)
        return withContext(work) { vsMetaView(data, inputs, usage, n, { ensureActive() }, progress, keepMoves, bans) }
    }

    override fun onApplyDamageBuild(build: DamageBuild) {
        val r = data.rules
        val species = data.speciesById[build.speciesId] ?: return
        if (Stat.entries.any { build.sp[it] !in 0..r.maxSpPerStat } || build.sp.total > r.maxSpTotal || build.nature !in app.pokihelp.core.domain.CHAMPIONS_NATURES) return
        editSide(CalcSide.ATTACKER) { s ->
            val now = data.speciesById[s.speciesId] ?: return@editSide s
            // A Mega holds its own stone; a base form may become its own Mega, never another species.
            val ok = build.speciesId == s.speciesId || species.isMega && app.pokihelp.feature.teams.megaTeamForm(data, species) == now.id
            if (!ok) return@editSide s
            val item = if (species.isMega) species.megaItem else build.item?.takeIf { isCalcItem(data, it) }
            val moves = build.moves?.filter { it in data.movesById }?.takeIf { it.isNotEmpty() }
            // S4: a new moveset becomes the set's moves; the calc keeps its move when the set still has it, else the first attack.
            val moveId = moves?.let { m -> s.moveId?.takeIf { it in m } ?: m.firstOrNull { id -> data.movesById[id]?.let { m -> app.pokihelp.core.domain.damage.calcSupports(m) } == true } } ?: s.moveId
            s.copy(
                speciesId = build.speciesId, nature = build.nature, sp = build.sp, item = item, ability = if (build.speciesId != s.speciesId) null else s.ability,
                setMoves = moves ?: s.setMoves, moveId = moveId,
            )
        }
    }

    override fun onApplyBuild(side: CalcSide, plan: SpPlan) {
        val r = data.rules
        if (Stat.entries.any { plan.sp[it] !in 0..r.maxSpPerStat } || plan.sp.total > r.maxSpTotal) return
        editSide(side) { it.copy(nature = plan.nature, sp = plan.sp) }
    }

    override fun turnOrder(inputs: CalcInputs, second: Side, myTailwind: Boolean): String? = app.pokihelp.feature.calc.turnOrder(data, inputs, second, myTailwind)

    override suspend fun otherWays(inputs: CalcInputs, goal: ReverseGoal, hits: Int, base: ReverseResult): OtherWays? =
        withContext(work) { app.pokihelp.feature.calc.otherWays(data, inputs, goal, hits, base) { ensureActive() } } // a newer input cancels this sweep

    override fun onApplyWay(ways: OtherWays, way: OtherWay) {
        val r = data.rules
        if (Stat.entries.any { way.plan.sp[it] !in 0..r.maxSpPerStat } || way.plan.sp.total > r.maxSpTotal) return
        edit { applyWay(data, it, ways, way) }
    }

    /** Read-change-write of the saved list. [change] returns null to write nothing. False on a disk error, an unreadable list or no write. */
    private suspend fun editSaved(change: (SavedCalcList) -> SavedCalcList?): Boolean {
        var wrote = false
        try {
            updateSavedCalcs { raw -> decodeSavedCalcs(raw)?.let(change)?.let { wrote = true; encodeSavedCalcs(it) } }
        } catch (e: IOException) {
            return false
        }
        return wrote
    }

    override fun onSave() {
        val i = _state.value?.inputs?.takeIf { it.attacker.moveId != null } ?: return
        viewModelScope.launch {
            var outcome: SaveOutcome? = null
            val wrote = editSaved { list ->
                val (next, o) = addSaved(list, SavedCalc(newId(), now(), i))
                outcome = o
                next.takeIf { o == SaveOutcome.SAVED }
            }
            _messages.trySend(
                when (outcome) {
                    SaveOutcome.DUPLICATE -> "Already saved"
                    SaveOutcome.FULL -> "Saved calcs are full ($MAX_SAVED_CALCS). Delete one first."
                    SaveOutcome.SAVED -> if (wrote) "Calc saved" else SAVE_CALC_FAILED
                    null -> SAVE_CALC_FAILED
                },
            )
        }
    }

    /** Opens a saved or recent calc; the app's Doubles/Singles setting wins over the stored one. */
    override fun onLoad(inputs: CalcInputs) {
        val ok = knownInputs(inputs, data)
        if (ok == null) {
            _messages.trySend("This calc can't be opened with the current data.")
            return
        }
        edit { cur -> ok.copy(field = ok.field.copy(doubles = cur.field.doubles)) }
    }

    /** Gives a saved calc the player's own [name]; a blank one brings the made title back. */
    fun renameSaved(id: String, name: String) {
        viewModelScope.launch { if (!editSaved { renamed(it, id, name) }) _messages.trySend(SAVE_CALC_FAILED) }
    }

    /** Deletes a saved calc and hands [onDeleted] what Undo needs. */
    fun deleteSaved(id: String, onDeleted: (SavedCalc, Int) -> Unit) {
        viewModelScope.launch {
            var removed: Pair<SavedCalc, Int>? = null
            val wrote = editSaved { list ->
                val at = list.entries.indexOfFirst { it.id == id }
                if (at < 0) null else {
                    removed = list.entries[at] to at
                    list.copy(entries = list.entries.filterIndexed { j, _ -> j != at })
                }
            }
            val r = removed
            if (wrote && r != null) onDeleted(r.first, r.second) else _messages.trySend(DELETE_CALC_FAILED)
        }
    }

    /** Undo of [deleteSaved]; false when it couldn't be saved. Runs, and is reported, where the snackbar lives: that outlives the view model. */
    suspend fun restoreSaved(entry: SavedCalc, index: Int): Boolean =
        editSaved { list -> list.copy(entries = list.entries.toMutableList().apply { add(index.coerceIn(0, size), entry) }) }

    override fun onClearHistory() = clearHistory {}

    /** Empties the recent list and hands [onCleared] what was in it, for Undo (item 31); nothing to hand when it was empty already. */
    fun clearHistory(onCleared: (SavedCalcList) -> Unit) {
        viewModelScope.launch {
            var cleared = SavedCalcList()
            try {
                updateCalcHistory { raw -> cleared = decodeSavedCalcs(raw) ?: SavedCalcList(); encodeSavedCalcs(SavedCalcList()) }
            } catch (e: IOException) { _messages.trySend(SAVE_CALC_FAILED); return@launch }
            if (cleared.entries.isNotEmpty()) onCleared(cleared)
        }
    }

    /** Undo of [clearHistory]; false when it couldn't be saved. Calcs made since stay on top (see [restoreHistory]). */
    suspend fun undoClearHistory(cleared: SavedCalcList): Boolean = try {
        updateCalcHistory { raw -> encodeSavedCalcs(restoreHistory(decodeSavedCalcs(raw) ?: SavedCalcList(), cleared)) }
        true
    } catch (e: IOException) { false }

    /** "Clear all" on the field, returning the calc as it was for Undo (item 31); null when the field was clear already. */
    fun clearFieldForUndo(): CalcInputs? {
        val before = _state.value?.inputs ?: return null
        if (clearField(before) == before) return null
        edit(::clearField)
        return before
    }

    /** Undo of [clearFieldForUndo]: the field, Tailwind and Trick Room come back; the Pokémon picked since stay. */
    fun undoClearField(before: CalcInputs) = edit { restoreField(it, before) }
}
