package app.pokihelp.feature.typechart

import app.pokihelp.feature.guide.LESSON_BASICS
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.TypePickTile
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.toneColors
import app.pokihelp.core.designsystem.components.typeTileColumns
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.dex.MoveHalfSheet
import app.pokihelp.feature.teams.brainui.MostUsedPicks
import app.pokihelp.feature.teams.brainui.QUICK_PICKS
import app.pokihelp.feature.teams.brainui.appUsage
import app.pokihelp.feature.teams.brainui.choiceRows
import app.pokihelp.feature.teams.weakness.timesText

val TypeChartHelp = HelpTopic(
    "Type chart",
    listOf(
        "Defending: pick one or two types to see what they are weak to and what they resist.",
        "Attacking: pick up to four types, like the moves of one Pokémon. The best one counts.",
        "Full chart: tap a cell, or slide your finger. Tap a line of the result to see the moves of its types.",
    ),
    "Dragon + Ground (Garchomp) takes ×4 from Ice and ×0 from Electric.",
    lesson = LESSON_BASICS,
)

/** The three views of the page, in the order of its control. */
enum class ChartView(val label: String) { DEFENDING("Defending"), ATTACKING("Attacking"), FULL("Full chart") }

/** The result's badge column at normal text size. */
private val BADGE = 100.dp
private val TAG_GAP = 4.dp

/** Type chart sub-screen. The view, the picks and the traced cell survive rotation. */
@Composable
fun TypeChartScreen(data: GameData, modifier: Modifier = Modifier) {
    var view by rememberSaveable { mutableStateOf(ChartView.DEFENDING) }
    var defending by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var attacking by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var row by rememberSaveable { mutableIntStateOf(-1) }
    var col by rememberSaveable { mutableIntStateOf(-1) }
    var movesOf by rememberSaveable { mutableStateOf<String?>(null) }
    val usage = appUsage(data)
    val quick = remember(data, usage) { choiceRows(data, usage).filter { it.rank != null }.take(QUICK_PICKS).map { it.species } }
    TypeChartContent(
        data.typeChart, view, if (view == ChartView.ATTACKING) attacking else defending, row, col,
        onView = { view = it },
        onPick = { t -> if (view == ChartView.ATTACKING) attacking = toggleAttacking(attacking, t) else defending = toggleDefending(defending, t) },
        onClear = { if (view == ChartView.ATTACKING) attacking = emptyList() else defending = emptyList() },
        onTrace = { r, c -> row = r; col = c },
        onType = { movesOf = it },
        modifier = modifier, quick = quick, onQuick = { s -> if (view == ChartView.ATTACKING) attacking = s.types else defending = s.types },
    )
    movesOf?.let { TypeMovesDialog(it, data) { movesOf = null } }
}

@Composable
fun TypeChartContent(
    chart: TypeChart, view: ChartView, picked: List<String>, row: Int, col: Int, onView: (ChartView) -> Unit, onPick: (String) -> Unit, onClear: () -> Unit,
    onTrace: (Int, Int) -> Unit, onType: (String) -> Unit, modifier: Modifier = Modifier,
    quick: List<Species> = emptyList(), onQuick: (Species) -> Unit = {}, // the most used Pokémon, whose types one tap picks
) {
    HelpInTopBar(TypeChartHelp)
    val wide = LocalWidthClass.current != WidthClass.Compact
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
        SegmentedControl(ChartView.entries.map { it.label }, view.ordinal, { onView(ChartView.entries[it]) })
        if (view == ChartView.FULL) FullChart(chart, row, col, onTrace)
        else if (wide) Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            TypeGrid(picked, onPick, Modifier.weight(1f))
            Result(chart, view, picked, onClear, onType, Modifier.weight(1f), quick, onQuick)
        } else {
            TypeGrid(picked, onPick, Modifier.padding(top = Spacing.sm))
            Result(chart, view, picked, onClear, onType, Modifier, quick, onQuick)
        }
    }
}

/** The picker: all 18 types at once, six in a row (three with large text). */
@Composable
private fun TypeGrid(picked: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) = Column(modifier.tourSpot(TourSpot.TypePicker), verticalArrangement = Arrangement.spacedBy(TAG_GAP)) {
    val columns = typeTileColumns()
    ALL_TYPES.chunked(columns).forEach { line ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TAG_GAP)) {
            line.forEach { t -> TypePickTile(t, t in picked, { onPick(t) }, Modifier.weight(1f)) }
            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** What is picked with "Clear", then one line for each multiplier; before a pick, one sentence and the [quick] picks in their place. */
@Composable
private fun Result(chart: TypeChart, view: ChartView, picked: List<String>, onClear: () -> Unit, onType: (String) -> Unit, modifier: Modifier = Modifier, quick: List<Species> = emptyList(), onQuick: (Species) -> Unit = {}) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val attacking = view == ChartView.ATTACKING
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        if (picked.isEmpty()) {
            Text(
                if (attacking) "Pick up to four types" else "Pick one or two types", Modifier.fillMaxWidth().padding(top = Spacing.lg),
                style = t.body, color = soft, textAlign = TextAlign.Center,
            )
            MostUsedPicks(quick, Modifier.padding(top = Spacing.md), onQuick)
            return@Column
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            val caps = view.label.uppercase()
            PixelText(caps, Modifier.semantics { heading() }, style = t.eyebrowNow(caps), color = soft, spokenText = view.label)
            TypeChipFlow(Modifier.weight(1f), gap = TAG_GAP) { picked.forEach { TypeChip(it) } }
            TextLink("Clear", onClear, spoken = "Clear the types")
        }
        val groups = remember(chart, attacking, picked) { if (attacking) attackingGroups(chart, picked) else defendingGroups(chart, picked) }
        val badge = BADGE * LocalDensity.current.fontScale.coerceAtLeast(1f)
        // The tags are small, so a line is one target: it lists its types, each with its moves; a single type opens at once.
        var listed by rememberSaveable(view, picked) { mutableIntStateOf(-1) }
        groups.getOrNull(listed)?.let { (m, types) ->
            PickerDialog("${timesText(m)} ${if (attacking) strikeWord(m) else defendWord(m)}", { listed = -1 }) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm)) {
                    types.forEachIndexed { i, type ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show $type moves") { onType(type) }.semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TypeChip(type)
                            Spacer(Modifier.weight(1f))
                            Text("Moves", style = t.body, color = soft)
                            PixelGlyph(Glyphs.chevronRight, tint = soft)
                        }
                        if (i < types.lastIndex) PixelDivider()
                    }
                }
            }
        }
        groups.forEachIndexed { i, (m, types) ->
            val word = "${timesText(m)} ${if (attacking) strikeWord(m) else defendWord(m)}"
            Row(
                Modifier.tourSpot(when (m) { 2.0 -> TourSpot.TypeDouble; 0.5 -> TourSpot.TypeHalf; 0.0 -> TourSpot.TypeZero; else -> null }).fillMaxWidth().heightIn(min = 48.dp)
                    .pixelClickable(role = Role.Button, onClickLabel = if (types.size == 1) "Show ${types[0]} moves" else "List the types") { if (types.size == 1) onType(types[0]) else listed = i }
                    .clearAndSetSemantics { contentDescription = "$word: ${types.joinToString(", ")}" }.padding(vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                val good = if (attacking) m > 1 else m < 1
                StatusBadge(
                    word, if (good) StatusTone.GOOD else StatusTone.BAD, Modifier.widthIn(min = badge), pad = 6.dp, align = Alignment.Start,
                )
                // Every type keeps its picture here, also when that takes one more line.
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(TAG_GAP), verticalArrangement = Arrangement.spacedBy(TAG_GAP)) {
                    types.forEach { TypeChip(it) }
                }
            }
            if (i < groups.lastIndex) PixelDivider()
        }
        if (attacking && picked.size > 1) Text("Best of the chosen types counts", Modifier.padding(top = Spacing.md), style = t.body, color = soft)
    }
}

/** The 19 x 19 chart: attack from the left. A tap or a sliding finger marks the row and the column and puts the answer in the line under it. */
@Composable
private fun FullChart(chart: TypeChart, row: Int, col: Int, onTrace: (Int, Int) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Text("Attack from the left", Modifier.weight(1f), style = t.caption, color = soft)
        listOf(2.0 to "2 times", 0.5 to "half", 0.0 to "no effect").forEach { (m, spoken) ->
            Row(
                Modifier.clearAndSetSemantics { contentDescription = "${cellText(m)}: $spoken" },
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val k = toneColors(chartTone(m))
                Box(Modifier.size(17.dp).background(k.fill), contentAlignment = Alignment.Center) { Text(cellText(m), style = t.caption, fontWeight = FontWeight.SemiBold, color = k.ink) }
                Text(timesText(m), style = t.caption, color = soft)
            }
        }
    }
    val fire = rememberFeedback()
    val trace by rememberUpdatedState(onTrace)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val cell = matrixCellDp(maxWidth.value).let { if (it < 40f) kotlin.math.floor(it) else it }.dp // whole dp, so every cell is as wide
        val last = remember { intArrayOf(-2, -2) }
        Column(
            Modifier.width(cell * 19).semantics { paneTitle = "Type chart" }.pointerInput(cell) {
                awaitEachGesture {
                    fun at(p: Offset) = matrixCellAt(p.x, p.y, cell.toPx())?.let { (r, c) ->
                        if (r != last[0] || c != last[1]) { last[0] = r; last[1] = c; fire(Feedback.Select); trace(r, c) }
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    last[0] = -2
                    at(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        at(change.position)
                    }
                }
            },
        ) {
            ChartRow(chart, -1, row, col, cell, onTrace)
            ALL_TYPES.indices.forEach { ChartRow(chart, it, row, col, cell, onTrace) }
        }
    }
    val full = traceText(chart, row, col)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = full; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row >= 0 && col >= 0) {
            val m = multiplier(chart, ALL_TYPES[row], listOf(ALL_TYPES[col]))
            TypeChip(ALL_TYPES[row])
            PixelGlyph(Glyphs.arrowRight, tint = soft)
            TypeChip(ALL_TYPES[col])
            Spacer(Modifier.weight(1f))
            Text(timesText(m), style = t.numberMid, color = if (m == 1.0) MaterialTheme.colorScheme.onSurface else statusInk(chartTone(m)))
        } else Text(full, style = t.body, color = soft)
    }
}

/** One line of the chart: its type, then what it does to each of the 18 (row -1: the types along the top). TalkBack reads the line, not its cells. */
@Composable
private fun ChartRow(chart: TypeChart, r: Int, row: Int, col: Int, cell: Dp, onTrace: (Int, Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val head = r < 0
    val spoken = remember(chart, r) { if (head) "" else rowSpoken(chart, ALL_TYPES[r]) }
    val mark = c.surfaceContainer
    Row(
        Modifier.height(cell).clearAndSetSemantics {
            if (!head) { contentDescription = spoken; selected = r == row; onClick("Trace this row") { onTrace(r, -1); true } }
        },
    ) {
        Box(Modifier.size(cell).background(if (!head && r == row) mark else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
            if (!head) TypeIcon(ALL_TYPES[r], size = 16.dp, nameOnLongPress = false)
        }
        if (head) ALL_TYPES.forEachIndexed { i, type ->
            Box(Modifier.size(cell).background(if (i == col) mark else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) { TypeIcon(type, size = 16.dp, nameOnLongPress = false) }
        } else {
            val measurer = rememberTextMeasurer()
            val tones = mapOf(2.0 to toneColors(StatusTone.GOOD), 0.5 to toneColors(StatusTone.WARN), 0.0 to toneColors(StatusTone.BAD))
            // The figure keeps to its cell: it does not grow with the text size, the answer line under the chart does.
            val style = MaterialTheme.pokiType.caption.let { it.copy(fontWeight = FontWeight.SemiBold, fontSize = it.fontSize / LocalDensity.current.fontScale, lineHeight = it.lineHeight / LocalDensity.current.fontScale) }
            val line = c.outlineVariant
            Canvas(Modifier.width(cell * 18).height(cell)) {
                val w = size.width / 18
                val hair = 1.dp.toPx()
                ALL_TYPES.forEachIndexed { i, def ->
                    val m = multiplier(chart, ALL_TYPES[r], listOf(def))
                    val k = tones[m]
                    val x = w * i
                    val traced = r == row || i == col
                    if (k != null || traced) drawRect(k?.fill ?: mark, Offset(x, 0f), Size(w, size.height))
                    drawRect(line, Offset(x + w - hair, 0f), Size(hair, size.height))
                    drawRect(line, Offset(x, size.height - hair), Size(w, hair))
                    if (k != null) measurer.measure(cellText(m), style, softWrap = false, maxLines = 1).let { drawText(it, k.ink, Offset(x + (w - it.size.width) / 2, (size.height - it.size.height) / 2)) }
                    if (r == row && i == col) drawRect(c.onSurface, Offset(x + hair, hair), Size(w - 2 * hair, size.height - 2 * hair), style = androidx.compose.ui.graphics.drawscope.Stroke(2 * hair))
                }
            }
        }
    }
}

private fun chartTone(m: Double): StatusTone = when { m > 1 -> StatusTone.GOOD; m == 1.0 -> StatusTone.NEUTRAL; m == 0.0 -> StatusTone.BAD; else -> StatusTone.WARN }

private fun cellText(m: Double): String = when (m) { 0.5 -> "½"; 0.25 -> "¼"; else -> m.toInt().toString() }

/** The moves of one type, the strongest first, from a tap on its tag; a move opens its half sheet. */
@Composable
internal fun TypeMovesDialog(type: String, data: GameData, onDismiss: () -> Unit) {
    val moves = remember(type, data) { typeMoves(data.moves, type) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    PickerDialog("$type moves", onDismiss) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
            itemsIndexed(moves, key = { _, m -> m.id }) { i, m ->
                MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { open = m.id })
                if (i < moves.lastIndex) PixelDivider()
            }
        }
    }
    open?.let { id -> data.movesById[id] }?.let { m: Move -> MoveHalfSheet(m, data) { open = null } }
}
