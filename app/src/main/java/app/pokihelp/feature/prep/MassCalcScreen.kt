package app.pokihelp.feature.prep

import androidx.compose.foundation.clickable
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
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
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
    val start = rememberPrepStart(data, teamId, slot)
    val doubles = rememberDoubles()
    // Live sets when the ladder's top 30 (the largest choice) all have them, else the Smogon file.
    val usage = rememberBestUsage(data, doubles, TOPS.last(), fetch = true)?.takeIf { it.format != null }
    var top by rememberSaveable { mutableIntStateOf(0) }
    var theirs by rememberSaveable { mutableStateOf(false) }
    var spreads by rememberSaveable { mutableIntStateOf(1) }
    var intimidate by rememberSaveable { mutableStateOf(true) }
    val mine = start?.set?.slot
    val options = doubles?.let { MassOptions(it, spreads, intimidate) }
    val threats = remember(usage, data, top) { usage?.format?.let { threatSets(it, data, TOPS[top]) }.orEmpty() }
    val result by produceState<Result<List<MassRow>>?>(null, mine, threats, options) {
        value = null
        if (mine == null || options == null) return@produceState
        value = safely { withContext(Dispatchers.Default) { MassCalcs.create().run(data, mine, threats, options) { ensureActive() } } }
    }
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            SectionCard("Your Pokémon") {
                if (start == null) SkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                else {
                    SetHeader(data, start.set.side, start.set.source, onChange = null)
                    Text(movesLine(data, start.set.slot, start.set.team == null), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    skippedMovesLine(data, start.set.slot)?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            // Never inside a card: the source line sits under it.
            usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }
          }
        }
        item { SegmentedControl(listOf("My hits", "Their hits"), if (theirs) 1 else 0, { theirs = it == 1 }) }
        val rows = result?.getOrNull()
        when {
            doubles == null -> item { PixelProgressBar(null, Modifier.padding(vertical = Rhythm.block)) }
            usage == null -> item { HonestyNote("No usage data yet. Vs the meta needs the monthly usage file; it downloads when the app checks for meta updates.") }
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
                                MassRowCard(data, row, theirs, Modifier.weight(1f), rankOnly = usage?.format?.rankOnly == true) {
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
}

/** "Moves: Earthquake, Dragon Claw" (and, from the calc, that only its move is used). */
private fun movesLine(data: GameData, slot: TeamSlot, fromCalc: Boolean): String {
    val names = slotMoves(data, slot).map { data.movesById[it]?.name ?: it }
    val line = if (names.isEmpty()) "No damaging moves" else "Moves: " + names.joinToString(", ")
    return if (fromCalc) "$line. Open from a team slot to use all four moves." else line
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
        modifier.heightIn(min = 72.dp).clickable(role = Role.Button, onClickLabel = "Open in the calc", onClick = onClick)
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
