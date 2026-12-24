package app.pokihelp.feature.prep

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.meta.BestUsage
import android.util.Log
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.rememberUpdatedState
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.pro.monthText
import kotlinx.coroutines.delay
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Team
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.TeamPick
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.speedWord
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.meta.usageValueText
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.speed.Order
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.SpeedOutcome
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.art.PixelIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private val TOPS = listOf(10, 20, 30)

/** P4, route MASS_CALC: one Pokémon against the most used threats, both ways (spec 8.6). Flag: [PREP_READY]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MassCalcScreen(data: GameData, teamId: String?, slot: Int?, onOpenCalc: (CalcInputs) -> Unit) {
    val container = LocalAppContainer.current
    val start = rememberPrepStart(data, teamId, slot)
    val doubles = rememberDoubles()
    // Live sets when the ladder's top 30 (the largest choice) all have them, else the Smogon file.
    val rawUsage = rememberBestUsage(data, doubles, TOPS.last(), fetch = true) // null only while the format is being read
    val usage = rawUsage?.takeIf { it.format != null }
    val latestUsage by rememberUpdatedState(usage)
    // The starting set is decided once per format, when live data has arrived or been given up on; it never changes under the
    // person after. A Doubles/Singles switch on the top bar decides it again, so the calc start's moves and line follow the format.
    var settled by remember(doubles) { mutableStateOf(false) }
    var basis by remember(doubles) { mutableStateOf<BestUsage?>(null) }
    LaunchedEffect(doubles, rawUsage != null, rawUsage?.live) {
        if (rawUsage == null || settled) return@LaunchedEffect
        if (rawUsage.live) { basis = usage; settled = true; return@LaunchedEffect }
        delay(SETTLE_MS)
        basis = latestUsage
        if (latestUsage?.live != true) Log.w("VsMeta", "Live Battle Data was not ready after ${SETTLE_MS} ms; starting from " + if (basis == null) "a plain build" else "the Smogon file")
        settled = true
    }
    var top by rememberSaveable { mutableIntStateOf(0) }
    var theirs by rememberSaveable { mutableStateOf(false) }
    var spreads by rememberSaveable { mutableIntStateOf(1) }
    var intimidate by rememberSaveable { mutableStateOf(true) }
    // Who is shown: the picked Pokémon ("t:<team>:<slot>" or "s:<species>"), else where the screen was opened from.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    // A picked Pokémon outside the ladder's top 30 asks for its own live set first, then starts from whatever there is: pickBasis is that moment's data.
    var pickBasis by remember { mutableStateOf<Pair<String, BestUsage?>?>(null) }
    LaunchedEffect(picked, doubles) {
        val key = picked
        val id = key?.takeIf { it.startsWith("s:") }?.drop(2)
        if (key == null || id == null || doubles == null) return@LaunchedEffect
        val flow = container.meta.bestUsageFlow(data, TOPS.last()).map { it.of(doubles).takeIf { b -> b.format != null } }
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
    val options = doubles?.let { MassOptions(it, spreads, intimidate) }
    val threats = remember(usage, data, top) { usage?.format?.let { threatSets(it, data, TOPS[top]) }.orEmpty() }
    // The whole run once per move, so the chips only choose among results already worked out.
    val result by produceState<Result<Map<String, List<MassRow>>>?>(null, mine, moves, threats, options) {
        value = null
        if (mine == null || options == null || moves.isEmpty()) return@produceState
        value = safely {
            withContext(Dispatchers.Default) {
                val run = MassCalcs.create()
                moves.associateWith { m -> run.run(data, mine.copy(moves = List(MOVES_PER_SLOT) { if (it == 0) m else null }), threats, options) { ensureActive() } }
            }
        }
    }
    val rows = remember(result, moves, enabled) { result?.getOrNull()?.let { mergeMoveRows(it, moves, enabled) } }
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Text(if (usage?.live == true) "How your Pokémon does against today's top ${TOPS[top]}." else "How your Pokémon does against the top ${TOPS[top]} (Smogon).", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionCard("Your Pokémon") {
                if (set == null) SkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                else {
                    SetHeader(data, set.side, set.source, onChange = { choosing = true })
                    if (moves.isEmpty()) Text("No damaging moves in this set.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // One face for the whole row: the pixel face only when every move name fits it, else Inter for all.
                    else LabelGroup(moves.map { data.movesById[it]?.name ?: it }) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { // each chip's 48 dp target spaces the rows
                            moves.forEach { id ->
                                PixelFilterChip(data.movesById[id]?.name ?: id, id in enabled, { off = (moves.toSet() - toggleMove(enabled, id)).joinToString(",") })
                            }
                        }
                    }
                    skippedMovesLine(data, set.slot)?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            // Never inside a card. Only when the set's source differs from the threats' (their line is under My/Their hits).
            set?.let { if (setLineNeeded(it, setUsage, usage)) SetSourceLine(data, it, setUsage) }
          }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(listOf("My hits", "Their hits"), if (theirs) 1 else 0, { theirs = it == 1 })
                // The threats' own line, always: source, date and credit (linked when live), and the other-regulation warning.
                usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
            }
        }
        when {
            doubles == null -> item { PixelProgressBar(null, Modifier.padding(vertical = Rhythm.block)) }
            usage == null -> item { HonestyNote("No usage data yet. Vs the meta needs the monthly usage file; it downloads when the app checks for meta updates.") }
            set != null && moves.isEmpty() -> item { HonestyNote("This set has no damaging moves, so there is nothing to compare.") }
            result?.isFailure == true -> item { HonestyNote(PREP_ERROR) }
            rows == null -> item { PixelProgressBar(null, Modifier.padding(vertical = Rhythm.block)) }
            rows.isEmpty() -> item { HonestyNote("Nothing to show: this Pokémon or the threats aren't in the current game data.") }
            else -> item(key = "vs-meta-results") {
                // One card for every row, a divider between them; two rows to a line on Expanded, 12 dp apart.
                PixelCard {
                    rows.chunked(perRow).forEachIndexed { i, pair ->
                        if (i > 0) PixelDivider()
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { row ->
                                MassRowCard(data, row, theirs, Modifier.weight(1f), rankOnly = usage.format?.rankOnly == true) {
                                    mine?.let { massCalcInputs(data, it, row, !theirs, doubles == true, intimidate) }?.let(onOpenCalc)
                                }
                            }
                            repeat(perRow - pair.size) { Row(Modifier.weight(1f)) {} }
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Compare with") {
                SegmentedControl(TOPS.map { "Top $it" }, top, { top = it })
                SwitchRow("Use their top 3 spreads", null, spreads == 3) { spreads = if (it) 3 else 1 }
                SwitchRow("Count Intimidate", null, intimidate) { intimidate = it }
            }
        }
        item {
            HonestyNote(massThreatsNote(data, usage, threats.map { it.mon.id }))
        }
    }
    if (choosing) SpeciesPickerSheet(
        remember(data) { attackerRoster(data, calcRoster(data)) }, { id -> picked = "s:$id"; choosing = false }, { choosing = false },
        fromTeams = remember(teams, data) { teamPicks(data, teams) }, onPickTeam = { picked = it.key; choosing = false },
    )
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

/** One threat: sprite, name and usage; then the move, damage range, KO badge and speed. Tap opens the calc. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MassRowCard(data: GameData, row: MassRow, theirs: Boolean, modifier: Modifier, rankOnly: Boolean = false, onClick: () -> Unit) {
    val species = data.speciesById[row.threat.slot.speciesId]
    val cell: CalcCell? = if (theirs) row.theirHit else row.myHit
    val move = cell?.let { (data.movesById[it.moveId]?.name ?: it.moveId) + it.catch?.let { c -> ", $c" }.orEmpty() }
    val spoken = buildString {
        append(if (rankOnly) "${row.threat.label}, rank ${row.threat.mon.rank} on the ladder. " else "${row.threat.label}, ${percentText(row.threat.mon.usage)} usage. ")
        append(if (cell == null) "No damaging move. " else "$move, ${formatRange(cell.minPercent, cell.maxPercent)}, ${cell.badge}. ")
        append(speedWord(row.speed))
        append(". Opens in the calc.")
    }
    Column(
        modifier.heightIn(min = 72.dp).pixelClickable(role = Role.Button, onClickLabel = "Open in the calc", onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = spoken }.padding(vertical = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, contentDescription = null) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(breakAfterHyphen(row.threat.label)) }
                            append("  ")
                            // 1.em so the rank shrinks with the name under autoSize.
                            withStyle(MaterialTheme.pokiType.numberDense.toSpanStyle().copy(fontSize = 1.em, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(vsMetaRankText(row.threat.mon, rankOnly))
                            }
                        },
                        // One line (gate follow-up: it wrapped at 360 dp x 1.3): shrink to the caption size, then "…".
                        Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
                    )
                    if (cell != null) Text(formatRange(cell.minPercent, cell.maxPercent), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                Text(vsMetaMoveLine(move), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BoxWithConstraints { Row(Modifier.fillMaxWidth(), horizontalArrangement = if (cell != null) Arrangement.SpaceBetween else Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (cell != null) KoVerdictBadge(cell.badge, cell.kind, compact = true, hits = cell.ko?.hits)
                    val (icon, outcome) = when (row.speed.order) {
                        Order.FIRST -> PixelIcons.check to SpeedOutcome.FASTER
                        Order.TIE -> PixelIcons.minus to SpeedOutcome.TIE
                        Order.LAST -> PixelIcons.warn to SpeedOutcome.SLOWER
                    }
                    val tone = MaterialTheme.scales.speed.getValue(outcome)
                    // 290 dp was the card width; this column is 50 dp (sprite 40 + gap 10) narrower. "Faster 154-113" beside the badge where it fits, else the numbers under the word, on every row alike.
                    val roomy = this@BoxWithConstraints.maxWidth >= (290.dp - 50.dp) * minOf(LocalDensity.current.fontScale, ChromeMaxFontScale)
                    val speed = speedWord(row.speed)
                    if (roomy) StatusBadge(speed, icon, tone)
                    else Column(horizontalAlignment = Alignment.End) {
                        StatusBadge(speed.substringBeforeLast(' '), icon, tone)
                        Text(speed.substringAfterLast(' '), style = MaterialTheme.pokiType.numberDense)
                    }
                } }
            }
        }
    }
}

/** "#1" for a live row (no shares), "#1 · 41.4%" for Smogon. */
internal fun vsMetaRankText(m: UsageMon, rankOnly: Boolean): String = if (rankOnly) "#${m.rank}" else "#${m.rank} · ${percentText(m.usage)}"

/** The move with its catch, or why there is none. */
internal fun vsMetaMoveLine(move: String?): String = move ?: "No damaging move"
