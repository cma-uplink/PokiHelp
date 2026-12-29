package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.DamageLineStrip
import app.pokihelp.core.designsystem.components.DamageLineWide
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpMark
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.LineMark
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.VerdictBlock
import app.pokihelp.core.designsystem.components.WIDE_LEAD
import app.pokihelp.core.designsystem.components.WIDE_UNIT_MAX
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.wideLineEnd
import app.pokihelp.core.designsystem.components.wideUnitMin
import app.pokihelp.core.designsystem.onePane
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.calc.TryAgainRow
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.pro.percentText
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.PANE_MIN_WINDOW_HEIGHT

/** The rows of Vs the meta and what stands in their place. */
internal sealed interface VsMetaRows {
    data object Working : VsMetaRows
    /** No usage data on the phone, so there is no top 20 to test against (C14d). */
    data object NoData : VsMetaRows
    data class Note(val text: String) : VsMetaRows
    data object Failed : VsMetaRows
    /** [rows] in list order; [verdicts] and [setLines] by [vsMetaRowKey], over all of a foe's common sets. */
    data class Done(val rows: List<MassRow>, val verdicts: Map<String, Verdict> = emptyMap(), val setLines: Map<String, String> = emptyMap()) : VsMetaRows {
        fun verdict(r: MassRow): Verdict = verdicts[vsMetaRowKey(r)] ?: matchupVerdict(r)
    }
}

/** What the page draws. [take]: the "What you take" side. [only]: the count that is tapped. [open]: the foe in the right pane or the sheet. */
internal data class VsMetaUi(
    val set: PrepSet?, val setup: VsMetaSetup, val line: String, val rows: VsMetaRows, val take: Boolean = false, val only: Verdict? = null, val open: String? = null,
    val rankOnly: Boolean = true, val oneMove: String? = null,
    val foes: Int = setup.top, // how many are tested: fewer than asked when the usage lists fewer
)

/** What the page asks for; the default bodies are for previews. */
internal interface VsMetaActions {
    fun onChange() {}
    fun onTake(take: Boolean) {}
    fun onOnly(v: Verdict?) {}
    fun onSetup() {}
    fun onLine() {}
    fun onOpen(key: String?) {}
    fun onCalc(row: MassRow) {}
    fun onRetry() {}
}

/** Two panes from this width of content, in a window tall enough: the list keeps [VS_META_LIST]. */
private val VS_META_LIST = 560.dp
private val VS_META_TWO_PANES = VS_META_LIST + 360.dp

/**
 * Vs the meta (C14): one Pokémon against the most used ones, both ways. On a wide window the tapped foe stands beside the list with the
 * full damage line; on a phone it opens in a sheet. [foot]: where the sets are from, at the end of the list.
 */
@Composable
internal fun VsMetaPage(data: GameData, ui: VsMetaUi, actions: VsMetaActions, listState: LazyListState = rememberLazyListState(), under: (@Composable () -> Unit)? = null, foot: (@Composable () -> Unit)? = null) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val two = maxWidth >= VS_META_TWO_PANES && LocalWindowHeight.current >= PANE_MIN_WINDOW_HEIGHT
        val done = ui.rows as? VsMetaRows.Done
        val shown = remember(done, ui.only, ui.setup.worstFirst) { done?.let { d -> orderRows(filterByVerdict(d.rows, ui.only, d::verdict), ui.setup.worstFirst, d::verdict) }.orEmpty() }
        val open = done?.rows?.firstOrNull { vsMetaRowKey(it) == ui.open }
        Row(if (two) Modifier.fillMaxSize() else Modifier.onePane()) {
            VsMetaList(data, ui, shown, actions, listState, two, if (two) Modifier.width(VS_META_LIST) else Modifier.weight(1f), under, foot)
            if (two) {
                PixelVerticalDivider()
                val row = open ?: shown.firstOrNull()
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp)) {
                    if (row != null && done != null && ui.set != null) {
                        VsMetaDetailHeader(data, row, done.verdict(row), ui.rankOnly)
                        PixelDivider(Modifier.padding(bottom = 8.dp))
                        VsMetaDetailBody(data, ui.set, row, done.setLines[vsMetaRowKey(row)], alwaysSets = false) { actions.onCalc(row) }
                        SectionLabel("Damage line", Modifier.padding(top = 24.dp))
                        val marks = remember(shown, ui.take) { lineMarks(data, shown, ui.take) }
                        BoxWithConstraints {
                            val min = wideUnitMin(maxWidth.value, wideLineEnd(marks))
                            var unit by rememberSaveable(min) { mutableFloatStateOf(min) }
                            DamageLineWide(marks, unit, { unit = (unit * it).coerceIn(min, WIDE_UNIT_MAX) }, vsMetaRowKey(row), { actions.onOpen(it.key) }, Modifier.height(272.dp))
                        }
                    }
                }
            }
        }
        if (!two && open != null && done != null && ui.set != null) VsMetaDetailSheet(data, ui.set, open, done.verdict(open), done.setLines[vsMetaRowKey(open)], { actions.onOpen(null) }) { actions.onOpen(null); actions.onCalc(open) }
    }
}

/** One mark per foe the chosen side's best hit reaches, at its average damage. */
internal fun lineMarks(data: GameData, rows: List<MassRow>, take: Boolean): List<LineMark> = rows.mapNotNull { r ->
    val species = data.speciesById[r.threat.slot.speciesId]
    averageDamage(r, take)?.let { LineMark(vsMetaRowKey(r), r.threat.label, species?.spriteId, species?.types?.firstOrNull() ?: "normal", it) }
}

/** The small line aloud: "Damage line, what you deal. KO in 1 hit: 3. 2 hits: 9. 3 or more hits: 8." */
internal fun lineSpoken(rows: List<MassRow>, take: Boolean): String {
    val hits = rows.mapNotNull { if (take) it.theirHit else it.myHit }.filter { it.maxPercent > 0.0 }.map { it.ko?.hits }
    val more = hits.count { it == null || it >= 3 }
    return "Damage line, ${VS_META_SIDES[if (take) 1 else 0].lowercase()}. KO in 1 hit: ${hits.count { it == 1 }}. 2 hits: ${hits.count { it == 2 }}. 3 or more hits: $more."
}

/** The damage line's two sides: the picked Pokémon's best hit into each foe, or each foe's best hit into it. */
internal val VS_META_SIDES = listOf("What you deal", "What you take")

@Composable
private fun VsMetaList(
    data: GameData, ui: VsMetaUi, shown: List<MassRow>, actions: VsMetaActions, listState: LazyListState, two: Boolean, modifier: Modifier,
    under: (@Composable () -> Unit)?, foot: (@Composable () -> Unit)?,
) {
    val t = MaterialTheme.pokiType
    val done = ui.rows as? VsMetaRows.Done
    val side = Modifier.padding(horizontal = if (two) 24.dp else screenPadding())
    LazyColumn(modifier.fillMaxHeight(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "set") {
            Column(side) {
                if (ui.set == null) SkeletonBlock(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(40.dp))
                else PrepSetRow(data, ui.set.side, actions::onChange)
                under?.invoke()
            }
        }
        if (ui.rows is VsMetaRows.NoData) {
            item(key = "none") {
                EmptyState(BittoPose.Offline, "No battle data yet", "Connect to load data") {
                    PixelButton("Try again", actions::onRetry, style = PixelButtonStyle.Secondary, maxLines = 1)
                }
            }
            return@LazyColumn
        }
        item(key = "head") {
            Column(side) {
                SegmentedControl(VS_META_SIDES, if (ui.take) 1 else 0, { actions.onTake(it == 1) })
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val name = ui.set?.let { s -> data.speciesById[s.side.speciesId]?.let(::displayName) ?: s.side.speciesId }.orEmpty()
                    Text(vsTopTitle(name, ui.foes), Modifier.weight(1f).semantics { heading() }, style = t.title)
                    if (ui.only != null) TextLink("Clear", { actions.onOnly(null) }, Modifier.drawnHeight(22.dp), spoken = "Show all foes")
                }
                when {
                    done != null && done.rows.isNotEmpty() -> VerdictChips(verdictCounts(done.rows, done::verdict), ui.only, actions::onOnly)
                    ui.rows is VsMetaRows.Working -> Box(Modifier.height(48.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) { SkeletonBlock(Modifier.fillMaxWidth().height(32.dp)) }
                }
                PixelDivider()
                SetupRow(ui.line, actions::onSetup)
                PixelDivider()
                if (!two) when {
                    done != null && done.rows.isNotEmpty() -> {
                        SmallLine(data, shown, ui.take, actions::onLine)
                        PixelDivider()
                    }
                    ui.rows is VsMetaRows.Working -> {
                        Box(Modifier.height(64.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) { SkeletonBlock(Modifier.fillMaxWidth().height(48.dp)) }
                        PixelDivider()
                    }
                }
            }
        }
        when (val r = ui.rows) {
            VsMetaRows.Working -> item(key = "working") { SkeletonRows(side) }
            VsMetaRows.Failed -> item(key = "failed") { TryAgainRow("Could not finish", actions::onRetry, side) }
            is VsMetaRows.Note -> item(key = "note") { Text(r.text, side.padding(vertical = 15.dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            is VsMetaRows.Done -> {
                if (shown.isEmpty()) item(key = "note") {
                    Text(noneOfVerdict(ui.only ?: Verdict.EVEN), side.padding(vertical = 15.dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val chosen = if (two) ui.open?.takeIf { k -> done?.rows?.any { vsMetaRowKey(it) == k } == true } ?: shown.firstOrNull()?.let(::vsMetaRowKey) else null
                itemsIndexed(shown, key = { _, row -> vsMetaRowKey(row) }) { i, row ->
                    Column(side) {
                        VsMetaFoeRow(data, row, r.verdict(row), ui.oneMove, ui.rankOnly, r.setLines[vsMetaRowKey(row)], chosen = vsMetaRowKey(row) == chosen) { actions.onOpen(vsMetaRowKey(row)) }
                        if (i < shown.lastIndex) PixelDivider()
                    }
                }
            }
            VsMetaRows.NoData -> {}
        }
        if (foot != null && ui.rows !is VsMetaRows.Working) item(key = "foot") { Column(side) { PixelDivider(); foot() } }
    }
}

/** "Win 12", "Even 3", "Loss 5": a tap shows only those rows, a second one all of them. */
@Composable
private fun VerdictChips(counts: Map<Verdict, Int>, only: Verdict?, onOnly: (Verdict?) -> Unit) = LabelGroup(Verdict.entries.map { "${verdictTag(it)} ${counts.getValue(it)}" }) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Verdict.entries.forEach { v ->
            val n = counts.getValue(v)
            PixelFilterChip("${verdictTag(v)} $n", only == v, { onOnly(if (only == v) null else v) }, maxLines = 1, spoken = "$n ${verdictCountLabel(v, n).lowercase()}, show only these")
        }
    }
}

/** What was tested, in one line; a tap opens "Test against". */
@Composable
private fun SetupRow(line: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change the test", onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = "Test against: " + line.replace(" · ", ", ") },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(line, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    PixelGlyph(Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The small damage line and the button that opens it wide. */
@Composable
private fun SmallLine(data: GameData, rows: List<MassRow>, take: Boolean, onExpand: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
    val marks = remember(rows, take) { lineMarks(data, rows, take) }
    DamageLineStrip(marks, remember(rows, take) { lineSpoken(rows, take) }, Modifier.weight(1f))
    Spacer(Modifier.width(20.dp))
    Box(Modifier.offset(x = 12.dp).size(48.dp).pixelClickable(role = Role.Button, onClick = onExpand).semantics { contentDescription = "Open the damage line" }, contentAlignment = Alignment.Center) {
        PixelGlyph(Glyphs.external, 16.dp)
    }
}

/**
 * One foe, 64dp: its sprite, name and rank, your best hit with the hits it takes, its best hit, and the verdict with its colour edge. A
 * tap opens the detail. TalkBack reads the full ranges and KO sentences.
 */
@Composable
internal fun VsMetaFoeRow(
    data: GameData, row: MassRow, verdict: Verdict, oneMove: String?, rankOnly: Boolean, sets: String? = null, chosen: Boolean = false, onClick: () -> Unit,
) {
    val species = data.speciesById[row.threat.slot.speciesId]
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val myMove = moveText(data, row.myHit)
    val theirMove = moveText(data, row.theirHit)
    val spoken = buildString {
        append(if (rankOnly) "${row.threat.label}, rank ${row.threat.mon.rank} on the ladder. " else "${row.threat.label}, ${percentText(row.threat.mon.usage)} usage. ")
        append("${verdictTag(verdict)}. ")
        append(spokenSide("You", myMove, row.myHit, row.myHit?.let { formatRange(it.minPercent, it.maxPercent) }, myNoHitWords(oneMove), "their")).append(' ')
        append(spokenSide("Them", theirMove, row.theirHit, row.theirHit?.let { formatRange(it.minPercent, it.maxPercent) }, THEIR_NO_HIT, "your")).append(' ')
        append(speedWords(row.speed).replace(" · ", ", "))
        sets?.let { append(". ").append(it.replace(" · ", ". ")) }
    }
    val mid = MaterialTheme.colorScheme.surfaceContainer
    Row(
        Modifier.fillMaxWidth().then(if (chosen) Modifier.drawBehind { val m = 8.dp.toPx(); drawRect(mid, Offset(-m, 0f), Size(size.width + 2 * m, size.height)) } else Modifier)
            .heightIn(min = 63.dp).pixelClickable(role = Role.Button, onClickLabel = "Show details", onClick = onClick).peekOnRow(species?.spriteId)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; selected = chosen; this.onClick("Show details") { onClick(); true } }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species?.spriteId, species?.types?.firstOrNull() ?: "normal", 40.dp, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.threat.label, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("#${row.threat.mon.rank}", style = t.caption, color = soft, maxLines = 1, softWrap = false)
            }
            Text(row.myHit?.let { "You: $myMove ${rowRange(it.minPercent, it.maxPercent)} · ${lowRollHits(it)}" } ?: myNoHitWords(oneMove), style = t.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.theirHit?.let { "Them: $theirMove ${rowRange(it.minPercent, it.maxPercent)}" } ?: THEIR_NO_HIT, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        VerdictBlock(verdictTag(verdict), verdictTone(verdict))
        PixelGlyph(Glyphs.chevronRight, tint = if (chosen) MaterialTheme.colorScheme.onSurface else soft)
    }
}

internal fun verdictTone(v: Verdict): StatusTone = when (v) { Verdict.WIN -> StatusTone.GOOD; Verdict.EVEN -> StatusTone.WARN; Verdict.LOSE -> StatusTone.BAD }

/** The move's name with its catch ("Solar Beam, charges first"); null when there is no move. */
internal fun moveText(data: GameData, cell: CalcCell?): String? =
    cell?.let { (data.movesById[it.moveId]?.name ?: it.moveId) + it.catch?.let { c -> ", $c" }.orEmpty() }

/** A row's key in the list and on the damage line: the foe's usage id and its label (Megas are rows of their own). */
internal fun vsMetaRowKey(row: MassRow): String = "vs-meta-row:${row.threat.mon.id}:${row.threat.label}"

/** "#1" for a live row (no shares), "#1 · 41.4%" for Smogon. */
internal fun vsMetaRankText(m: UsageMon, rankOnly: Boolean): String = if (rankOnly) "#${m.rank}" else "#${m.rank} · ${percentText(m.usage)}"

/** "How to read this" (C14c), behind the top bar's "?": each mark as the rows draw it, with what it means. */
internal val VS_META_HELP = HelpTopic(
    "How to read this", emptyList(),
    marks = listOf(
        HelpMark("You get the KO first") { VerdictBlock("Win", StatusTone.GOOD) },
        HelpMark("A Speed tie, or no KO either way") { VerdictBlock("Even", StatusTone.WARN) },
        HelpMark("They get the KO first") { VerdictBlock("Loss", StatusTone.BAD) },
        HelpMark("Lowest and highest roll") { HelpNumber("78\u201392%") },
        HelpMark("Hits needed, lowest roll") { HelpNumber("2 hits") },
    ),
)

@Composable
private fun HelpNumber(text: String) = Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) { Text(text, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false) }

/** The first of [marks] that stands whole in the opening view of a line [width] dp wide: it opens on the weakest hit, zoomed in ([DamageLineWide]). */
internal fun firstInView(marks: List<LineMark>, width: Float): String? {
    val from = marks.filter { it.percent > 0.0 }.minOfOrNull { it.percent } ?: return null
    return marks.firstOrNull { it.percent in from..from + (width - WIDE_LEAD - 32f) / WIDE_UNIT_MAX }?.key
}

/** The wide damage line as a page of its own (C14b); the zoom buttons stand in the top bar. The tapped foe's row stands under the line. */
@Composable
internal fun VsMetaLinePage(data: GameData, ui: VsMetaUi, unit: Float, onUnit: (Float) -> Unit, actions: VsMetaActions) {
    val done = ui.rows as? VsMetaRows.Done ?: return
    val rows = remember(done, ui.only) { filterByVerdict(done.rows, ui.only, done::verdict) }
    val marks = remember(rows, ui.take) { lineMarks(data, rows, ui.take) }
    var tapped by rememberSaveable { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxWidth > maxHeight // a phone on its side: the line takes the height and, past the page's usual width, all of the width
        val width = if (low) maxWidth else minOf(maxWidth, MaxContentWidth)
        val min = wideUnitMin(width.value, wideLineEnd(marks))
        val zoom = unit.coerceIn(min, WIDE_UNIT_MAX)
        Column(if (low) Modifier.fillMaxSize() else Modifier.onePane()) {
            SegmentedControl(VS_META_SIDES, if (ui.take) 1 else 0, { actions.onTake(it == 1) }, Modifier.padding(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = 12.dp))
            if (marks.isEmpty()) Text("No hits to show", Modifier.padding(horizontal = screenPadding()), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else DamageLineWide(marks, zoom, { onUnit((zoom * it).coerceIn(min, WIDE_UNIT_MAX)) }, tapped, { tapped = it.key }, if (low) Modifier.weight(1f) else Modifier.height(248.dp))
            // Before a tap: the first of the list among those the line opens on, so the row's own sprite is in view.
            val first = remember(rows, marks, width) { firstInView(marks, width.value)?.let { k -> rows.firstOrNull { vsMetaRowKey(it) == k } } }
            val row = rows.firstOrNull { vsMetaRowKey(it) == tapped } ?: first.takeIf { !low }
            if (row != null && (!low || tapped != null)) {
                PixelDivider()
                Column(Modifier.padding(horizontal = screenPadding())) {
                    VsMetaFoeRow(data, row, done.verdict(row), ui.oneMove, ui.rankOnly, done.setLines[vsMetaRowKey(row)]) { actions.onOpen(vsMetaRowKey(row)) }
                }
            }
        }
    }
}
