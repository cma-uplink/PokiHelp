package app.pokihelp.feature.teams

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.brainui.MostUsedPicks
import app.pokihelp.feature.teams.brainui.QUICK_PICKS
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import app.pokihelp.feature.teams.page.judge
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val DEFAULT_BUILD_NOTE = "No usage data for this Pokémon, so it gets a hard-hitting build: a nature and 32 SP for its better " +
    "attacking stat, 32 Speed SP and its four strongest moves."

const val SPEED_NOTE = "The Speeds shown count a Choice Scarf; Trick Room and Tailwind are not counted."

/** The quick team's id; saved team ids are random, so it never clashes. */
const val QUICK_TEAM_ID = "quick"

val COUNTERS_HELP = HelpTopic(
    "Counters",
    listOf(
        "Pick a threat. Its build starts as its most used real set: item, ability, nature, SP and moves. Change any part.",
        "Each of your Pokémon gets a verdict: the threat's best hit on it, its best hit back, and who moves first.",
        "The best hit is the one that gets the KO in the fewest turns. A move that charges first takes two turns each time, unless the weather or an ability like Mega Sol skips that. Focus Punch only counts when the other side can't hit.",
        "Each verdict counts only the weather and terrain these two set, never a teammate's. Priority moves, Speed abilities and the HP left after the first hit count, as on the team page.",
        "Compare 2 items runs every verdict again with a second item, side by side. Tap a Pokémon for the detail and the full calc.",
        "Best counters are tested the same way, each with its most used set. Pokémon you marked Don't suggest for every team stay out.",
        "Each Pokémon in a quick team uses its most used real set.",
        SPEED_NOTE,
    ),
    "Garchomp with Choice Scarf: Weavile survives Earthquake 45.2–53.6% · 2HKO, OHKOs back with Triple Axel, and is slower.",
)

/**
 * What the user chose. [builds]: edited builds by threat id, so switching threats and back keeps the edits (a threat with none uses
 * its prefilled set). [itemBSet]: the user picked item B (null then means "No item"); else item B is the next most used item.
 * [quick]: the quick team's species.
 */
data class CounterChoice(
    val threat: String?, val team: String?, val builds: Map<String, TeamSlot> = emptyMap(),
    val compare: Boolean = false, val itemB: String? = null, val itemBSet: Boolean = false, val quick: List<String> = emptyList(),
)

/** [choice] with [edit] applied to the current threat's build (its edits, else its prefilled set); unchanged with no threat. */
fun editBuild(data: GameData, choice: CounterChoice, format: UsageFormat?, edit: (TeamSlot) -> TeamSlot): CounterChoice {
    val id = choice.threat ?: return choice
    val base = choice.builds[id] ?: prefillBuild(data, id, format)?.first ?: return choice
    return choice.copy(builds = choice.builds + (id to edit(base)))
}

/** The Smogon file's top set, under the threat. */
const val MOST_USED_SET = "Most used set"

data class CounterUiState(
    val threat: Species?,                    // the build's battle form
    val build: TeamSlot?,
    val threatSide: Side?,
    val threatSideB: Side?,                  // with item B, when comparing
    val threatMoves: Int,                    // supported damaging moves in the build
    val edited: Boolean,                     // the user changed the prefilled build
    val fromUsage: Boolean,                  // the prefilled build is the top real set
    val setNote: String,                     // where the prefilled set comes from: Smogon's most used, or the ladder's choices (a typical nature and SP when guessed)
    val sourceLabel: String?, val sourceText: String?, val sourceUrl: String?,
    val items: List<Pair<Item, Double>>,     // the threat's most used items, with share
    val abilityShares: Map<String, Double>,
    val teams: List<Team>,                   // saved teams, then the quick team
    val team: Team?,
    val rows: List<CounterRow>,
    val rowsB: List<CounterRow?>,            // with item B, paired with [rows]; empty when not comparing
    val compare: Boolean, val itemB: String?,
    val doubles: Boolean,
    val roster: List<Species>,
    val quickCount: Int,
    val rankOnly: Boolean = false,           // live data: items and abilities have an order, no share
    val ranked: List<RankedThreat> = emptyList(), // the format's most used Pokémon, for the threat picker
)

/** One Pokémon of the usage ranking; [share] only for Smogon's numbers, live data has the rank alone. */
data class RankedThreat(val species: Species, val rank: Int, val share: Double?)

/** [format]'s Pokémon that [roster] lists, in rank order. Sample numbers are not real use, so they show no share. */
fun rankedThreats(usage: BestUsage?, roster: List<Species>): List<RankedThreat> {
    val format = usage?.format ?: return emptyList()
    val byId = roster.associateBy { it.id }
    val real = !usage.live && !format.rankOnly && usage.label != app.pokihelp.core.data.meta.SAMPLE_LABEL
    return format.pokemon.sortedBy { it.rank }.mapNotNull { m -> byId[m.id]?.let { RankedThreat(it, m.rank, m.usage.takeIf { real }) } }
}

/** The Pokémon that beat the threat, best first: [rows] point into [slots], the sets they were tested with. */
data class BestCounters(val rows: List<CounterRow>, val slots: List<TeamSlot>)

/** Moves this inaccurate (the one-hit KO moves) decide no "best counter". */
private const val LUCKY_ACCURACY = 30

/** How many of the best counters are worked out and can be shown. */
const val BEST_COUNTERS = 10

/**
 * The Pokémon of [roster] that win against the threat's [build], by the same test as the team's rows ([judged]): each with its most used set,
 * else the default build. [skip]: species kept out of suggestions. One row for each battle form.
 */
fun bestCounters(data: GameData, build: TeamSlot, doubles: Boolean, roster: List<Species>, format: UsageFormat?, skip: Set<String> = emptySet(), checkCancel: () -> Unit = {}): BestCounters? {
    val threat = threatOf(data, build) ?: return null
    val slots = roster.filter { it.id !in skip && it.baseSpecies !in skip }.mapNotNull { prefillBuild(data, it.id, format)?.first }
        .distinctBy { battleSpecies(data, it)?.id }
    fun test(sets: List<TeamSlot>) = judged(data, sets, threat, doubles, countersAgainst(data, sets, threat, doubles, checkCancel), checkCancel)
    // A win by a move that lands three times in ten is no counter (Fissure): such a Pokémon is tested again with its other moves.
    val (lucky, sure) = test(slots).partition { (it.dealt?.move?.accuracy ?: 100) <= LUCKY_ACCURACY }
    val again = lucky.map { r -> slots[r.index].let { s -> s.copy(moves = s.moves.map { m -> m?.takeIf { (data.movesById[it]?.accuracy ?: 100) > LUCKY_ACCURACY } }) } }
    val wins = (sure + test(again).map { it.copy(index = slots.size + it.index) }).filter { it.matchup == Matchup.WINS }
    // The team's own order ([countersAgainst]), on the hits the judge settled on.
    return BestCounters(
        wins.sortedWith(compareBy({ it.dealt?.turns ?: Int.MAX_VALUE }, { -(it.taken?.turns ?: Int.MAX_VALUE) }, { it.taken?.damage?.maxPercent ?: 0.0 })).take(BEST_COUNTERS), slots + again,
    )
}

/**
 * The threat build (the user's, else the top real set, else [defaultBuild]), the chosen team (saved or quick; else the first), the
 * verdict rows, and with [CounterChoice.compare] the same rows with item B.
 */
fun buildCounterState(
    data: GameData, choice: CounterChoice, teams: List<Team>, doubles: Boolean, roster: List<Species>, usage: BestUsage?, checkCancel: () -> Unit = {},
): CounterUiState {
    val format = usage?.format
    val prefill = choice.threat?.let { prefillBuild(data, it, format) }
    val build = choice.threat?.let(choice.builds::get) ?: prefill?.first
    val threat = build?.let { threatOf(data, it) }
    val battle = build?.let { battleSpecies(data, it) }
    // The picked threat's own list first, so a Mega keeps its list when its stone is swapped out.
    val mon = choice.threat?.let { usageMon(format, it) } ?: battle?.let { usageMon(format, it.id) } ?: build?.speciesId?.let { usageMon(format, it) }
    val items = usageItems(mon, data)
    val itemB = if (choice.itemBSet) choice.itemB else items.firstOrNull { it.first.id != build?.item }?.first?.id
    val quick = choice.quick.mapNotNull { prefillBuild(data, it, format)?.first }
    val all = teams + listOfNotNull(Team(QUICK_TEAM_ID, "Quick team", quick).takeIf { quick.isNotEmpty() })
    val team = all.firstOrNull { it.id == choice.team } ?: all.firstOrNull { t -> t.slots.any { it.speciesId != null } } ?: all.firstOrNull() // an empty team answers nothing
    val rows = if (threat != null && team != null) judged(data, team.slots, threat, doubles, countersAgainst(data, team.slots, threat, doubles, checkCancel)) else emptyList()
    val threatB = if (choice.compare && build != null && team != null) threatOf(data, build.copy(item = itemB)) else null
    val rowsB = if (threatB != null && team != null) {
        val byIndex = judged(data, team.slots, threatB, doubles, countersAgainst(data, team.slots, threatB, doubles, checkCancel)).associateBy { it.index }
        rows.map { byIndex[it.index] }
    } else emptyList()
    return CounterUiState(
        threat = battle, build = build, threatSide = threat?.side, threatSideB = threatB?.side, threatMoves = threat?.moves?.size ?: 0,
        edited = choice.threat != null && choice.threat in choice.builds, fromUsage = prefill?.second == true,
        setNote = when {
            usage?.live != true -> MOST_USED_SET
            mon != null && liveSpreadPaired(mon, data) -> LIVE_SET_NOTE
            else -> LIVE_GUESS_NOTE
        },
        sourceLabel = usage?.label?.takeIf { format != null }, sourceText = usage?.let(::bestSourceText), sourceUrl = usage?.url?.takeIf { format != null },
        items = items, abilityShares = mon?.abilities.orEmpty().associate { it.id to it.p },
        teams = all, team = team, rows = rows, rowsB = rowsB, compare = choice.compare, itemB = itemB,
        doubles = doubles, roster = roster, quickCount = quick.size, rankOnly = usage?.live == true || format?.rankOnly == true, ranked = rankedThreats(usage, roster),
    )
}

/**
 * "OHKO", or "7.8% 2HKO · likely KO in 3 uses": [ko] is the first use with any KO chance, [uses] the first with at least 50%
 * (what the verdict counts), so the second part shows only when they differ.
 */
fun koWords(ko: KoResult?, uses: Int?): String {
    if (ko == null) return "No KO in $MAX_HITS uses"
    val likely = when (uses) {
        ko.hits -> null
        null -> "no likely KO in $MAX_HITS uses"
        else -> "likely KO in $uses uses" // uses > ko.hits ≥ 1 here, so always plural
    }
    return listOfNotNull(badgeText(ko), likely).joinToString(" · ")
}

/** " · charges first": the hit's catch, after its numbers. */
private fun catchWords(h: Hit) = h.catch?.let { " · $it" }.orEmpty()

/** The threat's best hit on a member: "Survives Heat Wave 62.1–73.4% · 2HKO", "May fall to ... · 37.5% OHKO", "Falls to ... · OHKO". */
fun takenVerdict(h: Hit?): String {
    if (h == null) return "Takes no damage"
    val hit = "${h.move.name} ${formatRange(h.damage.minPercent, h.damage.maxPercent)}"
    val ko = h.ko
    return when {
        ko?.hits == 1 && ko.chance >= SURE_KO -> "Falls to $hit · OHKO"
        ko?.hits == 1 -> "May fall to $hit · ${koWords(ko, h.uses)}"
        else -> "Survives $hit${holdsOnWords(h.damage)} · ${koWords(ko, h.uses)}"
    } + catchWords(h)
}

/** " with Focus Sash": a hit of 100% or more is survived only because Sturdy or a Sash leaves 1 HP, so the line says which. */
private fun holdsOnWords(d: MoveDamage) = if (!d.holdsOn) "" else if (d.sturdy) " with Sturdy" else " with Focus Sash"

/** A member's best hit back: "OHKOs back with Rock Slide 104.0–123.0%", "2HKOs back with ...", "Hits back with ... · 87.5% OHKO". */
fun dealtVerdict(h: Hit?): String {
    if (h == null) return "No damaging move it can use"
    val hit = "${h.move.name} ${formatRange(h.damage.minPercent, h.damage.maxPercent)}"
    val ko = h.ko
    return (if (ko != null && ko.chance >= SURE_KO) "${if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"}s back with $hit"
    else "Hits back with $hit · ${koWords(ko, h.uses)}") + catchWords(h)
}

/** Neither side has a likely KO in [MAX_HITS] uses (a harmless threat included): shown as a draw, not a loss. */
fun isDraw(r: CounterRow): Boolean = r.matchup == Matchup.LOSES && r.dealt?.uses == null && r.taken?.uses == null // never hides a win

/** "Outspeeds · 152 vs 121 Speed", "Slower · 99 vs 121 Speed", "Speed tie · 121 Speed". */
fun speedLine(r: CounterRow): String = when (r.order) {
    Order.FIRST -> (if (r.speed <= r.threatSpeed) "Moves first with priority" else "Outspeeds") + " · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.LAST -> (if (r.speed >= r.threatSpeed) "Moves after its priority move" else "Slower") + " · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.TIE -> "Speed tie · ${r.speed} Speed"
}

/** "2 HP · 32 Atk · 32 Spe"; "No SP" when empty. */
fun spSummary(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${sp[it]} ${it.short}" }.ifEmpty { "No SP" }

/** "41.2%". */
fun shareText(p: Double): String = String.format(java.util.Locale.ROOT, "%.1f%%", p * 100)

interface CounterActions {
    fun onThreat(id: String) {}
    fun onTeam(id: String) {}
    fun onEdit(edit: (TeamSlot) -> TeamSlot) {} // applied to the latest build, so quick edits never overwrite each other
    fun onPaste(slot: TeamSlot) {}           // a pasted set: the threat becomes its species
    fun onTopSet() {}                        // drop the edits
    fun onCompare(on: Boolean) {}
    fun onItemB(id: String?) {}              // null: "No item"
    fun onQuickAdd(id: String) {}
    fun onQuickClear() {}
    /** Clears the quick team and returns what it held, for Undo (item 31). */
    fun onQuickClearForUndo(): List<String> { onQuickClear(); return emptyList() }
    fun onQuickRestore(ids: List<String>) {}
}

/** Undo of the quick team's "Clear": any added since stay, first, and its Pokémon come back after them, six at most. */
fun restoredQuick(now: List<String>, cleared: List<String>): List<String> = (now + cleared).distinct().take(TEAM_SIZE)

/** shortcut: the quick team lives for the process (it survives leaving Counters, not process death); persist it if users ask. */
private val quickTeam = MutableStateFlow(emptyList<String>())

/** Many damage calcs per change, so the state is built on a background thread; a newer choice replaces an older result. */
@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModel(
    private val data: GameData, teams: Flow<TeamsState>, private val format: Flow<BattleFormat>, usage: Flow<BestUsagePair?>, threat: String?, team: String?,
    /** Asks for the live top list's sets and the picked threat's own, when live ranks are shown (MetaRepository); never in the background. */
    private val loadSets: suspend (doubles: Boolean, threat: String?) -> Unit = { _, _ -> },
    /** "Don't suggest": Pokémon kept out of the best counters. */
    blocks: Flow<Set<Block>> = flowOf(emptySet()),
) : ViewModel(), CounterActions {
    private val roster by lazy { attackerRoster(data, calcRoster(data)) } // first read inside the Default block below, off the main thread
    private val choice = MutableStateFlow(CounterChoice(threat, team))
    @Volatile private var usageFormat: UsageFormat? = null // the format the prefilled build comes from, for [onEdit]
    private data class Inputs(val choice: CounterChoice, val teams: List<Team>, val doubles: Boolean, val usage: BestUsage?)
    private val asked = java.util.concurrent.ConcurrentHashMap.newKeySet<Pair<Boolean, String?>>()
    val state: StateFlow<CounterUiState?> = combine(choice, teams, format.catch { emit(BattleFormat.DOUBLES) }, usage, quickTeam) { c, t, f, u, q ->
        val doubles = f == BattleFormat.DOUBLES
        val best = u?.of(doubles)
        usageFormat = best?.format
        Inputs(c.copy(quick = q), t.teams, doubles, best)
    }
        // ensureActive in the finder: a newer choice (a slider drag) really stops the stale run.
        .mapLatest { i -> withContext(Dispatchers.Default) { buildCounterState(data, i.choice, i.teams, i.doubles, roster, i.usage) { ensureActive() } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class BestKey(val build: TeamSlot, val doubles: Boolean, val format: UsageFormat?, val skip: Set<String>)

    /** The best counters of all Pokémon, worked out after the team's rows are shown; null while a new threat is tested. */
    val best: StateFlow<BestCounters?> = combine(state.filterNotNull(), usage, blocks) { s, u, b ->
        s.build?.let { BestKey(it, s.doubles, u?.of(s.doubles)?.format, b.filter { x -> x.kind == BlockKind.POKEMON && x.teamId == null }.mapTo(HashSet()) { x -> x.id }) }
    }.distinctUntilChanged().transformLatest { k ->
        emit(null)
        if (k != null) emit(withContext(Dispatchers.Default) { bestCounters(data, k.build, k.doubles, roster, k.format, k.skip) { ensureActive() } })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Asks for sets once per format and threat, for as long as the caller runs: the screen calls this from an effect, so a
     * Counter kept on a saved tab stack asks nothing when the format is switched elsewhere, and a wait for live ranks ends when
     * the screen goes. Only the load itself moves to the app's scope (see counterSetLoader). An ask cut off while still
     * waiting is asked again when the screen comes back.
     */
    suspend fun askSets(): Unit = coroutineScope {
        combine(choice.map { it.threat }, format.catch { emit(BattleFormat.DOUBLES) }) { t, f -> (f == BattleFormat.DOUBLES) to t }.distinctUntilChanged().collect { k ->
            if (asked.add(k)) launch {
                try { loadSets(k.first, k.second) } catch (e: CancellationException) { asked.remove(k); throw e } catch (e: Exception) { }
            }
        }
    }

    /** New route arguments on the same screen: the threat and team change, edits and the quick team stay. */
    fun onArgs(threat: String?, team: String?) = choice.update { it.copy(threat = threat ?: it.threat, team = team ?: it.team) }
    override fun onThreat(id: String) = choice.update { it.copy(threat = id) }
    override fun onTeam(id: String) = choice.update { it.copy(team = id) }
    override fun onEdit(edit: (TeamSlot) -> TeamSlot) = choice.update { editBuild(data, it, usageFormat, edit) }
    override fun onPaste(slot: TeamSlot) = choice.update { c ->
        val id = battleSpecies(data, slot)?.id ?: return@update c
        c.copy(threat = id, builds = c.builds + (id to slot))
    }
    override fun onTopSet() = choice.update { c -> c.copy(builds = c.builds - (c.threat ?: return@update c)) }
    override fun onCompare(on: Boolean) = choice.update { it.copy(compare = on) }
    override fun onItemB(id: String?) = choice.update { it.copy(itemB = id, itemBSet = true) }
    override fun onQuickAdd(id: String) {
        quickTeam.update { (it + id).distinct().take(TEAM_SIZE) }
        choice.update { it.copy(team = QUICK_TEAM_ID) }
    }
    override fun onQuickClear() {
        quickTeam.value = emptyList()
        choice.update { it.copy(team = if (it.team == QUICK_TEAM_ID) null else it.team) }
    }
    override fun onQuickClearForUndo(): List<String> = quickTeam.value.also { onQuickClear() }
    // Back on the quick team too, unless another team was picked since the clear.
    override fun onQuickRestore(ids: List<String>) {
        if (ids.isEmpty()) return
        quickTeam.update { restoredQuick(it, ids) }
        choice.update { if (it.team == null) it.copy(team = QUICK_TEAM_ID) else it }
    }
}

/**
 * The counter finder's set loader: waits for live ranks in the caller's (the view model's) scope, then asks for the top list's
 * sets and the threat's own in [appScope], so a half-done load survives leaving but a wait never outlives the screen.
 */
fun counterSetLoader(meta: MetaRepository, appScope: CoroutineScope, data: GameData): suspend (Boolean, String?) -> Unit =
    { d, id -> loadWhenRanked(meta, appScope, data, d, TOP_THREATS, listOfNotNull(id)) }

@Composable
fun CounterScreen(
    data: GameData, threat: String?, team: String?, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {},
    onMessage: (String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: CounterViewModel = viewModel(
        key = "counters-${data.dataVersion}", // not keyed by the route's threat: a new threat keeps the edits (see onArgs)
        factory = viewModelFactory {
            initializer {
                // Live sets when usable (the same list Home's "No answer to" judged), else the Smogon file.
                CounterViewModel(data, container.teams.teams, container.preferences.format, container.meta.bestUsageFlow(data), threat, team, counterSetLoader(container.meta, container.appScope, data), container.blocks.state.map { it.blocks.toSet() })
            }
        },
    )
    LaunchedEffect(vm, threat, team) { vm.onArgs(threat, team) }
    LaunchedEffect(vm) { vm.askSets() } // only while Counter is shown
    val state by vm.state.collectAsStateWithLifecycle()
    val best by vm.best.collectAsStateWithLifecycle()
    val recent by container.preferences.recentThreats.collectAsStateWithLifecycle(emptyList())
    val s = state
    val picked = s?.threat?.id
    LaunchedEffect(picked) { if (picked != null) container.preferences.addRecentThreat(picked) }
    // Item 31: the quick team's "Clear" offers Undo, on a snackbar this screen hosts (the shell's takes text only).
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        if (s == null) SkeletonPage(modifier.padding(screenPadding()))
        else CounterContent(data, s, vm, modifier, onOpenTeams = onOpenTeams, onOpenCalc = onOpenCalc, onMessage = onMessage, best = best, recent = recent, onQuickCleared = { ids ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Quick team cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.onQuickRestore(ids)
            }
        })
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** What stands over the page: the threat picker, its set sheet, the team picker or the quick team's Pokémon picker. */
private enum class CounterOver { THREAT, SET, TEAM, QUICK }

@Composable
fun CounterContent(
    data: GameData, state: CounterUiState, actions: CounterActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false,
    onOpenTeams: () -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {}, onMessage: (String) -> Unit = {},
    onQuickCleared: (List<String>) -> Unit = {}, // after the quick team's "Clear": what it held, for Undo
    best: BestCounters? = null, recent: List<String> = emptyList(),
) {
    var over by rememberSaveable { mutableStateOf(if (pickerOpen) CounterOver.THREAT else null) }
    var itemOpen by rememberSaveable { mutableStateOf<Int?>(null) } // Compare 2 items: which of the two is being picked
    // The matchup sheet's Pokémon, by id so it survives a rotation: a row of the team, or one of the best counters.
    var openRow by rememberSaveable { mutableStateOf<String?>(null) }
    var openBest by rememberSaveable { mutableStateOf<String?>(null) }
    var allBest by rememberSaveable { mutableStateOf(false) }
    val t = state.threat
    val build = state.build
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = 4.dp, bottom = Spacing.lg)) {
        HelpInTopBar(COUNTERS_HELP)
        if (t == null || build == null) {
            // The start: one clear step. Gold "Pick threat" is the screen's one main action.
            EmptyState(
                BittoPose.Thinking, "Pick the Pokémon you worry about", "It gets its most used real set, and you can change any part.",
                action = { PixelButton("Pick threat", { over = CounterOver.THREAT }, Modifier.fillMaxWidth(), spokenText = "Pick a threat") },
            )
            MostUsedPicks(state.ranked.take(QUICK_PICKS).map { it.species }, Modifier.padding(top = Spacing.sm)) { actions.onThreat(it.id) }
        } else {
            ThreatCard(data, t, build, { over = CounterOver.SET }, { over = CounterOver.THREAT })
            LeadRow("Compare 2 items", { actions.onCompare(!state.compare) }, open = state.compare)
            if (state.compare) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SelectRow("First item", itemName(data, build.item), { itemOpen = 0 }, Modifier.weight(1f), labelShown = false)
                SelectRow("Second item", itemName(data, state.itemB), { itemOpen = 1 }, Modifier.weight(1f), labelShown = false)
            } else PixelDivider()
        }
        if (state.teams.isEmpty()) {
            // No mascot here: the start state above already shows the screen's one.
            Column(Modifier.fillMaxWidth().padding(top = Rhythm.block), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("No teams yet", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle, textAlign = TextAlign.Center)
                Text("Build a quick team here to test it now, or make a full team in Teams.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                PixelButton("Quick team", { over = CounterOver.QUICK }, style = if (t == null) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, icon = PixelIcons.plus, spokenText = "Build a quick team")
                PixelButton("New team", onOpenTeams, style = PixelButtonStyle.Secondary, icon = PixelIcons.teams, spokenText = "Create a team")
            }
        } else {
            val team = state.team
            val two = state.compare && t != null && build != null && state.rows.isNotEmpty() // its heads name the team's column instead
            if (!two) SectionLabel("Your team", Modifier.padding(top = Rhythm.block), onToggle = { over = CounterOver.TEAM }, trailing = team?.let { { Text(teamLabel(it.name), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } })
            if (t != null && state.rows.isEmpty()) Text("This team has no Pokémon yet.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
            if (two) {
                val a = itemName(data, build?.item)
                val b = itemName(data, state.itemB)
                TwoItemHead(a, b) { over = CounterOver.TEAM }
                state.rows.forEachIndexed { i, r -> TwoItemRow(r, state.rowsB.getOrNull(i), a, b, divider = i < state.rows.lastIndex) { openRow = rowKey(r) } }
            } else if (t != null) state.rows.forEachIndexed { i, r -> CounterRowView(r, displayName(t), divider = i < state.rows.lastIndex) { openRow = rowKey(r) } }
            if (team?.id == QUICK_TEAM_ID) {
                if (t == null) Text(quickNames(data, team), Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    if (state.quickCount < TEAM_SIZE) TextLink("Add Pokémon", { over = CounterOver.QUICK }, atEnd = false)
                    TextLink("Clear", { actions.onQuickClearForUndo().takeIf { it.isNotEmpty() }?.let(onQuickCleared) }, spoken = "Clear the quick team", atEnd = false)
                }
            }
        }
        // Not while two items are compared: the list tests the first item only.
        if (t != null && !state.compare) BestCountersPart(best, displayName(t), allBest, { allBest = true }) { openBest = it }
        if (t != null && build != null && !state.edited && state.fromUsage && state.sourceLabel != null && state.sourceText != null) {
            Box(Modifier.padding(top = Spacing.sm)) { SourceLine(state.sourceLabel, state.sourceText, state.sourceUrl) }
        }
    }
    when (over) {
        CounterOver.THREAT -> ThreatPicker("Choose the threat", state, recent, { actions.onThreat(it); over = null }) { over = null }
        CounterOver.QUICK -> ThreatPicker("Add Pokémon", state, emptyList(), { actions.onQuickAdd(it); over = null }) { over = null }
        CounterOver.SET -> if (t != null && build != null) ThreatSetSheet(data, state, t, build, actions, onMessage) { over = null }
        CounterOver.TEAM -> TeamPickDialog(state, { actions.onTeam(it); over = null }, if (state.quickCount == 0) ({ over = CounterOver.QUICK }) else null) { over = null }
        null -> {}
    }
    itemOpen?.let { which -> if (build != null) ThreatItemSheet(data, state, build, second = which == 1, { id -> if (which == 1) actions.onItemB(id) else actions.onEdit { it.copy(item = id) }; itemOpen = null }) { itemOpen = null } }
    val pair = openRow?.let { teamPair(state, it) } ?: openBest?.let { bestPair(best, it) }
    if (pair != null && build != null) CounterDetailSheet(data, state, pair, build, onOpenCalc) { openRow = null; openBest = null }
}

/** A team row's name across a rotation: its slot and Pokémon. */
internal fun rowKey(r: CounterRow): String = "${r.index}:${r.species.id}"

/** The team's row with [key] ([rowKey]) as it stands now, with its row for item B while two items are compared. */
internal fun teamPair(state: CounterUiState, key: String): CounterPair? {
    val i = state.rows.indexOfFirst { rowKey(it) == key }
    val row = state.rows.getOrNull(i) ?: return null
    return state.team?.slots?.getOrNull(row.index)?.let { CounterPair(row, state.rowsB.getOrNull(i), it) }
}

internal fun bestPair(best: BestCounters?, speciesId: String): CounterPair? =
    best?.rows?.firstOrNull { it.species.id == speciesId }?.let { CounterPair(it, null, best.slots[it.index]) }

/** What the threat's set line leads with: "Your build" once edited, else where the set came from, else the default build. Never "Most used set" for live data. */
internal fun closedSetLabel(edited: Boolean, fromUsage: Boolean, setNote: String?): String =
    if (edited) "Your build" else if (fromUsage) setNote ?: MOST_USED_SET else "Default build"

/** [ids] most used first, so a 0.1% pick never leads; abilities with no share follow in slot order (sortedBy is stable). */
internal fun abilitiesByUse(ids: List<String>, shares: Map<String, Double>): List<String> = ids.sortedByDescending { shares[it] ?: -1.0 }

/**
 * [rows] judged as the Threats tab does: priority, Speed abilities and the HP left after the first hit, in the field the two bring.
 * The tag, both hits and the Speed line all come from that one judge, so a card never says "Wins" above "Slower" and "Falls to".
 * Wins first.
 */
internal fun judged(data: GameData, slots: List<TeamSlot>, threat: Threat, doubles: Boolean, rows: List<CounterRow>, checkCancel: () -> Unit = {}): List<CounterRow> = rows.map { r ->
    checkCancel()
    val me = threatOf(data, slots[r.index]) ?: return@map r
    val field = broughtField(data, me.side, threat.side, doubles)
    val j = judge(data, me, threat, field)
    val inputs = CalcInputs(me.side, threat.side, field)
    r.copy(
        dealt = j.mine, taken = j.theirs, order = j.bout.order, matchup = j.bout.matchup, field = field,
        speed = sideSpeed(data, inputs, me.side, false), threatSpeed = sideSpeed(data, inputs, threat.side, false),
    )
}.sortedBy { it.matchup.ordinal }
