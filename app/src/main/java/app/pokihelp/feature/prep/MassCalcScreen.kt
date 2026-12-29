package app.pokihelp.feature.prep

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.components.ActionsInTopBar
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.StepButton
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.WIDE_UNIT_MAX
import app.pokihelp.core.designsystem.components.WIDE_ZOOM
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.TeamPick
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.pro.monthText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * P4, route MASS_CALC: one Pokémon against the most used ones, both ways in every row (C14). This part holds the state: who, what it is
 * tested against and the runs; [VsMetaPage] draws it, and [VsMetaLinePage] is its damage line opened wide.
 */
@Composable
fun MassCalcScreen(data: GameData, teamId: String?, slot: Int?, onOpenCalc: (CalcInputs) -> Unit) {
    val container = LocalAppContainer.current
    val start = rememberPrepStart(data, teamId, slot)
    val doubles = rememberDoubles()
    var setup by rememberSaveable(stateSaver = VsMetaSetup.Saver) { mutableStateOf(VsMetaSetup()) }
    var tries by rememberSaveable { mutableIntStateOf(0) }
    // Live sets when the ladder's top foes all have them, else the Smogon file. "Try again" asks once more.
    val rawUsage = key(tries) { rememberBestUsage(data, doubles, maxOf(LIVE_TOP, setup.top), fetch = true) } // null only while the format is being read
    val usage = rawUsage?.takeIf { it.format != null }
    val latestUsage by rememberUpdatedState(usage)
    // The starting set is decided once per format, when live data has arrived or been given up on; it never changes under the
    // person after. A Doubles/Singles switch on the top bar decides it again, so the calc start's moves and line follow the format.
    var settled by remember(doubles, tries) { mutableStateOf(false) }
    var basis by remember(doubles, tries) { mutableStateOf<BestUsage?>(null) }
    LaunchedEffect(doubles, tries, rawUsage != null, rawUsage?.live) {
        if (rawUsage == null || settled) return@LaunchedEffect
        if (rawUsage.live) { basis = usage; settled = true; return@LaunchedEffect }
        delay(SETTLE_MS)
        basis = latestUsage
        if (latestUsage?.live != true) Log.w("VsMeta", "Live Battle Data was not ready after ${SETTLE_MS} ms; starting from " + if (basis == null) "a plain build" else "the Smogon file")
        settled = true
    }
    var take by rememberSaveable { mutableStateOf(false) }
    var onlyName by rememberSaveable { mutableStateOf<String?>(null) } // a Verdict name while a count is tapped
    var open by rememberSaveable { mutableStateOf<String?>(null) } // the foe whose detail is open
    var lineOpen by rememberSaveable { mutableStateOf(false) }
    var unit by rememberSaveable { mutableFloatStateOf(WIDE_UNIT_MAX) }
    var setupOpen by rememberSaveable { mutableStateOf(false) }
    // Who is shown: the picked Pokémon ("t:<team>:<slot>" or "s:<species>"), else where the screen was opened from.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    // A picked Pokémon outside the ladder's top asks for its own live set first, then starts from whatever there is: pickBasis is that moment's data.
    var pickBasis by remember { mutableStateOf<Pair<String, BestUsage?>?>(null) }
    LaunchedEffect(picked, doubles) {
        val key = picked
        val id = key?.takeIf { it.startsWith("s:") }?.drop(2)
        if (key == null || id == null || doubles == null) return@LaunchedEffect
        val flow = container.meta.bestUsageFlow(data, LIVE_TOP).map { it.of(doubles).takeIf { b -> b.format != null } }
        pickBasis = key to awaitPickedUsage(id, flow, { container.meta.loadLiveSetsOf(doubles, listOf(id)) }, SETTLE_MS) { m, e -> Log.w("VsMeta", m, e) }
    }
    val pickedSpecies = picked?.startsWith("s:") == true
    val setUsage = when {
        pickedSpecies -> pickBasis?.takeIf { it.first == picked }?.second
        else -> basis
    }
    val ready = if (pickedSpecies) pickBasis?.first == picked else settled || start?.set?.team != null
    val set = remember(start, picked, setUsage, ready, teams, data) { if (ready) vsMetaSet(data, start, picked, setUsage, teams) else null }
    val mine = set?.slot
    val moves = remember(set, data) { set?.let { slotMoves(data, it.slot) }.orEmpty() }
    var off by rememberSaveable(picked, set?.slot?.speciesId) { mutableStateOf("") }
    val enabled = remember(moves, off) { moves.filter { it !in off.split(',') }.toSet().ifEmpty { moves.toSet() } }
    val options = doubles?.let(setup::options)
    val threats = remember(usage, data, setup.top) { usage?.format?.let { threatSets(it, data, setup.top) }.orEmpty() }
    // The whole run once per move, so the attacks tested only choose among results already worked out.
    val result by produceState<Result<Map<String, List<MassRow>>>?>(null, mine, moves, threats, options, tries) {
        value = null
        if (mine == null || options == null || moves.isEmpty()) return@produceState
        value = safely {
            withContext(Dispatchers.Default) {
                val run = MassCalcs.create()
                moves.associateWith { m -> run.run(data, mine.copy(moves = List(MOVES_PER_SLOT) { if (it == 0) m else null }), threats, options) { ensureActive() } }
            }
        }
    }
    // The threats' other common sets, each run like the rows; they follow the rows, so the list never waits for them.
    val foeSets = remember(threats, data) { threats.associate { th -> th.mon.id to threatFoeSets(data, th) }.filterValues { it.size > 1 } }
    val setRuns by produceState<List<Map<String, List<MassRow>>>?>(null, result, foeSets) {
        value = null
        if (mine == null || options == null || result?.isSuccess != true || foeSets.isEmpty()) return@produceState
        value = safely {
            withContext(Dispatchers.Default) {
                val run = MassCalcs.create()
                (1 until foeSets.values.maxOf { it.size }).map { i ->
                    val others = threats.mapNotNull { th -> foeSets[th.mon.id]?.getOrNull(i)?.let { th.copy(slot = it.slot) } }
                    moves.associateWith { m -> run.run(data, mine.copy(moves = List(MOVES_PER_SLOT) { if (it == 0) m else null }), others, options) { ensureActive() } }
                }
            }
        }.getOrNull()
    }
    val rows = remember(result, setRuns, moves, enabled, usage, set, rawUsage, doubles) {
        when {
            doubles == null || rawUsage == null -> VsMetaRows.Working
            usage == null -> if (settled) VsMetaRows.NoData else VsMetaRows.Working
            set != null && moves.isEmpty() -> VsMetaRows.Note("This set has no damaging moves, so there is nothing to compare.")
            result?.isFailure == true -> VsMetaRows.Failed
            else -> result?.getOrNull()?.let { doneRows(data, it, setRuns, foeSets, moves, enabled) } ?: VsMetaRows.Working
        }
    }
    val foes = threats.size.takeIf { it > 0 } ?: setup.top
    val ui = VsMetaUi(
        set, setup, setupLine(setup, enabled.size, moves.size, foes), rows, take, onlyName?.let { n -> Verdict.entries.firstOrNull { it.name == n } }, open,
        rankOnly = usage?.format?.rankOnly == true, oneMove = enabled.singleOrNull()?.let { data.movesById[it]?.name ?: it }, foes = foes,
    )
    val listState = rememberLazyListState()
    val actions = object : VsMetaActions {
        override fun onChange() { choosing = true }
        override fun onTake(to: Boolean) { take = to }
        override fun onOnly(v: Verdict?) { onlyName = v?.name }
        override fun onSetup() { setupOpen = true }
        override fun onLine() { lineOpen = true }
        override fun onOpen(key: String?) { open = key }
        override fun onRetry() { tries++ }
        // Your attack; the calc's swap shows theirs. A foe your moves can't hit opens its attack instead.
        override fun onCalc(row: MassRow) {
            val m = mine ?: return
            val o = options ?: return
            (massCalcInputs(data, m, row, true, o) ?: massCalcInputs(data, m, row, false, o))?.let(onOpenCalc)
        }
    }
    if (lineOpen && rows is VsMetaRows.Done) {
        BackHandler { lineOpen = false }
        TitleInTopBar("Damage line")
        ActionsInTopBar {
            StepButton(false, "Zoom out", { unit = (unit / WIDE_ZOOM).coerceAtLeast(ZOOM_FLOOR) })
            StepButton(true, "Zoom in", { unit = (unit * WIDE_ZOOM).coerceAtMost(WIDE_UNIT_MAX) }, enabled = unit < WIDE_UNIT_MAX)
            Spacer(Modifier.width(8.dp))
        }
        VsMetaLinePage(data, ui, unit, { unit = it }, actions)
        val row = rows.rows.firstOrNull { vsMetaRowKey(it) == open }
        if (row != null && set != null) VsMetaDetailSheet(data, set, row, rows.verdict(row), rows.setLines[vsMetaRowKey(row)], { open = null }) { open = null; actions.onCalc(row) }
    } else {
        HelpInTopBar(VS_META_HELP)
        VsMetaPage(
            data, ui, actions, listState,
            // Only when the set's source differs from the foes', whose line ends the list.
            under = set?.takeIf { setLineNeeded(it, setUsage, usage) }?.let { s -> { SetSourceLine(data, s, setUsage) } },
            foot = usage?.let { u -> { VsMetaFoot(massThreatsNote(data, u, threats.map { it.mon.id })) { BestSourceLine(u, selectedRegulation = data.regulation) } } },
        )
    }
    if (setupOpen) VsMetaSetupSheet(
        setup, moves.mapNotNull { id -> data.movesById[id]?.let { TestMove(id, it.name, it.type, it.power) } }, enabled, set?.let { skippedMovesLine(data, it.slot) }, { setupOpen = false },
    ) { s, on -> setup = s; off = (moves.toSet() - on).joinToString(","); onlyName = null; setupOpen = false }
    if (choosing) SpeciesPickerSheet(
        remember(data) { attackerRoster(data, calcRoster(data)) }, { id -> picked = "s:$id"; open = null; choosing = false }, { choosing = false },
        fromTeams = remember(teams, data) { teamPicks(data, teams) }, onPickTeam = { picked = it.key; open = null; choosing = false },
    )
}

/** How many of the ladder's top the page asks live sets for, at least. */
private const val LIVE_TOP = 30

/** The zoom's lowest step; the line itself never gets smaller than the page is wide. */
private const val ZOOM_FLOOR = 1f

/** The rows of the enabled [moves], and per foe with several common sets its line and the verdict over all of them. */
internal fun doneRows(
    data: GameData, perMove: Map<String, List<MassRow>>, setRuns: List<Map<String, List<MassRow>>>?, foeSets: Map<String, List<FoeSet>>, moves: List<String>, enabled: Set<String>,
): VsMetaRows {
    val rows = mergeMoveRows(perMove, moves, enabled)
    if (rows.isEmpty()) return VsMetaRows.Note("Nothing to show: this Pokémon or the threats aren't in the current game data.")
    val others = setRuns?.map { run -> mergeMoveRows(run, moves, enabled).associateBy { it.threat.mon.id } }
    val lines = HashMap<String, String>()
    val over = HashMap<String, Verdict>()
    if (others != null) for (r in rows) {
        val sets = foeSets[r.threat.mon.id] ?: continue
        val all = listOf(r) + (1 until sets.size).map { others[it - 1][r.threat.mon.id] }
        rowSetsLine(data, all, sets)?.let { lines[vsMetaRowKey(r)] = it }
        over[vsMetaRowKey(r)] = setsVerdict(all, sets)
    }
    return VsMetaRows.Done(rows, over, lines)
}

/** The end of the list: how the foes' sets were chosen, and their source. */
@Composable
internal fun VsMetaFoot(note: String, source: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ExpandRow("About these sets", open, { open = !open }, "how the sets were chosen")
    if (open) Text(note, Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    source()
}

/** The set's own source line, shown only when [setLineNeeded]: the usage credit (live), "Smogon · Nov 2026", or the plain build's own words. */
@Composable
private fun SetSourceLine(data: GameData, set: PrepSet, usage: BestUsage?) {
    when {
        set.plain -> Text(plainBuildLine(data.speciesById[set.side.speciesId]?.let(::displayName) ?: set.side.speciesId), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        usage?.format == null -> {}
        usage.live -> BestSourceLine(usage)
        else -> Text(smogonSetLine(usage), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Whether the set needs a source line of its own under the threats' line: a plain build always (it says there is no usage data),
 * a set read from usage only when that usage is not the threats' source (a Smogon set under live threats, or the other way), and
 * never a set of the player's own moves (a team slot, or a calc attacker with its own set).
 */
internal fun setLineNeeded(set: PrepSet, setUsage: BestUsage?, usage: BestUsage?): Boolean = when {
    set.plain -> true
    !set.fromUsage -> false
    setUsage?.format == null -> false
    else -> usage?.format == null || setUsage.live != usage.live || setUsage.label != usage.label
}

/** Every saved team member that can attack, as the picker's "From your teams" list. */
private fun teamPicks(data: GameData, teams: List<Team>): List<TeamPick> = teams.flatMap { t ->
    t.slots.indices.mapNotNull { i ->
        val species = t.slots[i].speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        prepSetFromTeam(data, t, i)?.let { TeamPick("t:${t.id}:$i", species, "${t.name.ifBlank { "Untitled team" }}, slot ${i + 1}") }
    }
}

internal const val SETTLE_MS = 4000L

internal fun plainBuildLine(name: String): String = "Plain build (no usage data for $name)"

/** "Smogon · Nov 2026". */
internal fun smogonSetLine(b: BestUsage): String = "${b.label ?: "Smogon"} · ${monthText(b.format?.month.orEmpty())}"

/** The set Vs the meta works on: the [picked] Pokémon, else the one the screen was opened with (the calc's attacker takes its live moves). */
internal fun vsMetaSet(data: GameData, start: PrepStart?, picked: String?, usage: BestUsage?, teams: List<Team>): PrepSet? {
    val parts = picked?.split(':').orEmpty()
    val chosen = when (parts.firstOrNull()) {
        "t" -> parts.getOrNull(2)?.toIntOrNull()?.let { i -> teams.firstOrNull { it.id == parts[1] }?.let { prepSetFromTeam(data, it, i) } }
        "s" -> prepSetFromSpecies(data, parts.drop(1).joinToString(":"), usage)
        else -> null
    }
    return chosen ?: start?.let { if (it.set.team == null) prepSetFromCalc(data, it.calc, usage?.format) else it.set }
}
