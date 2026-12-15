package app.pokihelp.feature.teams

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.speed.Order
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
        "Compare 2 items runs every verdict again with a second item, side by side. Tap a Pokémon for the full calc.",
    ),
    "Garchomp with Choice Scarf: Weavile survives Earthquake 45.2–53.6% · 2HKO, OHKOs back with Triple Axel, and is slower.",
)

/** What the user chose. [build] is their edited threat build (null: the prefilled set); [quick] the quick team's species. */
data class CounterChoice(
    val threat: String?, val team: String?, val build: TeamSlot? = null,
    val compare: Boolean = false, val itemB: String? = null, val quick: List<String> = emptyList(),
)

data class CounterUiState(
    val threat: Species?,                    // the build's battle form
    val build: TeamSlot?,
    val threatSide: Side?,
    val threatMoves: Int,                    // supported damaging moves in the build
    val edited: Boolean,                     // the user changed the prefilled build
    val fromUsage: Boolean,                  // the prefilled build is the top real set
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
fun buildCounterState(data: GameData, choice: CounterChoice, teams: List<Team>, doubles: Boolean, roster: List<Species>, usage: UsageFile?): CounterUiState {
    val format = if (doubles) usage?.doubles else usage?.singles
    val prefill = choice.threat?.let { prefillBuild(data, it, format) }
    val build = choice.build ?: prefill?.first
    val threat = build?.let { threatOf(data, it) }
    val battle = build?.let { battleSpecies(data, it) }
    val quick = choice.quick.mapNotNull { prefillBuild(data, it, format)?.first }
    val all = teams + listOfNotNull(Team(QUICK_TEAM_ID, "Quick team", quick).takeIf { quick.isNotEmpty() })
    val team = all.firstOrNull { it.id == choice.team } ?: all.firstOrNull()
    val rows = if (threat != null && team != null) countersAgainst(data, team.slots, threat, doubles) else emptyList()
    val rowsB = if (choice.compare && build != null && team != null) {
        val byIndex = threatOf(data, build.copy(item = choice.itemB))?.let { countersAgainst(data, team.slots, it, doubles) }.orEmpty().associateBy { it.index }
        rows.map { byIndex[it.index] }
    } else emptyList()
    val mon = battle?.let { usageMon(format, it.id) } ?: build?.speciesId?.let { usageMon(format, it) }
    return CounterUiState(
        threat = battle, build = build, threatSide = threat?.side, threatMoves = threat?.moves?.size ?: 0,
        edited = choice.build != null, fromUsage = prefill?.second == true,
        sourceLabel = usage?.label, sourceText = usage?.let { u -> format?.let { usageSourceText(u.label, it) } }, sourceUrl = usage?.sourceUrl,
        items = usageItems(mon, data), abilityShares = mon?.abilities.orEmpty().associate { it.id to it.p },
        teams = all, team = team, rows = rows, rowsB = rowsB, compare = choice.compare, itemB = choice.itemB,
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

/** The threat's best hit on a member: "Survives Heat Wave 62.1–73.4% · 2HKO", "May fall to ... · 37.5% OHKO", "Falls to ... · OHKO". */
fun takenVerdict(h: Hit?): String {
    if (h == null) return "Takes no damage"
    val hit = "${h.move.name} ${formatRange(h.damage.minPercent, h.damage.maxPercent)}"
    val ko = h.ko
    return when {
        ko?.hits == 1 && ko.chance >= 1.0 -> "Falls to $hit · OHKO"
        ko?.hits == 1 -> "May fall to $hit · ${koWords(ko, h.uses)}"
        else -> "Survives $hit · ${koWords(ko, h.uses)}"
    }
}

/** A member's best hit back: "OHKOs back with Rock Slide 104.0–123.0%", "2HKOs back with ...", "Hits back with ... · 87.5% OHKO". */
fun dealtVerdict(h: Hit?): String {
    if (h == null) return "No damaging move it can use"
    val hit = "${h.move.name} ${formatRange(h.damage.minPercent, h.damage.maxPercent)}"
    val ko = h.ko
    return if (ko != null && ko.chance >= 1.0) "${if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"}s back with $hit"
    else "Hits back with $hit · ${koWords(ko, h.uses)}"
}

/** "Outspeeds · 152 vs 121 Speed", "Slower · 99 vs 121 Speed", "Speed tie · 121 Speed". */
fun speedLine(r: CounterRow): String = when (r.order) {
    Order.FIRST -> "Outspeeds · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.LAST -> "Slower · ${r.speed} vs ${r.threatSpeed} Speed"
    Order.TIE -> "Speed tie · ${r.speed} Speed"
}

/** "HP 2 · Atk 32 · Spe 32"; "No SP" when empty. */
fun spSummary(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No SP" }

/** "41.2%". */
fun shareText(p: Double): String = String.format(java.util.Locale.ROOT, "%.1f%%", p * 100)

interface CounterActions {
    fun onThreat(id: String) {}
    fun onTeam(id: String) {}
    fun onBuild(slot: TeamSlot) {}           // an edit of the current build
    fun onPaste(slot: TeamSlot) {}           // a pasted set: the threat becomes its species
    fun onTopSet() {}                        // drop the edits
    fun onCompare(on: Boolean, itemB: String?) {}
    fun onQuickAdd(id: String) {}
    fun onQuickClear() {}
}

/** Many damage calcs per change, so the state is built on a background thread; a newer choice replaces an older result. */
@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModel(
    private val data: GameData, teams: Flow<TeamsState>, format: Flow<BattleFormat>, usage: Flow<UsageFile?>, threat: String?, team: String?,
) : ViewModel(), CounterActions {
    private val roster by lazy { attackerRoster(data, calcRoster(data)) } // first read inside the Default block below, off the main thread
    private val choice = MutableStateFlow(CounterChoice(threat, team))
    private data class Inputs(val choice: CounterChoice, val teams: List<Team>, val doubles: Boolean, val usage: UsageFile?)
    val state: StateFlow<CounterUiState?> = combine(choice, teams, format.catch { emit(BattleFormat.DOUBLES) }, usage) { c, t, f, u -> Inputs(c, t.teams, f == BattleFormat.DOUBLES, u) }
        .mapLatest { i -> withContext(Dispatchers.Default) { buildCounterState(data, i.choice, i.teams, i.doubles, roster, i.usage) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun onThreat(id: String) = choice.update { it.copy(threat = id, build = null, compare = false, itemB = null) }
    override fun onTeam(id: String) = choice.update { it.copy(team = id) }
    override fun onBuild(slot: TeamSlot) = choice.update { it.copy(build = slot) }
    override fun onPaste(slot: TeamSlot) = choice.update { it.copy(threat = battleSpecies(data, slot)?.id ?: it.threat, build = slot, compare = false, itemB = null) }
    override fun onTopSet() = choice.update { it.copy(build = null) }
    override fun onCompare(on: Boolean, itemB: String?) = choice.update { it.copy(compare = on, itemB = itemB) }
    override fun onQuickAdd(id: String) = choice.update { it.copy(quick = (it.quick + id).distinct().take(TEAM_SIZE), team = QUICK_TEAM_ID) }
    override fun onQuickClear() = choice.update { it.copy(quick = emptyList(), team = null) }
}

@Composable
fun CounterScreen(
    data: GameData, threat: String?, team: String?, modifier: Modifier = Modifier, onOpenTeams: () -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: CounterViewModel = viewModel(
        key = "counters-$threat-$team-${data.dataVersion}",
        factory = viewModelFactory { initializer { CounterViewModel(data, container.teams.teams, container.preferences.format, container.meta.usage, threat, team) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonBlock(modifier.fillMaxWidth().padding(screenPadding()).height(240.dp))
    else CounterContent(data, s, vm, modifier, onOpenTeams = onOpenTeams, onOpenCalc = onOpenCalc)
}

private enum class CounterSheet { THREAT, ITEM, ITEM_B, NATURE, SP, MOVE, QUICK, SHOWDOWN }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CounterContent(
    data: GameData, state: CounterUiState, actions: CounterActions, modifier: Modifier = Modifier, pickerOpen: Boolean = false,
    onOpenTeams: () -> Unit = {}, onOpenCalc: (CalcInputs) -> Unit = {},
) {
    var sheet by rememberSaveable { mutableStateOf(if (pickerOpen) CounterSheet.THREAT else null) }
    var moveIndex by rememberSaveable { mutableStateOf(0) }
    var notes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val t = state.threat
    val build = state.build
    fun edit(slot: TeamSlot) { notes = emptyList(); actions.onBuild(slot) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SectionCard("Threat", icon = VoxelIcons.shield, trailing = { HelpButton(COUNTERS_HELP) }) {
            if (t == null || build == null) {
                Text("Pick the Pokémon you worry about. It gets its most used real set, and you can change any part.", style = MaterialTheme.pokiType.body)
                PixelButton("Pick a threat", { sheet = CounterSheet.THREAT }, Modifier.fillMaxWidth())
                return@SectionCard
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SpriteSlot(t.spriteId, t.types.first(), 48.dp, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(breakAfterHyphen(t.name), Modifier.realName(t.name), style = MaterialTheme.pokiType.cardTitle)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { t.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
                }
                PixelButton("Change", { sheet = CounterSheet.THREAT }, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = "Change the threat")
            }
            BuildSource(state)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (state.edited) PixelButton(if (state.fromUsage) "Use top set" else "Reset build", { notes = emptyList(); actions.onTopSet() }, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh)
                PixelButton("Showdown", { sheet = CounterSheet.SHOWDOWN }, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, spokenText = "Copy or paste a Showdown set")
            }
            notes.forEach { NoteRow(it) }
            ItemField(build.item, build.item?.let { data.itemsById[it]?.name ?: it } ?: "No item", build.item?.let(megaTypes::get), { sheet = CounterSheet.ITEM })
            PixelFilterChip("Compare 2 items", state.compare, {
                actions.onCompare(!state.compare, state.itemB ?: state.items.firstOrNull { it.first.id != build.item }?.first?.id)
            })
            if (state.compare) {
                ItemField(state.itemB, state.itemB?.let { data.itemsById[it]?.name ?: it } ?: "No item", state.itemB?.let(megaTypes::get), { sheet = CounterSheet.ITEM_B })
            }
            ThreatAbility(data, state, build) { edit(build.copy(ability = it)) }
            NatureField(build.nature, { sheet = CounterSheet.NATURE })
            PickerField("Stat Points", spSummary(build.sp), { sheet = CounterSheet.SP })
            PixelText("Moves", color = MaterialTheme.colorScheme.onSurfaceVariant)
            build.moves.forEachIndexed { i, id ->
                val m = id?.let(data.movesById::get)
                if (m != null) MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { moveIndex = i; sheet = CounterSheet.MOVE })
                else PickerField("Move ${i + 1}", "Add a move", { moveIndex = i; sheet = CounterSheet.MOVE })
            }
            if (state.threatMoves == 0) NoteRow("Give it a damaging move to see what it does to your team.")
        }
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Build a quick team here to test it now, or make a full team in Teams.") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelButton("Quick team", { sheet = CounterSheet.QUICK }, icon = PixelIcons.plus, spokenText = "Build a quick team")
                    PixelButton("Create a team", onOpenTeams, style = PixelButtonStyle.Secondary, icon = PixelIcons.teams)
                }
            }
        } else {
            TeamPickerRow(state.teams, state.team?.id, actions::onTeam)
            if (state.team?.id == QUICK_TEAM_ID) {
                Text("Each Pokémon in the quick team uses its most used real set.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (state.quickCount < TEAM_SIZE) PixelButton("Add Pokémon", { sheet = CounterSheet.QUICK }, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus)
                    PixelButton("Clear", actions::onQuickClear, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross, spokenText = "Clear the quick team")
                }
            }
            if (t != null && state.rows.isEmpty()) Text("This team has no Pokémon yet.", style = MaterialTheme.pokiType.body)
            val itemA = build?.item?.let { data.itemsById[it]?.name ?: it } ?: "No item"
            val itemB = state.itemB?.let { data.itemsById[it]?.name ?: it } ?: "No item"
            state.rows.forEachIndexed { i, r ->
                val inputs = state.threatSide?.let { calcInputsFor(r, it, state.doubles) }
                CounterRowCard(r, state.rowsB.getOrNull(i), state.compare, itemA, itemB, inputs?.let { { onOpenCalc(it) } })
            }
            if (state.rows.isNotEmpty()) Text(SPEED_NOTE, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    when (sheet) {
        CounterSheet.THREAT -> SpeciesPickerSheet(state.roster, { notes = emptyList(); actions.onThreat(it); sheet = null }, { sheet = null })
        CounterSheet.QUICK -> SpeciesPickerSheet(state.roster, { actions.onQuickAdd(it); sheet = null }, { sheet = null })
        CounterSheet.ITEM, CounterSheet.ITEM_B -> if (build != null) {
            val b = sheet == CounterSheet.ITEM_B
            val pick: (String?) -> Unit = { id -> if (b) actions.onCompare(true, id) else edit(build.copy(item = id)); sheet = null }
            ItemSheet(
                remember(data) { data.items.sortedBy { it.name } }, if (b) state.itemB else build.item, megaTypes, pick, { sheet = null }, data.notInChampionsItems,
                suggested = { UsageItems(state, megaTypes) { pick(it) } },
            )
        }
        CounterSheet.NATURE -> if (build != null) NatureSheet(build.nature, { edit(build.copy(nature = it)); sheet = null }, { sheet = null })
        CounterSheet.SP -> if (build != null) SpSheet(data, build.sp, { edit(build.copy(sp = it)) }) { sheet = null }
        CounterSheet.MOVE -> if (build != null) {
            val species = build.speciesId?.let(data.speciesById::get)
            if (species != null) MoveSheet(
                remember(species) { learnableMoves(data, species) }, build.moves.getOrNull(moveIndex) != null,
                { id -> edit(build.copy(moves = build.moves.toMutableList().also { it[moveIndex] = id })); sheet = null }, { sheet = null },
            )
        }
        CounterSheet.SHOWDOWN -> ActionSheet(
            "Showdown set",
            listOfNotNull(
                build?.let {
                    SheetAction("Copy this set", PixelIcons.copy, "As Showdown text") {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Showdown set", formatShowdownSet(it, data)))) }
                    }
                },
                SheetAction("Paste a set", PixelIcons.download, "Copy one Showdown set first") {
                    scope.launch {
                        val clip = clipboard.getClipEntry()?.clipData
                        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        val import = parseShowdownSet(text, data)
                        val slot = import.slot
                        val battle = slot?.let { battleSpecies(data, it) }
                        notes = when {
                            slot == null || battle == null -> import.notes.ifEmpty { listOf("No Pokémon found in the text.") }
                            battle !in state.roster -> listOf("Counters can't use ${battle.name} yet.")
                            else -> { actions.onPaste(slot); import.notes }
                        }
                    }
                },
            ),
        ) { sheet = null }
        null -> {}
    }
}

/** Where the build comes from: the user's edits, the top real set (with its source), or the default build. */
@Composable
private fun ColumnScope.BuildSource(state: CounterUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when {
        state.edited -> Text("Your build. The verdicts below use it.", style = MaterialTheme.pokiType.body, color = muted)
        state.fromUsage -> {
            Text("Most used set", style = MaterialTheme.pokiType.body, color = muted)
            if (state.sourceLabel != null && state.sourceText != null) SourceLine(state.sourceLabel, state.sourceText, state.sourceUrl)
        }
        else -> Text(DEFAULT_BUILD_NOTE, style = MaterialTheme.pokiType.body, color = muted)
    }
}

/** The species' own abilities as chips with their usage share; a Mega's ability is fixed, so it is shown as text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatAbility(data: GameData, state: CounterUiState, build: TeamSlot, onPick: (String) -> Unit) {
    val battle = state.threat ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelText("Ability", color = muted)
    if (battle.isMega) {
        val a = battle.abilities.slot0
        Text("${data.abilitiesById[a]?.name ?: a} (Mega)", style = MaterialTheme.pokiType.body)
        return
    }
    val species = build.speciesId?.let(data.speciesById::get) ?: return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        abilityIds(species).forEach { id ->
            val name = data.abilitiesById[id]?.name ?: id
            PixelFilterChip(state.abilityShares[id]?.let { "$name ${shareText(it)}" } ?: name, build.ability == id, { onPick(id) })
        }
    }
}

/** The top of the item sheet: the threat's most used items with their share, while the search is empty. */
@Composable
private fun ColumnScope.UsageItems(state: CounterUiState, megaTypes: Map<String, List<String>>, onPick: (String) -> Unit) {
    if (state.items.isEmpty()) return
    SectionHeader(if (state.sourceLabel == app.pokihelp.core.data.meta.SAMPLE_LABEL) "Most used items (Sample)" else "Most used items")
    state.items.forEach { (item, p) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onPick(item.id) }.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemTile(item.id, megaTypes[item.id])
            Text(item.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            Text(shareText(p), style = MaterialTheme.pokiType.table14, textAlign = TextAlign.End)
        }
        DashedDivider()
    }
}

/** The six SP sliders in a sheet; the total budget is kept by [withSp]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpSheet(data: GameData, sp: Stats, onChange: (Stats) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Stat Points", style = MaterialTheme.pokiType.title)
            Text("${sp.total} of ${data.rules.maxSpTotal} SP", style = MaterialTheme.pokiType.table14)
        }
        Stat.entries.forEach { stat ->
            SpSlider(stat.short, sp[stat], { onChange(withSp(sp, stat, it, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }, max = data.rules.maxSpPerStat)
        }
    }
}

/** One member's verdict: the threat's hit on it, its hit back, Speed; with Compare, the same for item A and item B side by side. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterRowCard(r: CounterRow, b: CounterRow?, compare: Boolean, itemA: String, itemB: String, onOpen: (() -> Unit)?) {
    PixelCard(Modifier.semantics(mergeDescendants = true) {}, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SpriteSlot(r.species.spriteId, r.species.types.first(), 48.dp, contentDescription = null)
            FlowRow(
                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(breakAfterHyphen(r.species.name), Modifier.realName(r.species.name), style = MaterialTheme.pokiType.cardTitle)
                if (!compare) MatchupTag(r.matchup)
            }
        }
        if (!compare) { Verdicts(r); return@PixelCard }
        // Side by side when each column gets about 160dp of text at the current font scale; else stacked.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 320.dp * LocalDensity.current.fontScale
            val a: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { ItemColumn(itemA, r) } }
            val bb: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { ItemColumn(itemB, b) } }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { a(Modifier.weight(1f)); bb(Modifier.weight(1f)) }
            else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { a(Modifier); DashedDivider(); bb(Modifier) }
        }
    }
}

@Composable
private fun ColumnScope.ItemColumn(item: String, r: CounterRow?) {
    PixelText("With $item", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    if (r == null) { Text("No result", style = MaterialTheme.pokiType.body); return }
    MatchupTag(r.matchup)
    Verdicts(r)
}

@Composable
private fun ColumnScope.Verdicts(r: CounterRow) {
    Text(takenVerdict(r.taken), style = MaterialTheme.pokiType.body)
    Text(dealtVerdict(r.dealt), style = MaterialTheme.pokiType.body)
    Text(speedLine(r), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MatchupTag(m: Matchup) = when (m) {
    Matchup.WINS -> StatusTag(m.label, PixelIcons.check, StatusTone.GOOD)
    Matchup.SPEED_TIE -> StatusTag(m.label, PixelIcons.compare, StatusTone.WARN)
    Matchup.LOSES -> StatusTag(m.label, PixelIcons.cross, StatusTone.BAD)
}
