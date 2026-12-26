package app.pokihelp.feature.teams.page

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.MoreChip
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.MoveTypeTile
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.teams.brainui.StatusGlyph
import app.pokihelp.feature.teams.previewTeamData
import kotlinx.coroutines.launch
import app.pokihelp.feature.dex.MoveSheet as FullMoveSheet

private val moveFiltersSaver = listSaver<MoveFilters, String>(
    save = { listOf(it.category.orEmpty(), it.target?.name.orEmpty(), it.types.joinToString(","), it.marks.joinToString(",") { m -> m.name }, it.tag?.name.orEmpty()) },
    restore = {
        fun parts(s: String) = s.split(',').filter(String::isNotEmpty)
        MoveFilters(
            it[0].ifEmpty { null }, it[1].ifEmpty { null }?.let(MoveTarget::valueOf), parts(it[2]).toSet(), parts(it[3]).mapTo(HashSet(), MoveMark::valueOf),
            it[4].ifEmpty { null }?.let(MoveTag::valueOf),
        )
    },
)

/** The search field's hint: the count sits by the sort chips, so the hint only says what the field is for. */
internal const val MOVE_SEARCH_HINT = "Search moves"

/**
 * The move picker (wave 4, patterns 4 and 5), the one every team member's move place opens: the team editor's slot editor, the
 * Damage tab's foe set and the My Pokémon build editor. Search and a Filters button that opens an inline panel (Category, Target,
 * Type, More); the count and three sort chips (Most used, Power, Name); the Coverage row; the CHOSEN move pinned with a × that
 * clears the place; then each move with its meta line, its effect and why it fits. A tap picks; a long press opens
 * the full move sheet when [data] is given. A move already in another place can't be picked. [doubles]: spread moves hit both foes.
 */
@Composable
internal fun SetMoveSheet(
    moves: List<Move>, ctx: MovePickContext, onPick: (String?) -> Unit, onDismiss: () -> Unit, doubles: Boolean = true, data: GameData? = null,
) {
    var details by rememberSaveable { mutableStateOf<String?>(null) }
    PixelBottomSheet(onDismiss, title = "Choose move") {
        MovePickerBody(moves, ctx, doubles, onPick, onDetails = if (data != null) ({ m: Move -> details = m.id }) else null)
    }
    val open = details?.let { id -> moves.firstOrNull { it.id == id } ?: ctx.current.firstOrNull { it?.id == id } }
    if (open != null && data != null) FullMoveSheet(open, data, ctx.form) { details = null }
}

/** The sheet's content without the sheet, so a preview can show it. [startOpen] and [startFilters] seed the panel for previews. */
@Composable
internal fun ColumnScope.MovePickerBody(
    moves: List<Move>, ctx: MovePickContext, doubles: Boolean, onPick: (String?) -> Unit, onDetails: ((Move) -> Unit)?,
    startOpen: Boolean = false, startFilters: MoveFilters = MoveFilters(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(defaultMoveSort(ctx.usage).name) }
    var filters by rememberSaveable(stateSaver = moveFiltersSaver) { mutableStateOf(startFilters) }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var coverageOpen by rememberSaveable { mutableStateOf(false) }
    val sorts = moveSorts(ctx.usage)
    val sort = MoveSort.valueOf(sortName).takeIf { it in sorts } ?: defaultMoveSort(ctx.usage)
    val found = remember(moves, query, filters, sort, ctx, doubles) { sortMoves(filterMoves(searchMoves(moves, query), filters, ctx, doubles), sort, ctx.usage) }
    val chosen = chosenMove(ctx)
    val listed = remember(found, chosen) { found.filter { it.id != chosen?.id } }
    val usage = ctx.usage?.takeIf { it.moves.isNotEmpty() }
    val reduced = rememberReducedMotion()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelSearchBar(query, { query = it }, MOVE_SEARCH_HINT, Modifier.weight(1f))
        MoveFiltersButton(filters.count, open) {
            open = !open
            // The panel is the list's first item: bring it into view when it opens.
            if (open) scope.launch { if (reduced) list.scrollToItem(0) else list.animateScrollToItem(0) }
        }
    }
    // No fillMaxHeight: the sheet's own content decides how tall it is.
    LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)) {
        item(key = "move:filters", contentType = "filters") {
            val glide = if (reduced) snap<IntSize>() else tween(Motion.glideMs)
            val fade = if (reduced) snap<Float>() else tween(Motion.glideMs)
            AnimatedVisibility(open, enter = expandVertically(glide) + fadeIn(fade), exit = shrinkVertically(glide) + fadeOut(fade)) {
                MoveFilterPanel(
                    filters, remember(moves) { typesIn(moves) }, remember(moves, ctx) { availableMarks(moves, ctx) }, remember(moves, doubles) { availableTags(moves, doubles) },
                    moveTargets(doubles), ctx,
                ) { filters = it }
            }
        }
        item(key = "move:sort", contentType = "sort") {
            Column {
                MoveSortRow(found.size, sorts, sort) { sortName = it.name }
                if (usage != null) ShareCaption(shareLabel(usage.live, usage.source), Modifier.padding(bottom = 4.dp))
            }
        }
        if (showsCoverage(ctx)) item(key = "move:coverage", contentType = "coverage") { CoverageBlock(ctx, coverageOpen) { coverageOpen = !coverageOpen } }
        item(key = "move:line") { Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline)) }
        if (chosen != null) item(key = "move:chosen", contentType = "chosen") {
            Column(Modifier.padding(top = 8.dp)) {
                SectionLabel(CHOSEN)
                MoveOption(chosen, ctx, doubles, { onPick(chosen.id) }, onDetails?.let { d -> { d(chosen) } }) {
                    PixelIconButton(PixelIcons.close, "Clear move ${ctx.place + 1}", { onPick(null) }, boxed = false)
                }
                PixelDivider()
            }
        }
        items(listed, key = { it.id }, contentType = { "move" }) { m ->
            val inPlace = remember(m, ctx) { moveMarks(m, ctx).inPlace != null }
            // No details button: the row's width goes to its meta line; a long press (TalkBack: the Details action) opens the sheet.
            MoveOption(m, ctx, doubles, if (inPlace) null else ({ onPick(m.id) }), onDetails?.let { d -> { d(m) } }) {}
            PixelDivider()
        }
        if (found.isEmpty()) item(key = "move:empty") {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(noMatchText("move", filters.count > 0), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (filters.count > 0) PixelButton("Clear filters", { filters = MoveFilters() }, style = PixelButtonStyle.Secondary)
            }
        }
        if (usage != null) item(key = "move:footer") { UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) }
    }
}

/**
 * The Filters button: its words with the active count ("Filters · 2") and a chevron that says the panel opens under it. Off, the
 * quiet raised tile; with filters on, the app's one selection look (ink fill, corner notch), never gold. 48 dp tall.
 */
@Composable
private fun MoveFiltersButton(count: Int, open: Boolean, onClick: () -> Unit) {
    val on = count > 0
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.heightIn(min = 48.dp).clearAndSetSemantics {
            contentDescription = if (on) "Filters, $count on" else "Filters"; role = Role.Button
            stateDescription = if (open) "Expanded" else "Collapsed"
            if (on) selected = true
            onClick { onClick(); true }
        },
        shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (on) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = Role.Button,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).heightIn(min = 48.dp).padding(start = 12.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(moveFiltersLabel(count), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
    }
}

/** The count ("52 moves", shrinks first) and the sort chips, one row. The chips are one choice: ink when picked. */
@Composable
private fun MoveSortRow(count: Int, sorts: List<MoveSort>, sort: MoveSort, onSort: (MoveSort) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FitText(moveCountText(count), MaterialTheme.pokiType.body, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LabelGroup(pixel = false) {
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sorts.forEach { s -> PixelFilterChip(s.label, s == sort, { onSort(s) }, role = Role.RadioButton) }
            }
        }
    }
}

/**
 * The inline filter panel: CATEGORY, TARGET (one choice each, All first), TYPE (several; one row of the types this Pokémon learns,
 * "+N" opens them all, picked ones first), MORE (Same type, Priority, Ability boost, Popular, and the tag drop-down, which opens its
 * tags in place), then "Clear" while any filter is on. Every change filters the list under it at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveFilterPanel(
    f: MoveFilters, types: List<String>, marks: List<MoveMark>, tags: List<MoveTag>, targets: List<MoveTarget>, ctx: MovePickContext, onChange: (MoveFilters) -> Unit,
) {
    var allTypes by rememberSaveable { mutableStateOf(false) }
    var tagsOpen by rememberSaveable { mutableStateOf(false) }
    val gap = Arrangement.spacedBy(8.dp)
    fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Category")
        LabelGroup(pixel = false) {
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = gap, verticalArrangement = gap) {
                (listOf<String?>(null) + MOVE_CATEGORIES).forEach { c -> PixelFilterChip(c ?: ALL, f.category == c, { onChange(f.copy(category = c)) }, role = Role.RadioButton) }
            }
        }
        SectionLabel("Target")
        LabelGroup(pixel = false) {
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = gap, verticalArrangement = gap) {
                (listOf<MoveTarget?>(null) + targets).forEach { tg -> PixelFilterChip(tg?.label ?: ALL, f.target == tg, { onChange(f.copy(target = tg)) }, role = Role.RadioButton) }
            }
        }
        if (types.size > 1) {
            SectionLabel("Type")
            // Folded, the picked types come first so a pick is never behind the "+N".
            val shown = if (allTypes) types else types.sortedBy { it !in f.types }
            LabelGroup(listOf(ALL) + types) {
                val chips: @Composable () -> Unit = {
                    PixelFilterChip(ALL, f.types.isEmpty(), { onChange(f.copy(types = emptySet())) }, Modifier.semantics { contentDescription = "All types" })
                    shown.forEach { type ->
                        PixelFilterChip(type, type in f.types, { onChange(f.copy(types = f.types.flip(type))) }, leading = { TypeIcon(type, size = 16.dp, nameOnLongPress = false) })
                    }
                }
                if (allTypes) FlowRow(horizontalArrangement = gap, verticalArrangement = gap) { chips(); MoreChip(null, up = true, spoken = "Show fewer types") { allTypes = false } }
                else OneRowChips(shown.size + 1, { hidden -> "Show $hidden more types" }, { allTypes = true }, chips = chips)
            }
        }
        SectionLabel("More")
        LabelGroup(pixel = false) {
            FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                marks.forEach { m ->
                    val say = if (m == MoveMark.BOOSTED) AbilityEffects.names[ctx.abilityId]?.let { "Boosted by $it" } else null
                    PixelFilterChip(m.label, m in f.marks, { onChange(f.copy(marks = f.marks.flip(m))) }, if (say != null) Modifier.semantics { contentDescription = say } else Modifier)
                }
                if (tags.isNotEmpty()) PixelFilterChip(
                    tagChipLabel(f.tag), f.tag != null, { tagsOpen = !tagsOpen },
                    Modifier.semantics { stateDescription = if (tagsOpen) "Expanded" else "Collapsed" }, opensList = true, role = Role.Button,
                )
            }
            if (tagsOpen) FlowRow(Modifier.selectableGroup(), horizontalArrangement = gap, verticalArrangement = gap) {
                (listOf<MoveTag?>(null) + tags).forEach { tag ->
                    PixelFilterChip(tagChipLabel(tag), f.tag == tag, { onChange(f.copy(tag = tag)); tagsOpen = false }, role = Role.RadioButton)
                }
            }
        }
        if (f.count > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { SheetClearAction("Clear", { onChange(MoveFilters()) }) }
    }
}

private const val ALL = "All"

/**
 * One move (pattern 5), one line each: the type icon, name, category symbol and its share of this Pokémon's sets (or "In move 2"
 * when another place holds it, then it can't be picked); the meta line; the one-line effect; and, when it has any, why it fits
 * (STAB, the ability's boost, the types it adds, teammates with it, a weaker attack stat), cut to one line. TalkBack reads the
 * row as one sentence ([moveRowSpoken]); a long press opens the full move sheet. [trailing]: the CHOSEN block's ×.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoveOption(m: Move, ctx: MovePickContext, doubles: Boolean, onPick: (() -> Unit)?, onDetails: (() -> Unit)?, trailing: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val marks = remember(m, ctx) { moveMarks(m, ctx) }
    val spoken = remember(m, marks, doubles) { moveRowSpoken(m, marks, doubles) }
    val fire = rememberFeedback()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .combinedClickable(
                    onClick = { onPick?.let { fire(Feedback.Tap); it() } },
                    onLongClick = onDetails?.let { d -> { fire(Feedback.LongPress); d() } }, role = Role.Button,
                )
                .clearAndSetSemantics {
                    contentDescription = spoken; role = Role.Button
                    if (onPick != null) onClick("Choose") { onPick(); true } else disabled()
                    if (onDetails != null) onLongClick("Details") { onDetails(); true }
                }
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MoveTypeTile(m.type, Modifier.padding(top = 2.dp), nameOnLongPress = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // One line, never split mid-word: shrink to the caption size, then "…".
                        Text(
                            m.name, Modifier.weight(1f, fill = false), style = t.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.bodyLarge.fontSize, stepSize = 0.5.sp),
                        )
                        MoveCategorySymbol(m.category, nameOnLongPress = false)
                    }
                    when {
                        marks.inPlace != null -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusGlyph(StatusTone.GOOD)
                            Text("In move ${marks.inPlace + 1}", style = t.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                        marks.usage != null -> Text("${Math.round(marks.usage * 100)}%", style = t.numberDense, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
                    }
                }
                FitText(moveMeta(m, doubles), t.caption, color = c.onSurfaceVariant)
                if (m.desc.isNotBlank()) Text(m.desc, style = t.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                FitMarks(marks)
            }
        }
        trailing()
    }
}

/** Why the move fits, on one line: what does not fit is left off (TalkBack still reads every mark in the row's sentence). */
@Composable
private fun FitMarks(marks: MoveMarks) {
    if (!marks.stab && marks.boost == null && marks.adds.isEmpty() && marks.teammates.isEmpty() && !marks.weakerStat) return
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    OneLine(8.dp) {
        if (marks.stab) Text("STAB", style = t.caption, fontWeight = FontWeight.SemiBold, color = c.onSurface, maxLines = 1, softWrap = false)
        marks.boost?.let { Text(it, style = t.caption, color = c.onSurface, maxLines = 1, softWrap = false) }
        if (marks.adds.isNotEmpty()) AddsMark(marks.adds)
        if (marks.teammates.isNotEmpty()) Text("On ${marks.teammates.joinToString(", ")}", style = t.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
        if (marks.weakerStat) Text("Weaker attack stat", style = t.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}

/** Children on one line, in order, [gap] apart; the first that does not fit and all after it are left off. */
@Composable
private fun OneLine(gap: Dp, content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
    val g = gap.roundToPx()
    val loose = Constraints(maxWidth = constraints.maxWidth)
    val placed = mutableListOf<Pair<Placeable, Int>>()
    var x = 0
    for (p in measurables.map { it.measure(loose) }) {
        val at = if (placed.isEmpty()) 0 else x + g
        if (placed.isNotEmpty() && at + p.width > constraints.maxWidth) break
        placed += p to at
        x = at + p.width
    }
    val h = placed.maxOfOrNull { it.first.height } ?: 0
    layout(constraints.maxWidth, h) { placed.forEach { (p, at) -> p.placeRelative(at, (h - p.height) / 2) } }
}

/** "+N" in the success colour, then the types the move newly hits. */
@Composable
private fun AddsMark(adds: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("+${adds.size}", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.pokiColors.success, maxLines = 1)
        // A type hits at most 5 types super-effectively; the count above always says the whole number.
        adds.take(ADDS_ICONS).forEach { TypeIcon(it, size = 16.dp, nameOnLongPress = false) }
    }
}

private const val ADDS_ICONS = 5
private val COVERAGE_ICON_SIZES = listOf(20.dp, 18.dp, 16.dp)
private val COVERAGE_ICON_GAP = 4.dp

/**
 * What the other places hit super-effectively, folded to one row: "COVERAGE 4/18 · Missing" and the missing types' icons (cut with
 * "+N"), with a ▾ that opens the "Hits hard" and "Missing" lines under it. Every type covered: "Hits all 18 types". Only when
 * another place holds an attack.
 */
@Composable
private fun CoverageBlock(ctx: MovePickContext, open: Boolean, onToggle: () -> Unit) {
    val covered = coveredTypes(ctx)
    val hit = ALL_TYPES.filter { it in covered }
    val missing = ALL_TYPES.filter { it !in covered }
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val success = MaterialTheme.pokiColors.success
    Column(Modifier.padding(bottom = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (missing.isEmpty()) Modifier else Modifier.pixelClickable(role = Role.Button, onClick = onToggle))
                .clearAndSetSemantics {
                    contentDescription = "Coverage, ${coverageCountSpoken(covered)}. ${coverageSpoken(covered)}"
                    if (missing.isNotEmpty()) {
                        role = Role.Button
                        stateDescription = if (open) "Expanded" else "Collapsed"
                        onClick { onToggle(); true }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            COVERAGE_CAPS.let { caps -> PixelText(caps, style = t.eyebrowNow(caps), color = ink) }
            Text(coverageCount(covered), style = t.numberDense, color = if (missing.isEmpty()) success else MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
            Box(Modifier.weight(1f)) {
                when {
                    missing.isEmpty() -> Text(COVERS_ALL, style = t.caption, color = success, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    !open -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("· Missing", style = t.caption, color = ink, maxLines = 1, softWrap = false)
                        IconLine(missing, 0.5f, Modifier.weight(1f))
                    }
                }
            }
            if (missing.isNotEmpty()) PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        if (open && missing.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Both labels take the wider one's width, so the two icon lines start together.
            val measurer = rememberTextMeasurer()
            val labelWidth = with(LocalDensity.current) { listOf("Hits hard", "Missing").maxOf { measurer.measure(it, t.caption).size.width }.toDp() }
            CoverageLine("Hits hard", hit, 1f, labelWidth)
            CoverageLine("Missing", missing, 0.5f, labelWidth)
        }
    }
}

private const val COVERAGE_CAPS = "COVERAGE"

/** One Coverage line: [label], then [types] on one line. */
@Composable
private fun CoverageLine(label: String, types: List<String>, alpha: Float, labelWidth: Dp) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(labelWidth), style = t.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (types.isEmpty()) Text("Nothing yet", Modifier.weight(1f), style = t.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else IconLine(types, alpha, Modifier.weight(1f))
    }
}

/** [types] as icons on one line, shrunk to the floor size and then cut with "+N" ([iconLineFit]). */
@Composable
private fun IconLine(types: List<String>, alpha: Float, modifier: Modifier) = BoxWithConstraints(modifier) {
    val t = MaterialTheme.pokiType
    val sides = COVERAGE_ICON_SIZES.map { typeIconSide(it) }
    val measurer = rememberTextMeasurer()
    val fit = with(LocalDensity.current) {
        iconLineFit(types.size, sides.map { it.roundToPx() }, COVERAGE_ICON_GAP.roundToPx(), constraints.maxWidth, measurer.measure("+${types.size}", t.caption).size.width)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(COVERAGE_ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
        types.take(fit.shown).forEach { TypeIcon(it, Modifier.alpha(alpha), size = COVERAGE_ICON_SIZES[fit.side], nameOnLongPress = false) }
        if (fit.shown < types.size) Text("+${types.size - fit.shown}", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}

/** The preview's moves: Incineroar's usual picks, with effect lines in our own words. */
private val previewMoves = listOf(
    Move("fakeout", "Fake Out", "Normal", "Physical", 40, 100, 10, 3, "normal", "First turn out only. Hits first; the target flinches.", listOf("contact")),
    Move("flareblitz", "Flare Blitz", "Fire", "Physical", 120, 100, 15, 0, "normal", "User takes 1/3 of the damage back. 10% burn.", listOf("contact"), recoil = true),
    Move("partingshot", "Parting Shot", "Dark", "Status", 0, 100, 20, 0, "normal", "Lowers foe's Atk and Sp. Atk, then the user switches.", listOf("sound")),
    Move("knockoff", "Knock Off", "Dark", "Physical", 65, 100, 20, 0, "normal", "1.5x damage if the foe holds an item; removes it.", listOf("contact")),
    Move("protect", "Protect", "Normal", "Status", 0, null, 10, 4, "self", "Blocks moves aimed at the user this turn."),
    Move("darkestlariat", "Darkest Lariat", "Dark", "Physical", 85, 100, 10, 0, "normal", "Ignores the target's stat changes.", listOf("contact")),
    Move("uturn", "U-turn", "Bug", "Physical", 70, 100, 20, 0, "normal", "User switches out after it hits.", listOf("contact")),
    Move("heatwave", "Heat Wave", "Fire", "Special", 95, 90, 10, 0, "allAdjacentFoes", "10% chance to burn each foe hit.", listOf("wind")),
    Move("willowisp", "Will-O-Wisp", "Fire", "Status", 0, 85, 15, 0, "normal", "Burns the target."),
)

/** Incineroar with Fake Out in move 1 (the place being chosen for, so CHOSEN) and Flare Blitz in move 2, live shares. */
@Composable
internal fun MovePickerPreview(dark: Boolean, filtersOpen: Boolean = false, filters: MoveFilters = MoveFilters()) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val d = previewTeamData
        val sp = d.speciesById.getValue("incineroar")
        val byId = previewMoves.associateBy { it.id }
        val chart = d.typeChart + mapOf("Fire" to mapOf("Grass" to 2.0, "Ice" to 2.0, "Bug" to 2.0, "Steel" to 2.0), "Dark" to mapOf("Psychic" to 2.0, "Ghost" to 2.0))
        val shares = listOf("fakeout" to 0.98, "flareblitz" to 0.91, "partingshot" to 0.84, "knockoff" to 0.62, "protect" to 0.41, "darkestlariat" to 0.27, "uturn" to 0.18, "willowisp" to 0.06)
        val usage = SlotUsage(shares.map { byId.getValue(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), true, "Battle data · updated 22 Dec 2026", false)
        val ctx = MovePickContext(sp, "intimidate", sp.baseStats.atk, sp.baseStats.spa, listOf(byId["fakeout"], byId["flareblitz"], null, null), 0, emptyList(), usage, chart)
        Column(Modifier.height(if (filtersOpen) 900.dp else 720.dp)) {
            MovePickerBody(previewMoves, ctx, true, {}, onDetails = {}, startOpen = filtersOpen, startFilters = filters)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun MovePickerSmall() = MovePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun MovePickerSmallDark() = MovePickerPreview(true, filtersOpen = true)
