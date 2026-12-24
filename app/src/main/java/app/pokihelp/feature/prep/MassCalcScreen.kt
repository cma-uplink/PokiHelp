package app.pokihelp.feature.prep

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.meta.BestUsage
import android.util.Log
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
import app.pokihelp.core.designsystem.ScaleStep
import app.pokihelp.core.designsystem.components.CardHeader
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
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
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.percentText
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

/**
 * P4, route MASS_CALC: one Pokémon against the most used threats, both ways in every row (spec 8.6; 0.21 Part 1). Top to bottom:
 * the answer (who, and the Wins / Even / Losses counts), what it is tested against, the guide until closed, the order and the
 * threats' source line, the rows, then the set note. Flag: [PREP_READY].
 */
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
    var spreads by rememberSaveable { mutableIntStateOf(1) }
    var intimidate by rememberSaveable { mutableStateOf(true) }
    var byTrouble by rememberSaveable { mutableStateOf(false) }
    var onlyName by rememberSaveable { mutableStateOf<String?>(null) } // a Verdict name while a summary count is tapped
    val only = onlyName?.let { n -> Verdict.entries.firstOrNull { it.name == n } }
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    // The guide shows until closed once: null while the setting is read, so it never flashes for someone who closed it.
    val guideClosed by container.preferences.vsMetaGuideClosed.collectAsStateWithLifecycle(null)
    var guideClosedNow by rememberSaveable { mutableStateOf(false) } // hides it at once, even if the write fails
    val scope = rememberCoroutineScope()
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
    val shown = remember(rows, byTrouble, only) { rows?.let { orderRows(filterByVerdict(it, only), byTrouble) } }
    // The "You" line's words when nothing hits: the one enabled move by name, else "Your moves".
    val oneMove = enabled.singleOrNull()?.let { data.movesById[it]?.name ?: it }
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    val hasRows = !rows.isNullOrEmpty()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        // A. The answer first: who, against how many, and how many it wins, ties and loses.
        item {
          Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            val name = set?.let { s -> data.speciesById[s.side.speciesId]?.let(::displayName) ?: s.side.speciesId }
            SectionCard(name?.let { vsTopTitle(it, TOPS[top]) }) {
                if (set == null) SkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                else {
                    SetHeader(data, set.side, set.source, onChange = { choosing = true })
                    val counting = rows == null && result?.isFailure != true && usage != null && moves.isNotEmpty() && doubles != null
                    if (hasRows) {
                        val counts = remember(rows) { verdictCounts(rows.orEmpty()) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Verdict.entries.forEach { v ->
                                VerdictCount(v, counts.getValue(v), only == v, Modifier.weight(1f)) { onlyName = if (only == v) null else v.name }
                            }
                        }
                    } else if (counting) SkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                }
            }
            // Never inside a card. Only when the set's source differs from the threats' (their line is just above the list).
            set?.let { if (setLineNeeded(it, setUsage, usage)) SetSourceLine(data, it, setUsage) }
          }
        }
        // E. What it is tested against, before the results.
        item {
            SectionCard("Test against") {
                SegmentedControl(TOPS.map { "Top $it" }, top, { top = it })
                SwitchRow("Their top 3 spreads", "Average their 3 most used spreads instead of only the top one.", spreads == 3) { spreads = if (it) 3 else 1 }
                SwitchRow("Count Intimidate", "Intimidate lowers the Attack of whoever faces it.", intimidate) { intimidate = it }
                if (set != null) Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Moves to test", style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
                    if (moves.isEmpty()) Text("No damaging moves in this set.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else {
                        // The last enabled move can't be left out, so one move needs no hint.
                        if (moves.size > 1) Text("Tap a move to leave it out.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // One face for the whole row: the pixel face only when every move name fits it, else Inter for all.
                        LabelGroup(moves.map { data.movesById[it]?.name ?: it }) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { // each chip's 48 dp target spaces the rows
                                moves.forEach { id ->
                                    PixelFilterChip(data.movesById[id]?.name ?: id, id in enabled, { off = (moves.toSet() - toggleMove(enabled, id)).joinToString(",") })
                                }
                            }
                        }
                    }
                    skippedMovesLine(data, set.slot)?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        // F. How to read a row, until it is closed once.
        if (hasRows && guideClosed == false && !guideClosedNow) item(key = "vs-meta-guide") {
            VsMetaGuide(onClose = { guideClosedNow = true; scope.launch { container.preferences.setVsMetaGuideClosed() } })
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // D. The order, and the verdict filter a summary count set.
                if (hasRows) {
                    SegmentedControl(listOf("By usage", "By trouble"), if (byTrouble) 1 else 0, { byTrouble = it == 1 })
                    only?.let { v -> PixelFilterChip(verdictFilterLabel(v), true, { onlyName = null }, leading = { PixelIcon(PixelIcons.cross, null) }) }
                }
                // The threats' own line, always: source, date and credit (linked when live), and the other-regulation warning.
                usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
            }
        }
        when {
            doubles == null -> item { PixelProgressBar(null, Modifier.padding(vertical = Rhythm.block)) }
            usage == null -> item { HonestyNote("No usage data yet. Vs the meta needs the monthly usage file; it downloads when the app checks for meta updates.") }
            set != null && moves.isEmpty() -> item { HonestyNote("This set has no damaging moves, so there is nothing to compare.") }
            result?.isFailure == true -> item { HonestyNote(PREP_ERROR) }
            rows == null || shown == null -> item { PixelProgressBar(null, Modifier.padding(vertical = Rhythm.block)) }
            rows.isEmpty() -> item { HonestyNote("Nothing to show: this Pokémon or the threats aren't in the current game data.") }
            shown.isEmpty() -> item { HonestyNote(noneOfVerdict(only ?: Verdict.EVEN)) }
            else -> item(key = "vs-meta-results") {
                // One card for every row, a divider between them; two rows to a line on Expanded, 12 dp apart.
                PixelCard {
                    shown.chunked(perRow).forEachIndexed { i, pair ->
                        if (i > 0) PixelDivider()
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { row ->
                                MassRowCard(data, row, oneMove, Modifier.weight(1f), rankOnly = usage.format?.rankOnly == true) {
                                    // Your attack; the calc's swap shows theirs. A row your moves can't hit opens theirs instead.
                                    mine?.let { m ->
                                        massCalcInputs(data, m, row, true, doubles == true, intimidate) ?: massCalcInputs(data, m, row, false, doubles == true, intimidate)
                                    }?.let(onOpenCalc)
                                }
                            }
                            repeat(perRow - pair.size) { Row(Modifier.weight(1f)) {} }
                        }
                    }
                }
            }
        }
        // G. The set note in one line; "More" shows the whole of it.
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                HonestyNote(if (noteOpen) massThreatsNote(data, usage, threats.map { it.mon.id }) else VS_META_NOTE_SHORT, Modifier.weight(1f))
                PixelButton(
                    if (noteOpen) "Less" else "More", { noteOpen = !noteOpen }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                    maxLines = 1, spokenText = if (noteOpen) "Show less about the threats' sets" else "More about the threats' sets",
                )
            }
        }
    }
    if (choosing) SpeciesPickerSheet(
        remember(data) { attackerRoster(data, calcRoster(data)) }, { id -> picked = "s:$id"; choosing = false }, { choosing = false },
        fromTeams = remember(teams, data) { teamPicks(data, teams) }, onPickTeam = { picked = it.key; choosing = false },
    )
}

/** The speed scale's tone for a verdict: green, neutral, red (never gold). */
@Composable
private fun verdictStep(v: Verdict): ScaleStep = MaterialTheme.scales.speed.getValue(
    when (v) {
        Verdict.WIN -> SpeedOutcome.FASTER
        Verdict.EVEN -> SpeedOutcome.TIE
        Verdict.LOSE -> SpeedOutcome.SLOWER
    },
)

private fun verdictIcon(v: Verdict) = when (v) {
    Verdict.WIN -> PixelIcons.check
    Verdict.EVEN -> PixelIcons.minus
    Verdict.LOSE -> PixelIcons.warn
}

/**
 * One summary count: the number over "Wins" / "Even" / "Losses", in its tone. Tapping it shows only those rows; again, all. The
 * tapped one swaps its fill and ink (the card's selected edge is gold in dark mode, and these tones never are).
 */
@Composable
private fun VerdictCount(v: Verdict, n: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val step = verdictStep(v)
    val label = verdictCountLabel(v, n)
    val fill = if (selected) step.ink else step.fill
    val ink = if (selected) step.fill else step.ink
    PixelCard(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "$n ${label.lowercase()}"; role = Role.Button; this.selected = selected
        },
        color = fill, onClick = onClick,
        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs), contentGap = 0.dp,
    ) {
        Text("$n", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.numberMid, color = ink, textAlign = TextAlign.Center, maxLines = 1)
        OneLine(label, Modifier.fillMaxWidth(), color = ink, textAlign = TextAlign.Center)
    }
}

/** "How to read this": a sample row's lines, each with what it means. Its X closes it for good. */
@Composable
private fun VsMetaGuide(onClose: () -> Unit) {
    PixelCard {
        CardHeader("How to read this") { PixelIconButton(PixelIcons.cross, "Close the guide", onClose, boxed = false) }
        VS_META_GUIDE.forEach { (sample, meaning) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OneLine(sample, fontWeight = FontWeight.SemiBold)
                Text(meaning, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The text rule: one line, shrinking to the caption size, then "…". */
@Composable
private fun OneLine(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontWeight: FontWeight? = null, textAlign: TextAlign? = null,
    style: TextStyle = MaterialTheme.pokiType.body,
) = Text(
    text, modifier, color = color, fontWeight = fontWeight, textAlign = textAlign, style = style,
    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = style.fontSize, stepSize = 0.5.sp),
)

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

/** The move's name with its catch ("Solar Beam, charges first"); null when there is no move. */
private fun moveText(data: GameData, cell: CalcCell?): String? =
    cell?.let { (data.movesById[it.moveId]?.name ?: it.moveId) + it.catch?.let { c -> ", $c" }.orEmpty() }

/**
 * One threat, both ways: sprite, name, usage and the verdict tag; then the "You" line (your best enabled move, its range and KO
 * words), the "Them" line (its best move into you), and who moves first. Tap opens the calc.
 */
@Composable
private fun MassRowCard(data: GameData, row: MassRow, oneMove: String?, modifier: Modifier, rankOnly: Boolean = false, onClick: () -> Unit) {
    val species = data.speciesById[row.threat.slot.speciesId]
    val verdict = matchupVerdict(row)
    val myMove = moveText(data, row.myHit)
    val theirMove = moveText(data, row.theirHit)
    val myRange = row.myHit?.let { formatRange(it.minPercent, it.maxPercent) }
    val theirRange = row.theirHit?.let { formatRange(it.minPercent, it.maxPercent) }
    val myNoHit = myNoHitWords(oneMove)
    val spoken = buildString {
        append(if (rankOnly) "${row.threat.label}, rank ${row.threat.mon.rank} on the ladder. " else "${row.threat.label}, ${percentText(row.threat.mon.usage)} usage. ")
        append("${verdictTag(verdict)}. ")
        append(spokenSide("You", myMove, row.myHit, myRange, myNoHit, "their")).append(' ')
        append(spokenSide("Them", theirMove, row.theirHit, theirRange, THEIR_NO_HIT, "your")).append(' ')
        append(speedWords(row.speed).replace(" · ", ", "))
        append(". Opens in the calc.")
    }
    Column(
        modifier.heightIn(min = 72.dp).pixelClickable(role = Role.Button, onClickLabel = "Open in the calc", onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = spoken }.padding(vertical = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, contentDescription = null) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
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
                    StatusBadge(verdictTag(verdict), verdictIcon(verdict), verdictStep(verdict))
                }
                SideLine("You", myMove ?: myNoHit, myRange, row.myHit?.let { koWords(it) })
                SideLine("Them", theirMove ?: THEIR_NO_HIT, theirRange, row.theirHit?.let { koWords(it) })
                SpeedLine(row.speed)
            }
        }
    }
}

/** "You" or "Them" in a narrow column, then the move and its range on one line and the KO words under the move. */
@Composable
private fun SideLine(who: String, move: String, range: String?, ko: String?) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
        Text(who, Modifier.widthIn(min = 40.dp * LocalDensity.current.fontScale), style = MaterialTheme.pokiType.body, color = dim, maxLines = 1, softWrap = false)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                OneLine(move, Modifier.weight(1f), color = if (range == null) dim else Color.Unspecified)
                if (range != null) Text(range, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
            ko?.let { OneLine(it, color = dim) }
        }
    }
}

/** Who moves first, with both Speeds, beside the speed scale's mark. */
@Composable
private fun SpeedLine(s: SpeedCompare) {
    val outcome = when (s.order) {
        Order.FIRST -> SpeedOutcome.FASTER
        Order.TIE -> SpeedOutcome.TIE
        Order.LAST -> SpeedOutcome.SLOWER
    }
    val icon = when (s.order) {
        Order.FIRST -> PixelIcons.check
        Order.TIE -> PixelIcons.minus
        Order.LAST -> PixelIcons.warn
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(icon, null, tint = MaterialTheme.scales.speed.getValue(outcome).ink)
        OneLine(speedWords(s), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "#1" for a live row (no shares), "#1 · 41.4%" for Smogon. */
internal fun vsMetaRankText(m: UsageMon, rankOnly: Boolean): String = if (rankOnly) "#${m.rank}" else "#${m.rank} · ${percentText(m.usage)}"
