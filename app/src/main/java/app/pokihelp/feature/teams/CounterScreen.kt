package app.pokihelp.feature.teams

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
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
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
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
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import app.pokihelp.feature.teams.page.judge
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val DEFAULT_BUILD_NOTE = "No usage data for this Pokémon, so it gets a hard-hitting build: a nature and 32 SP for its better " +
    "attacking stat, 32 Speed SP and its four strongest moves."

const val SPEED_NOTE = "Speed counts a Choice Scarf; priority moves, Trick Room and Tailwind are not counted. Tap a Pokémon for the full calc."

/** The quick team's id; saved team ids are random, so it never clashes. */
const val QUICK_TEAM_ID = "quick"

val COUNTERS_HELP = HelpTopic(
    "Counters",
    listOf(
        "Pick a threat. Its build starts as its most used real set: item, ability, nature, SP and moves. Change any part.",
        "Each of your Pokémon gets a verdict: the threat's best hit on it, its best hit back, and who moves first.",
        "The best hit is the one that gets the KO in the fewest turns. A move that charges first takes two turns each time, unless the weather or an ability like Mega Sol skips that. Focus Punch only counts when the other side can't hit.",
        "Each verdict counts only the weather and terrain these two set, never a teammate's. Priority moves, Speed abilities and the HP left after the first hit count, as on the team page.",
        "Compare 2 items runs every verdict again with a second item, side by side. Tap a Pokémon for the full calc.",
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
)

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
    val team = all.firstOrNull { it.id == choice.team } ?: all.firstOrNull()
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
        doubles = doubles, roster = roster, quickCount = quick.size,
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

/** The tone of [takenVerdict]: no damage or survives is good, a chance to fall is a warning, a sure OHKO is bad. */
fun takenTone(h: Hit?): StatusTone {
    val ko = h?.ko
    return when {
        ko == null || ko.hits != 1 -> StatusTone.GOOD
        ko.chance >= SURE_KO -> StatusTone.BAD
        else -> StatusTone.WARN
    }
}

/** The tone of [dealtVerdict]: a sure KO is good, a hit without one is neutral, no damaging move is bad. */
fun dealtTone(h: Hit?): StatusTone = when {
    h == null -> StatusTone.BAD
    h.ko != null && h.ko.chance >= SURE_KO -> StatusTone.GOOD
    else -> StatusTone.NEUTRAL
}

/** Neither side has a likely KO in [MAX_HITS] uses (a harmless threat included): shown as a draw, not a loss. */
fun isDraw(r: CounterRow): Boolean = r.matchup == Matchup.LOSES && r.dealt?.uses == null && r.taken?.uses == null // never hides a win

/** "Outspeeds · 152 vs 121 Speed", "Slower · 99 vs 121 Speed", "Speed tie · 121 Speed". */
fun speedLine(r: CounterRow): String = when (r.order) {
    Order.FIRST -> (if (r.speed <= r.threatSpeed) "Moves first with priority" else "Outspeeds") + " · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.LAST -> (if (r.speed >= r.threatSpeed) "Moves after its priority move" else "Slower") + " · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.TIE -> "Speed tie · ${r.speed} Speed"
}

/** "HP 2 · Atk 32 · Spe 32"; "No SP" when empty. */
fun spSummary(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No SP" }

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

/** Undo of the quick team's "Clear": its Pokémon come back first, any added since stay after them, six at most. */
fun restoredQuick(now: List<String>, cleared: List<String>): List<String> = (cleared + now).distinct().take(TEAM_SIZE)

/** shortcut: the quick team lives for the process (it survives leaving Counters, not process death); persist it if users ask. */
private val quickTeam = MutableStateFlow(emptyList<String>())

/** Many damage calcs per change, so the state is built on a background thread; a newer choice replaces an older result. */
@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModel(
    private val data: GameData, teams: Flow<TeamsState>, private val format: Flow<BattleFormat>, usage: Flow<BestUsagePair?>, threat: String?, team: String?,
    /** Asks for the live top list's sets and the picked threat's own, when live ranks are shown (MetaRepository); never in the background. */
    private val loadSets: suspend (doubles: Boolean, threat: String?) -> Unit = { _, _ -> },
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
                CounterViewModel(data, container.teams.teams, container.preferences.format, container.meta.bestUsageFlow(data), threat, team, counterSetLoader(container.meta, container.appScope, data))
            }
        },
    )
    LaunchedEffect(vm, threat, team) { vm.onArgs(threat, team) }
    LaunchedEffect(vm) { vm.askSets() } // only while Counter is shown
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    // Item 31: the quick team's "Clear" offers Undo, on a snackbar this screen hosts (the shell's takes text only).
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        if (s == null) SkeletonPage(modifier.padding(screenPadding()))
        else CounterContent(data, s, vm, modifier, onOpenTeams = onOpenTeams, onOpenCalc = onOpenCalc, onMessage = onMessage, onQuickCleared = { ids ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar("Quick team cleared", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.onQuickRestore(ids)
            }
        })
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

private enum class CounterSheet { THREAT, ITEM, ITEM_B, NATURE, SP, MOVE, QUICK, SHOWDOWN }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CounterContent(
    data: GameData, state: CounterUiState, actions: CounterActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false,
    onOpenTeams: () -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {}, onMessage: (String) -> Unit = {},
    onQuickCleared: (List<String>) -> Unit = {}, // after the quick team's "Clear": what it held, for Undo
) {
    var openChoice by remember { mutableStateOf<Pair<CalcInputs?, CalcInputs?>?>(null) } // Compare on: open item A's or item B's calc
    var sheet by rememberSaveable { mutableStateOf(if (pickerOpen) CounterSheet.THREAT else null) }
    var moveIndex by rememberSaveable { mutableStateOf(0) }
    var notes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val t = state.threat
    val build = state.build
    fun edit(change: (TeamSlot) -> TeamSlot) { notes = emptyList(); actions.onEdit(change) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        HelpInTopBar(COUNTERS_HELP)
        if (t == null || build == null) {
            // The start: one clear step. Gold "Pick threat" is the screen's one main action.
            EmptyState(
                BittoPose.Thinking, "Pick the Pokémon you worry about", "It gets its most used real set, and you can change any part.",
                action = { PixelButton("Pick threat", { sheet = CounterSheet.THREAT }, Modifier.fillMaxWidth(), spokenText = "Pick a threat") },
            )
        } else PixelCard(contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 4.dp)) {
            var setOpen by rememberSaveable { mutableStateOf(false) } // closed by default: two lines, then the full set
            val guessed = state.setNote == LIVE_GUESS_NOTE && state.fromUsage && !state.edited
            val label = closedSetLabel(state.edited, state.fromUsage, state.setNote)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SpriteSlot(t.spriteId, t.types.first(), Sprites.row, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(breakAfterHyphen(displayName(t)), Modifier.realName(displayName(t)), style = MaterialTheme.pokiType.cardTitle)
                    TypeChipFlow { t.types.forEach { TypeChip(it, size = ChipSize.Full) } }
                }
                PixelButton("Change", { sheet = CounterSheet.THREAT }, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = "Change the threat")
            }
            if (!setOpen) {
                val itemName = build.item?.let { data.itemsById[it]?.name ?: it } ?: "No item"
                val abilityName = build.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability"
                val line = closedSetLine(label, itemName, abilityName, build.nature.displayName)
                val moves = build.moves.filterNotNull().joinToString(", ") { data.movesById[it]?.name ?: it }
                Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .pixelClickable(role = Role.Button, onClickLabel = "Show the set") { setOpen = true }
                            .semantics(mergeDescendants = true) { stateDescription = "Closed" },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                                Text(line, style = MaterialTheme.pokiType.body)
                                if (guessed) GuessTag()
                            }
                            if (moves.isNotEmpty()) Text(moves, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        PixelIcon(PixelIcons.chevronDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                FlowRow(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(1f).widthIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (guessed) GuessTag()
                    }
                    if (state.edited) PixelButton(if (state.fromUsage) "Top set" else "Reset build", { notes = emptyList(); actions.onTopSet() }, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = if (state.fromUsage) "Use top set" else "Reset build")
                    PixelButton("Showdown", { sheet = CounterSheet.SHOWDOWN }, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, spokenText = "Copy or paste a Showdown set")
                    PixelIconButton(PixelIcons.chevronUp, "Hide the set", { setOpen = false })
                }
                BuildSource(state)
                notes.forEach { NoteRow(it) }
                ItemField(build.item, build.item?.let { data.itemsById[it]?.name ?: it } ?: "No item", build.item?.let(megaTypes::get), { sheet = CounterSheet.ITEM })
                if (!state.compare) PixelButton("Compare 2 items", { actions.onCompare(true) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
                else Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    ItemField(state.itemB, state.itemB?.let { data.itemsById[it]?.name ?: it } ?: "No item", state.itemB?.let(megaTypes::get), { sheet = CounterSheet.ITEM_B }, Modifier.weight(1f))
                    PixelIconButton(PixelIcons.cross, "Stop comparing items", { actions.onCompare(false) })
                }
                ThreatAbility(data, state, build) { id -> edit { it.copy(ability = id) } }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (natureAndSpShareRow(maxWidth.value, LocalDensity.current.fontScale)) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        NatureField(build.nature, { sheet = CounterSheet.NATURE }, Modifier.weight(1f))
                        SelectRow("Stat Points", spSummary(build.sp), { sheet = CounterSheet.SP }, Modifier.weight(1f))
                    } else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        NatureField(build.nature, { sheet = CounterSheet.NATURE })
                        SelectRow("Stat Points", spSummary(build.sp), { sheet = CounterSheet.SP })
                    }
                }
                PixelText("Moves", color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoveListHeader()
                build.moves.forEachIndexed { i, id ->
                    val m = id?.let(data.movesById::get)
                    if (m != null) MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { moveIndex = i; sheet = CounterSheet.MOVE })
                    else SelectRow("Move ${i + 1}", "Add a move", { moveIndex = i; sheet = CounterSheet.MOVE }, empty = true)
                }
                if (state.threatMoves == 0) NoteRow("Give it a damaging move to see what it does to your team.")
            }
        }
        // Never inside the card: the source of the most used set sits right under it.
        if (t != null && build != null && !state.edited && state.fromUsage && state.sourceLabel != null && state.sourceText != null) {
            SourceLine(state.sourceLabel, state.sourceText, state.sourceUrl)
        }
        if (state.teams.isEmpty()) {
            // No mascot here: the start state above already shows the screen's one.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("No teams yet", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle, textAlign = TextAlign.Center)
                Text("Build a quick team here to test it now, or make a full team in Teams.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                PixelButton("Quick team", { sheet = CounterSheet.QUICK }, style = if (t == null) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, icon = PixelIcons.plus, spokenText = "Build a quick team")
                PixelButton("New team", onOpenTeams, style = PixelButtonStyle.Secondary, icon = PixelIcons.teams, spokenText = "Create a team")
            }
        } else {
            TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
            if (state.team?.id == QUICK_TEAM_ID) {
                Text("Each Pokémon in the quick team uses its most used real set.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (state.quickCount < TEAM_SIZE) PixelButton("Add Pokémon", { sheet = CounterSheet.QUICK }, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus)
                    PixelButton("Clear", { actions.onQuickClearForUndo().takeIf { it.isNotEmpty() }?.let(onQuickCleared) }, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross, spokenText = "Clear the quick team")
                }
            }
            if (t != null && state.rows.isEmpty()) Text("This team has no Pokémon yet.", style = MaterialTheme.pokiType.body)
            val itemA = build?.item?.let { data.itemsById[it]?.name ?: it } ?: "No item"
            val itemB = state.itemB?.let { data.itemsById[it]?.name ?: it } ?: "No item"
            state.rows.forEachIndexed { i, r ->
                val b = state.rowsB.getOrNull(i)
                val inputs = state.threatSide?.let { calcInputsFor(r, it) }
                val inputsB = if (b != null) state.threatSideB?.let { calcInputsFor(b, it) } else null
                val open: (() -> Unit)? = when {
                    state.compare && (inputs != null || inputsB != null) -> { { openChoice = inputs to inputsB } }
                    inputs != null -> { { onOpenCalc(inputs) } }
                    else -> null
                }
                CounterRowCard(r, b, state.compare, itemA, itemB, open)
            }
            if (state.rows.isNotEmpty()) Text(SPEED_NOTE, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fire = rememberFeedback()
    when (sheet) {
        CounterSheet.THREAT -> SpeciesPickerSheet(state.roster, { notes = emptyList(); actions.onThreat(it); sheet = null }, { sheet = null })
        CounterSheet.QUICK -> SpeciesPickerSheet(state.roster, { actions.onQuickAdd(it); sheet = null }, { sheet = null })
        CounterSheet.ITEM, CounterSheet.ITEM_B -> if (build != null) {
            val b = sheet == CounterSheet.ITEM_B
            val pick: (String?) -> Unit = { id -> if (b) actions.onItemB(id) else edit { it.copy(item = id) }; sheet = null }
            val held = if (b) state.itemB else build.item
            val own = remember(data, build.speciesId) { build.speciesId?.let(data.speciesById::get)?.let { ownStones(data, it) }.orEmpty() }
            ItemSheet(
                remember(data, own, held) { itemsForSlot(data.items.sortedBy { it.name }, megaTypes.keys, own, held) }, held, megaTypes, pick, { sheet = null }, data.notInChampionsItems,
                suggested = { UsageItems(state, megaTypes) { pick(it) } },
            )
        }
        CounterSheet.NATURE -> if (build != null) NatureSheet(build.nature, { n -> edit { it.copy(nature = n) }; sheet = null }, { sheet = null })
        CounterSheet.SP -> if (build != null) SpSheet(data, build.sp, { sp -> edit { it.copy(sp = sp) } }) { sheet = null }
        CounterSheet.MOVE -> if (build != null) {
            val species = build.speciesId?.let(data.speciesById::get)
            if (species != null) MoveSheet(
                remember(species) { learnableMoves(data, species) }, build.moves.getOrNull(moveIndex) != null,
                { id -> val i = moveIndex; edit { b -> b.copy(moves = b.moves.toMutableList().also { it[i] = id }) }; sheet = null }, { sheet = null },
            )
        }
        CounterSheet.SHOWDOWN -> ActionSheet(
            "Showdown set",
            listOfNotNull(
                build?.let {
                    SheetAction("Copy this set", PixelIcons.copy, "As Showdown text") {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Showdown set", formatShowdownSet(it, data))))
                            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) onMessage("Copied") // Android 13+ confirms copies itself
                            else fire(Feedback.Success) // no bar there to carry the blip, so fire it here
                        }
                    }
                },
                SheetAction("Paste a set", PixelIcons.download, "Copy one Showdown set first") {
                    scope.launch {
                        val clip = clipboard.getClipEntry()?.clipData
                        // coerceToText can read a content URI: off the main thread.
                        val text = withContext(Dispatchers.IO) { clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty() }
                        val import = parseShowdownSet(text, data)
                        val slot = import.slot
                        val battle = slot?.let { battleSpecies(data, it) }
                        notes = when {
                            slot == null || battle == null -> import.notes.ifEmpty { listOf("No Pokémon found in the text.") }
                            battle !in state.roster -> listOf("Counters can't use ${displayName(battle)} yet.")
                            else -> { actions.onPaste(slot); import.notes }
                        }
                    }
                },
            ),
        ) { sheet = null }
        null -> {}
    }
    openChoice?.let { (a, b) ->
        val itemA = build?.item?.let { data.itemsById[it]?.name ?: it } ?: "No item"
        val itemB = state.itemB?.let { data.itemsById[it]?.name ?: it } ?: "No item"
        ActionSheet(
            "Open full calc",
            listOfNotNull(
                a?.let { SheetAction("With $itemA", PixelIcons.calc) { onOpenCalc(it) } },
                b?.let { SheetAction("With $itemB", PixelIcons.calc) { onOpenCalc(it) } },
            ),
        ) { openChoice = null }
    }
}

/** Where the build comes from: the user's edits, the top real set (with its source), or the default build. */
@Composable
private fun ColumnScope.BuildSource(state: CounterUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when {
        state.edited -> Text("Your build. The verdicts below use it.", style = MaterialTheme.pokiType.body, color = muted)
        state.fromUsage -> {} // the set note is already the label above
        else -> Text(DEFAULT_BUILD_NOTE, style = MaterialTheme.pokiType.body, color = muted)
    }
}

/** What the set line leads with: "Your build" once edited, else where the set came from, else the default build. Never "Most used set" for live data. */
internal fun closedSetLabel(edited: Boolean, fromUsage: Boolean, setNote: String?): String =
    if (edited) "Your build" else if (fromUsage) setNote ?: MOST_USED_SET else "Default build"

/** "Most used set: Charizardite Y, Drought, Modest". */
internal fun closedSetLine(label: String, item: String, ability: String, nature: String): String = "$label: $item, $ability, $nature"

/** Nature and Stat Points share a row when each gets about 150dp at the current text scale. */
internal fun natureAndSpShareRow(widthDp: Float, fontScale: Float): Boolean = widthDp / fontScale >= 300f

/** [ids] most used first, so a 0.1% pick never leads; abilities with no share follow in slot order (sortedBy is stable). */
internal fun abilitiesByUse(ids: List<String>, shares: Map<String, Double>): List<String> = ids.sortedByDescending { shares[it] ?: -1.0 }

/** The species' own abilities as chips with their usage share, most used first; a Mega's ability is fixed, so it is shown as text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatAbility(data: GameData, state: CounterUiState, build: TeamSlot, onPick: (String) -> Unit) {
    val battle = state.threat ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.heightIn(min = 52.dp), verticalArrangement = Arrangement.Center) { AbilityRow(data, state, build, battle, muted, onPick) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.AbilityRow(data: GameData, state: CounterUiState, build: TeamSlot, battle: Species, muted: androidx.compose.ui.graphics.Color, onPick: (String) -> Unit) {
    PixelText("Ability", style = MaterialTheme.pokiType.body, color = muted) // form label: Inter (F3)
    if (battle.isMega) {
        val a = battle.abilities.slot0
        Text("${data.abilitiesById[a]?.name ?: a} (Mega)", style = MaterialTheme.pokiType.body)
        // The base form's pick is kept for when the stone comes off.
        build.ability?.let { Text("Without the stone: ${data.abilitiesById[it]?.name ?: it}", style = MaterialTheme.pokiType.body, color = muted) }
        return
    }
    val species = build.speciesId?.let(data.speciesById::get) ?: return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        val chips = abilitiesByUse(abilityIds(species), state.abilityShares).map { id ->
            val name = data.abilitiesById[id]?.name ?: id
            id to (state.abilityShares[id]?.let { "$name ${shareText(it)}" } ?: name)
        }
        LabelGroup(chips.map { it.second }) {
            chips.forEach { (id, label) -> PixelFilterChip(label, build.ability == id, { onPick(id) }) }
        }
    }
}

/** The top of the item sheet: the threat's most used items with their share, while the search is empty. */
@Composable
private fun ColumnScope.UsageItems(state: CounterUiState, megaTypes: Map<String, List<String>>, onPick: (String) -> Unit) {
    if (state.items.isEmpty()) return
    SectionLabel(if (state.sourceLabel == app.pokihelp.core.data.meta.SAMPLE_LABEL) "Sample items" else "Top items")
    state.items.forEach { (item, p) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button) { onPick(item.id) }.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemTile(item.id, megaTypes[item.id])
            Text(item.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            Text(shareText(p), style = MaterialTheme.pokiType.numberDense, textAlign = TextAlign.End)
        }
        PixelDivider()
    }
}

/** How long the SP sliders rest before the verdicts are worked out again. */
const val SP_DEBOUNCE_MS = 150L

/**
 * The six SP sliders in a sheet; the total budget is kept by [withSp]. The sliders follow the finger from a local draft; the build
 * gets it after [SP_DEBOUNCE_MS] of rest, and at once when the sheet closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpSheet(data: GameData, sp: Stats, onChange: (Stats) -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(sp) }
    LaunchedEffect(draft) {
        if (draft == sp) return@LaunchedEffect
        delay(SP_DEBOUNCE_MS)
        onChange(draft)
    }
    PixelBottomSheet({ if (draft != sp) onChange(draft); onDismiss() }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Stat Points", style = MaterialTheme.pokiType.title)
                Text("${draft.total} of ${data.rules.maxSpTotal} SP", style = MaterialTheme.pokiType.numberDense)
            }
            Stat.entries.forEach { stat ->
                SpSlider(stat.short, draft[stat], { draft = withSp(draft, stat, it, data.rules.maxSpPerStat, data.rules.maxSpTotal) }, max = data.rules.maxSpPerStat)
            }
        }
    }
}

/** One member's verdict: the threat's hit on it, its hit back, Speed; with Compare, the same for item A and item B side by side. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CounterRowCard(r: CounterRow, b: CounterRow?, compare: Boolean, itemA: String, itemB: String, onOpen: (() -> Unit)?) {
    // The label wins over the card's own unlabelled click action when the semantics merge.
    PixelCard(
        Modifier.semantics(mergeDescendants = true) { if (onOpen != null) onClick(label = "Open full calc") { onOpen(); true } }, onClick = onOpen,
        contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 12.dp), contentGap = 6.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), Sprites.row, contentDescription = null)
            FlowRow(
                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(breakAfterHyphen(displayName(r.species)), Modifier.realName(displayName(r.species)), style = MaterialTheme.pokiType.cardTitle)
                if (!compare) MatchupTag(r)
            }
        }
        if (!compare) { Verdicts(r); return@PixelCard }
        // Side by side when each column gets about 160dp of text at the current font scale; else stacked.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 320.dp * LocalDensity.current.fontScale
            val a: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { ItemColumn(itemA, r) } }
            val bb: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { ItemColumn(itemB, b) } }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { a(Modifier.weight(1f)); bb(Modifier.weight(1f)) }
            else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { a(Modifier); PixelDivider(); bb(Modifier) }
        }
    }
}

@Composable
private fun ColumnScope.ItemColumn(item: String, r: CounterRow?) {
    PixelText("With $item", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    if (r == null) { Text("No result", style = MaterialTheme.pokiType.body); return }
    MatchupTag(r)
    Verdicts(r)
}

/** Each line leads with an icon for its tone; the line's first word says the same. */
@Composable
private fun ColumnScope.Verdicts(r: CounterRow) {
    VerdictLine(takenVerdict(r.taken), takenTone(r.taken), when (takenTone(r.taken)) { StatusTone.GOOD -> PixelIcons.shield; StatusTone.WARN -> PixelIcons.warn; else -> PixelIcons.cross })
    VerdictLine(dealtVerdict(r.dealt), dealtTone(r.dealt), when (dealtTone(r.dealt)) { StatusTone.GOOD -> PixelIcons.check; StatusTone.BAD -> PixelIcons.cross; else -> PixelIcons.minus })
    when (r.order) {
        Order.FIRST -> VerdictLine(speedLine(r), StatusTone.GOOD, PixelIcons.arrowUp)
        Order.LAST -> VerdictLine(speedLine(r), StatusTone.BAD, PixelIcons.arrowDown)
        Order.TIE -> VerdictLine(speedLine(r), StatusTone.WARN, PixelIcons.compare)
    }
}

@Composable
private fun VerdictLine(text: String, tone: StatusTone, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val x = MaterialTheme.pokiColors
    val tint = when (tone) {
        StatusTone.GOOD -> x.success
        StatusTone.WARN -> x.warning
        StatusTone.BAD -> MaterialTheme.colorScheme.error
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        // An 18dp column, 20dp tall, so the glyph sits on the first line.
        Box(Modifier.width(18.dp).height(20.dp), contentAlignment = Alignment.Center) { PixelIcon(icon, null, tint = tint) }
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
}

@Composable
private fun MatchupTag(r: CounterRow) = when {
    isDraw(r) -> StatusBadge("Draw", PixelIcons.minus, StatusTone.NEUTRAL)
    r.matchup == Matchup.WINS -> StatusBadge(r.matchup.label, PixelIcons.check, StatusTone.GOOD)
    r.matchup == Matchup.SPEED_TIE -> StatusBadge(r.matchup.label, PixelIcons.compare, StatusTone.WARN)
    else -> StatusBadge(r.matchup.label, PixelIcons.cross, StatusTone.BAD)
}

/**
 * [rows] judged as the Threats tab does: priority, Speed abilities and the HP left after the first hit, in the field the two bring.
 * The tag, both hits and the Speed line all come from that one judge, so a card never says "Wins" above "Slower" and "Falls to".
 * Wins first.
 */
internal fun judged(data: GameData, slots: List<TeamSlot>, threat: Threat, doubles: Boolean, rows: List<CounterRow>): List<CounterRow> = rows.map { r ->
    val me = threatOf(data, slots[r.index]) ?: return@map r
    val field = broughtField(data, me.side, threat.side, doubles)
    val j = judge(data, me, threat, field)
    val inputs = CalcInputs(me.side, threat.side, field)
    r.copy(
        dealt = j.mine, taken = j.theirs, order = j.bout.order, matchup = j.bout.matchup, field = field,
        speed = sideSpeed(data, inputs, me.side, false), threatSpeed = sideSpeed(data, inputs, threat.side, false),
    )
}.sortedBy { it.matchup.ordinal }
