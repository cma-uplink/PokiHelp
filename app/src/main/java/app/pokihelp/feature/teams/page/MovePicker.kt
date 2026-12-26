package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.feature.teams.previewTeamData
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.AbilityEffects

private val moveFiltersSaver = listSaver<MoveFilters, List<String>>(
    save = { listOf(it.categories.toList(), it.types.toList(), it.marks.map(MoveMark::name), it.flags.toList()) },
    restore = { MoveFilters(it[0].toSet(), it[1].toSet(), it[2].mapTo(HashSet()) { n -> MoveMark.valueOf(n) }, it[3].toSet()) },
)

/**
 * The team editor's move picker (spec 24–27): every move the Pokémon learns, searchable by name and effect, sortable (usage, coverage,
 * power, accuracy, name), filterable (category, type, marks, kind), each row marked with why it fits. A move already in another place
 * can't be picked. [doubles]: whether "hits your partner" is worth saying.
 */
@Composable
internal fun SetMoveSheet(moves: List<Move>, ctx: MovePickContext, hasMove: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit, doubles: Boolean = true) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(defaultMoveSort(ctx.usage).name) }
    var filters by rememberSaveable(stateSaver = moveFiltersSaver) { mutableStateOf(MoveFilters()) }
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var choosingOrder by rememberSaveable { mutableStateOf(false) }
    var filtering by rememberSaveable { mutableStateOf(false) }
    val sort = MoveSort.valueOf(sortName).takeIf { it != MoveSort.USAGE || !ctx.usage?.moves.isNullOrEmpty() } ?: defaultMoveSort(ctx.usage)
    val shown = remember(moves, query, filters, sort, ctx) { sortMoves(filterMoves(searchMoves(moves, query), filters, ctx), sort, ctx.usage, ctx) }
    // The hint counts what the filters leave, so it matches the list the search runs over.
    val pool = remember(moves, filters, ctx) { if (filters.count == 0) moves.size else filterMoves(moves, filters, ctx).size }
    val controls = PickerControls(
        query, { query = it }, moveSearchHint(pool), filters = filters.count, onFilters = { filtering = true },
        order = sort.label, onOrder = { choosingOrder = true }, columns = { MoveListHeader(Modifier.padding(end = 52.dp)) },
    )
    // B29: the pinned "For this slot" group (this place's move, then the top three used) while nothing is searched or filtered.
    val top = remember(shown, query, filters, ctx) { if (query.isBlank() && filters.count == 0) pinnedMoves(shown, ctx) else emptyList() }
    val sections = remember(shown, top) {
        if (top.isEmpty()) listOf<Pair<String?, List<Move>>>(null to shown)
        else listOf<Pair<String?, List<Move>>>(FOR_THIS_SLOT to top, MORE_MOVES to shown.filter { it !in top })
    }
    val usage = ctx.usage?.takeIf { it.moves.isNotEmpty() }
    SetPickerSheet(
        "Choose move", controls, sections, { it.id }, noMatchText("move", filters.count > 0), onDismiss,
        clear = if (hasMove) "Remove move" to { onPick(null) } else null,
        onClearFilters = if (filters.count > 0) ({ filters = MoveFilters() }) else null,
        note = { header -> if (header == FOR_THIS_SLOT && usage != null) ShareCaption(shareLabel(usage.live, usage.source), Modifier.padding(bottom = 4.dp)) },
        pinned = { CoverageBlock(ctx) },
        footer = { if (usage != null) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) },
    ) { m ->
        MoveOption(m, ctx, m.id in open, doubles, { open = if (m.id in open) open - m.id else open + m.id }) { onPick(m.id) }
    }
    if (choosingOrder) ActionSheet(
        "Order",
        MoveSort.entries.filter { it != MoveSort.USAGE || !ctx.usage?.moves.isNullOrEmpty() }.map { s -> choiceAction(s.label, s == sort) { sortName = s.name } },
        { choosingOrder = false },
    )
    if (filtering) MoveFilterSheet(filters, remember(moves, ctx) { availableMarks(moves, ctx) }, ctx, shown.size, { filters = it }) { filtering = false }
}

/** One row: the move, its details button, then why it fits (and, open, what it does). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveOption(m: Move, ctx: MovePickContext, open: Boolean, doubles: Boolean, onToggle: () -> Unit, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val marks = remember(m, ctx) { moveMarks(m, ctx) }
    val words = remember(marks) { markWords(marks) }
    Column {
        // The details button keeps 48dp; the name gets what is left, and when that is under its floor the numbers drop under it.
        BoxWithConstraints {
            val stacked = moveRowStacked(maxWidth - 48.dp, LocalDensity.current.fontScale)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The name, numbers and marks read as one row to TalkBack; the details button is its own target.
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = onPick.takeIf { marks.inPlace == null }, stacked = stacked)
                if (words.isNotEmpty()) FlowRow(Modifier.padding(start = 44.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    words.forEach { w ->
                        when {
                            w.startsWith("In move") -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                PixelIcon(PixelIcons.check, null, size = Dense.glyph, tint = c.onSurfaceVariant)
                                Text(w, style = t.caption, color = c.onSurfaceVariant)
                            }
                            w.endsWith(SHARE_OF_SETS) && w.first().isDigit() -> Text(w, style = t.numberDense, color = MaterialTheme.pokiColors.value)
                            w.startsWith("Adds ") -> AddsMark(marks.adds, w)
                            w.startsWith("On ") || w.startsWith("Weaker") -> Text(w, style = t.caption, color = c.onSurfaceVariant)
                            else -> Text(w, style = t.caption, color = c.onSurface)
                        }
                    }
                }
            }
            PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, "Details for ${m.name}", onToggle, boxed = false)
        }
        }
        if (open) Column(Modifier.padding(start = 44.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(m.desc, style = t.body, color = c.onSurfaceVariant)
            moveWhat(m, doubles).takeIf { it.isNotEmpty() }?.let { Text(it, style = t.caption, color = c.onSurfaceVariant) }
        }
    }
}

/** "+N" in the success colour, then the types the move newly hits; spoken [spoken] ("Adds Fighting, Poison"). */
@Composable
private fun AddsMark(adds: List<String>, spoken: String) {
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("+${adds.size}", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.pokiColors.success, maxLines = 1)
        // A type hits at most 5 types super-effectively; the count above always says the whole number.
        adds.take(ADDS_ICONS).forEach { TypeIcon(it, size = 16.dp) }
    }
}

private const val ADDS_ICONS = 5
private val COVERAGE_ICON_SIZES = listOf(20.dp, 18.dp, 16.dp)
private val COVERAGE_ICON_GAP = 4.dp

/**
 * What the other places hit super-effectively, pinned over the move list: "Coverage" with its count, then a "Hits hard" line
 * of the covered types and a "Missing" line of the rest, each one line. Every type covered: "Hits all 18 types". Only when
 * another place holds an attack.
 */
@Composable
private fun CoverageBlock(ctx: MovePickContext) {
    if (!showsCoverage(ctx)) return
    val covered = coveredTypes(ctx)
    val hit = ALL_TYPES.filter { it in covered }
    val missing = ALL_TYPES.filter { it !in covered }
    val t = MaterialTheme.pokiType
    val success = MaterialTheme.pokiColors.success
    Column(Modifier.padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("Coverage") {
            PixelText(coverageCount(covered), style = t.numberDense, color = if (missing.isEmpty()) success else MaterialTheme.colorScheme.onSurface, spokenText = coverageCountSpoken(covered))
        }
        Column(Modifier.clearAndSetSemantics { contentDescription = coverageSpoken(covered) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (missing.isEmpty()) Text(COVERS_ALL, style = t.caption, color = success, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else {
                // Both labels take the wider one's width, so the two icon lines start together.
                val measurer = rememberTextMeasurer()
                val labelWidth = with(LocalDensity.current) { listOf("Hits hard", "Missing").maxOf { measurer.measure(it, t.caption).size.width }.toDp() }
                CoverageLine("Hits hard", hit, 1f, labelWidth)
                CoverageLine("Missing", missing, 0.5f, labelWidth)
            }
        }
    }
}

/** One Coverage line: [label], then [types] on one line, shrunk to the floor size and then cut with "+N". */
@Composable
private fun CoverageLine(label: String, types: List<String>, alpha: Float, labelWidth: Dp) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(labelWidth), style = t.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (types.isEmpty()) Text("Nothing yet", Modifier.weight(1f), style = t.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else BoxWithConstraints(Modifier.weight(1f)) {
            val sides = COVERAGE_ICON_SIZES.map { typeIconSide(it) }
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val fit = with(density) {
                iconLineFit(types.size, sides.map { it.roundToPx() }, COVERAGE_ICON_GAP.roundToPx(), constraints.maxWidth, measurer.measure("+${types.size}", t.caption).size.width)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(COVERAGE_ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
                types.take(fit.shown).forEach { TypeIcon(it, Modifier.alpha(alpha), size = COVERAGE_ICON_SIZES[fit.side]) }
                if (fit.shown < types.size) Text("+${types.size - fit.shown}", style = t.caption, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Category, type, marks and kind, with "Clear all" and "Show N moves". The list behind it changes as chips are tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveFilterSheet(f: MoveFilters, marks: List<MoveMark>, ctx: MovePickContext, shown: Int, onChange: (MoveFilters) -> Unit, onDismiss: () -> Unit) {
    var types by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x
    PixelBottomSheet(onDismiss, title = "Filters") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Category", Modifier.semantics { heading() }, style = t.body, color = ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Physical", "Special", "Status").forEach { c -> PixelFilterChip(c, c in f.categories, { onChange(f.copy(categories = f.categories.flip(c))) }) }
            }
            Text("Type", Modifier.semantics { heading() }, style = t.body, color = ink)
            FlowRow {
                PixelFilterChip(if (f.types.isEmpty()) "All types" else "${f.types.size} types", f.types.isNotEmpty(), { types = true }, opensList = true)
            }
            Text("Marks", Modifier.semantics { heading() }, style = t.body, color = ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                marks.forEach { m ->
                    val say = if (m == MoveMark.BOOSTED) AbilityEffects.names[ctx.abilityId]?.let { "Boosted by $it" } else null
                    PixelFilterChip(m.label, m in f.marks, { onChange(f.copy(marks = f.marks.flip(m))) }, if (say != null) Modifier.semantics { contentDescription = say } else Modifier)
                }
            }
            Text("Kind", Modifier.semantics { heading() }, style = t.body, color = ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MOVE_FLAGS.forEach { k -> PixelFilterChip(k.replaceFirstChar(Char::uppercase), k in f.flags, { onChange(f.copy(flags = f.flags.flip(k))) }) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Clear all", { onChange(MoveFilters()) }, style = PixelButtonStyle.Secondary, enabled = f.count > 0)
                PixelButton(if (shown == 1) "Show 1 move" else "Show $shown moves", onDismiss, Modifier.weight(1f), icon = PixelIcons.check)
            }
        }
    }
    if (types) TypePickerSheet(f.types, max = 18) { onChange(f.copy(types = it)); types = false }
}

@Composable
internal fun MovePickerPreview(dark: Boolean, speciesId: String, current: List<String?>) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val d = previewTeamData
        val sp = d.speciesById.getValue(speciesId)
        val ctx = MovePickContext(sp, sp.abilities.slot0, sp.baseStats.atk, sp.baseStats.spa, current.map { it?.let(d.movesById::get) }, 3, emptyList(), null, d.typeChart)
        val moves = d.moves
        val controls = PickerControls("", {}, "Search ${moves.size} moves", filters = 1, order = "Name", columns = { MoveListHeader(Modifier.padding(end = 52.dp)) })
        Column(Modifier.height(640.dp)) {
            PickerSheetBody(controls, listOf<Pair<String?, List<Move>>>(null to moves), { it.id }, "No move matches", pinned = { CoverageBlock(ctx) }) { m ->
                MoveOption(m, ctx, m.id == "fakeout", true, {}) {}
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun MovePickerSmall() = MovePickerPreview(false, "incineroar", listOf("fakeout", "earthquake", null, null))
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun MovePickerSmallDark() = MovePickerPreview(true, "garchomp", listOf("earthquake", "protect", null, null))

/** The move search hint for [count] moves: "Search 12 moves", "Search 1 move". */
internal fun moveSearchHint(count: Int): String = if (count == 1) "Search 1 move" else "Search $count moves"
