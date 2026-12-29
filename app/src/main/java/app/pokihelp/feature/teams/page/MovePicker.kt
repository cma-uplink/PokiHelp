package app.pokihelp.feature.teams.page

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.art.CategoryBadge
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TYPE_ICON_32
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.MOVE_CATEGORY_SYMBOL
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.dex.MoveSheet as FullMoveSheet
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.teams.previewTeamData
import kotlinx.coroutines.launch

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
 * The move picker (T13) every move place opens: the slot editor, the Damage tab's foe set and the My Pokémon build editor. Search and Filters
 * on one line, the count with its order, what the other moves cover, the chosen move in ink with its ✕, then each move with its facts and
 * effect. A tap picks; a move in another place changes places with this one through [onSwap] (a locked one can't); a long press opens the
 * full move sheet when [data] is given. [doubles]: spread moves hit both foes.
 */
@Composable
internal fun SetMoveSheet(
    moves: List<Move>, ctx: MovePickContext, onPick: (String?) -> Unit, onDismiss: () -> Unit, doubles: Boolean = true, data: GameData? = null, onSwap: ((from: Int) -> Unit)? = null,
) {
    var details by rememberSaveable { mutableStateOf<String?>(null) }
    PickerDialog("Choose move", onDismiss) {
        MovePickerBody(moves, ctx, doubles, onPick, onDetails = if (data != null) ({ m: Move -> details = m.id }) else null, onSwap = onSwap)
    }
    val open = details?.let { id -> moves.firstOrNull { it.id == id } ?: ctx.current.firstOrNull { it?.id == id } }
    val dont = LocalDontSuggest.current
    if (open != null && data != null) FullMoveSheet(
        open, data, ctx.form,
        action = dont?.let { d -> { PixelButton(DONT_SUGGEST, { details = null; d.ask(listOf(BlockTarget(BlockKind.MOVE, open.id, open.name))) }, style = PixelButtonStyle.Secondary, spokenText = "Don't suggest ${open.name}") } },
    ) { details = null }
}

/** The sheet's content without the sheet, so a preview can show it. [startOpen], [startFilters] and [startCoverage] say what stands open there. */
@Composable
internal fun ColumnScope.MovePickerBody(
    moves: List<Move>, ctx: MovePickContext, doubles: Boolean, onPick: (String?) -> Unit, onDetails: ((Move) -> Unit)?,
    startOpen: Boolean = false, startFilters: MoveFilters = MoveFilters(), startCoverage: Boolean = false, onSwap: ((Int) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(defaultMoveSort(ctx.usage).name) }
    var filters by rememberSaveable(stateSaver = moveFiltersSaver) { mutableStateOf(startFilters) }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var coverageOpen by rememberSaveable { mutableStateOf(startCoverage) }
    val sorts = moveSorts(ctx.usage)
    val sort = MoveSort.valueOf(sortName).takeIf { it in sorts } ?: defaultMoveSort(ctx.usage)
    val found = remember(moves, query, filters, sort, ctx, doubles) { sortMoves(filterMoves(searchMoves(moves, query), filters, ctx, doubles), sort, ctx.usage) }
    val chosen = chosenMove(ctx)
    val listed = remember(found, chosen) { found.filter { it.id != chosen?.id } }
    val usage = ctx.usage?.takeIf { it.moves.isNotEmpty() }
    val reduced = rememberReducedMotion()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val filtered = filters.count > 0
    val hint = if (isLargeText() || filtered) "Search" else MOVE_SEARCH_HINT
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(if (filtered) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelSearchBar(query, { query = it }, hint, Modifier.weight(1f))
        // Owner rule (no wasted space): "Clear" sits by the Filters button while any filter is on, never on a line of its own.
        if (filtered) TextLink("Clear", { filters = MoveFilters() }, spoken = CLEAR_FILTERS)
        FiltersButton(filters.count, open) {
            open = !open
            // The panel is the list's first item: bring it into view when it opens.
            if (open) scope.launch { if (reduced) list.scrollToItem(0) else list.animateScrollToItem(0) }
        }
    }
    // No fillMaxHeight: the sheet's own content decides how tall it is.
    LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        item(key = "move:filters", contentType = "filters") {
            val glide = if (reduced) snap<IntSize>() else tween(Motion.glideMs)
            val fade = if (reduced) snap<Float>() else tween(Motion.glideMs)
            AnimatedVisibility(open, enter = expandVertically(glide) + fadeIn(fade), exit = shrinkVertically(glide) + fadeOut(fade)) {
                Column {
                    MoveFilterPanel(
                        filters, remember(moves) { typesIn(moves) }, remember(moves, ctx) { availableMarks(moves, ctx) }, remember(moves, doubles) { availableTags(moves, doubles) },
                        moveTargets(doubles), ctx,
                    ) { filters = it }
                    PixelDivider()
                }
            }
        }
        item(key = "move:sort", contentType = "sort") { MoveSortRow(if (open) listed.size else found.size, sorts, sort) { sortName = it.name } }
        // The filtered list starts right under its count: what is chosen and covered comes back when the filters go.
        if (!open && showsCoverage(ctx)) item(key = "move:coverage", contentType = "coverage") {
            PixelDivider()
            CoverageBlock(ctx, coverageOpen) { coverageOpen = !coverageOpen }
        }
        if (!open && chosen != null) item(key = "move:chosen", contentType = "chosen") {
            PixelDivider()
            SectionLabel(CHOSEN, Modifier.padding(top = 4.dp), trailing = usage?.let { { ShareCaption(shareLabel(it.live, it.source)) } })
            MoveOption(chosen, ctx, doubles, null, onDetails?.let { d -> { d(chosen) } }, onClear = { onPick(null) })
        }
        // A share always has its source in sight, also while searching and with no move chosen yet.
        if ((open || chosen == null) && usage != null && listed.isNotEmpty()) item(key = "move:share", contentType = "share") { ShareCaption(shareLabel(usage.live, usage.source), Modifier.padding(vertical = 4.dp)) }
        items(listed, key = { it.id }, contentType = { "move" }) { m ->
            val place = remember(m, ctx) { moveMarks(m, ctx).inPlace }
            val pick: (() -> Unit)? = if (place == null) ({ onPick(m.id) }) else onSwap?.takeIf { place !in ctx.keep }?.let { swap -> { swap(place) } }
            MoveOption(m, ctx, doubles, pick, onDetails?.let { d -> { d(m) } })
            if (m !== listed.last()) PixelDivider()
        }
        if (found.isEmpty()) item(key = "move:empty") {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(noMatchText("move", filtered), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (filtered) PixelButton("Clear filters", { filters = MoveFilters() }, style = PixelButtonStyle.Secondary)
            }
        }
        if (usage != null) item(key = "move:footer") {
            UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 12.dp))
        }
    }
}

/** The count ("52 moves") and the order: three small chips in one choice, or with large text one button that opens the same three as a list. */
@Composable
private fun MoveSortRow(count: Int, sorts: List<MoveSort>, sort: MoveSort, onSort: (MoveSort) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FitText(moveCountText(count), MaterialTheme.pokiType.body, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isLargeText()) PixelButton(sort.label, { choosing = true }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, pad = 10.dp, opensList = true, maxLines = 1, spokenText = "Order by ${sort.label}")
        else LabelGroup(pixel = false) {
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sorts.forEach { s -> PixelFilterChip(s.label, s == sort, { onSort(s) }, role = Role.RadioButton, pad = 10.dp) }
            }
        }
    }
    if (choosing) PickerDialog("Order", { choosing = false }) { ChoiceListBody(sorts, sort, { it.label }) { onSort(it); choosing = false } }
}

internal const val CLEAR_FILTERS = "Clear filters"

/** The panel's row labels, in order. */
internal val MOVE_FILTER_ROWS = listOf("Category", "Target", "Type", "More")

/** The width of the panel's label column, its gap included. */
private val MOVE_FILTER_LABEL = 58.dp

/**
 * The inline filter panel (owner rule, 2026-12-26: no wasted space): four one-line rows of small chips, each with its short label at
 * the start, as many chips as fit and then "+N ▾" for a pop-up with the rest, never wrapped or scrolled sideways. Category and Target are one choice each, Type and the marks several; the tags
 * (Contact, Sound, Spread …) end the More row, one at a time. Nothing picked in a row means all of it; a tap on a picked chip clears
 * it. "Clear" is by the Filters button. Every change filters the list under it at once.
 */
@Composable
private fun MoveFilterPanel(
    f: MoveFilters, types: List<String>, marks: List<MoveMark>, tags: List<MoveTag>, targets: List<MoveTarget>, ctx: MovePickContext, onChange: (MoveFilters) -> Unit,
) {
    fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x
    val w = maxOf(MOVE_FILTER_LABEL, filterLabelWidth(MOVE_FILTER_ROWS)) // 52 in the drawing, more with large text
    Column(Modifier.fillMaxWidth()) {
        LabelGroup(pixel = false) {
            CompactFilterRow(
                MOVE_FILTER_ROWS[0],
                MOVE_CATEGORIES.map { c ->
                    FilterOption(c, f.category == c, { onChange(f.copy(category = if (f.category == c) null else c)) }, leading = { MoveCategorySymbol(c, nameOnLongPress = false) })
                },
                labelWidth = w, single = true, chipPad = 8.dp, chipGap = 6.dp, pickedFirst = true,
            )
            CompactFilterRow(
                MOVE_FILTER_ROWS[1], targets.map { tg -> FilterOption(tg.label, f.target == tg, { onChange(f.copy(target = if (f.target == tg) null else tg)) }) },
                labelWidth = w, single = true, chipPad = 8.dp, chipGap = 6.dp, pickedFirst = true,
            )
        }
        if (types.size > 1) LabelGroup(types) {
            CompactFilterRow(
                MOVE_FILTER_ROWS[2],
                types.map { type -> FilterOption(type, type in f.types, { onChange(f.copy(types = f.types.flip(type))) }, leading = { TypeIcon(type, size = 16.dp, nameOnLongPress = false) }) },
                labelWidth = w, chipPad = 8.dp, chipGap = 6.dp, pickedFirst = true, title = "Types", onClear = { onChange(f.copy(types = emptySet())) },
            )
        }
        LabelGroup(pixel = false) {
            val more = marks.map { m ->
                val say = if (m == MoveMark.BOOSTED) AbilityEffects.names[ctx.abilityId]?.let { "Boosted by $it" } else m.spoken.takeIf { it != m.label }
                FilterOption(m.label, m in f.marks, { onChange(f.copy(marks = f.marks.flip(m))) }, spoken = say)
            } + tags.map { tag -> FilterOption(tag.label, f.tag == tag, { onChange(f.copy(tag = if (f.tag == tag) null else tag)) }) }
            CompactFilterRow(MOVE_FILTER_ROWS[3], more, labelWidth = w, chipPad = 8.dp, chipGap = 6.dp, pickedFirst = true, onClear = { onChange(f.copy(marks = emptySet(), tag = null)) })
        }
    }
}

/** A move's type icon in the picker. */
private val MOVE_ICON = TYPE_ICON_32

/**
 * One move (T13), at least 60dp: its type icon, name, category, STAB and the types it would add, its share of this Pokémon's sets (or "In
 * move 2" when another place holds it), one line of facts and one of its effect. With large text the effect takes two lines and the tags a
 * line of their own. TalkBack reads the row as one sentence ([moveRowSpoken]); a long press opens the full move sheet. [onClear]: this is the
 * chosen move, in ink, and its ✕ empties the place.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoveOption(m: Move, ctx: MovePickContext, doubles: Boolean, onPick: (() -> Unit)?, onDetails: (() -> Unit)?, onClear: (() -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    val marks = remember(m, ctx) { moveMarks(m, ctx) }
    val spoken = remember(m, marks, doubles) { moveRowSpoken(m, marks, doubles) }
    val fire = rememberFeedback()
    val large = isLargeText()
    val chosen = onClear != null
    val body: @Composable ColumnScope.(Color) -> Unit = { soft ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                CategoryBadge(m.category, size = MOVE_CATEGORY_SYMBOL)
                if (!large && !chosen) FitTags(marks)
            }
            MoveShare(marks, ctx.keep, chosen)
        }
        Text(moveFacts(m, marks, doubles, target = !chosen), style = t.caption, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (m.desc.isNotBlank()) Text(m.desc.trim().trimEnd('.'), style = t.caption, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (large && !chosen) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { FitTags(marks) }
    }
    if (onClear != null) SelectedRow(
        spoken, if (onDetails != null) Modifier.longPressAction("Details", onDetails) else Modifier, onClear = onClear, clearSpoken = "Remove ${m.name}",
        padding = PaddingValues(start = 8.dp, top = 7.dp, end = 4.dp, bottom = 7.dp), gap = 8.dp, lineGap = 1.dp, leading = { TypeIcon(m.type, size = MOVE_ICON, nameOnLongPress = false) },
    ) { body(LocalContentColor.current) }
    else Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .combinedClickable(
                onClick = { onPick?.let { fire(Feedback.Tap); it() } },
                onLongClick = onDetails?.let { d -> { fire(Feedback.LongPress); d() } }, role = Role.Button,
            )
            .clearAndSetSemantics {
                contentDescription = spoken; role = Role.Button
                if (onPick != null) onClick(if (marks.inPlace != null) "Swap places" else "Choose") { onPick(); true } else disabled()
                if (onDetails != null) onLongClick("Details") { onDetails(); true }
            }
            .padding(top = 6.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeIcon(m.type, size = MOVE_ICON, nameOnLongPress = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { body(MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The end of a move's first line: "✓ In move 2" (a lock when that place is locked), its share of this Pokémon's sets, or nothing. */
@Composable
private fun MoveShare(marks: MoveMarks, keep: Set<Int>, chosen: Boolean) {
    val t = MaterialTheme.pokiType
    val place = marks.inPlace
    if (place != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val good = MaterialTheme.pokiColors.success
        PixelGlyph(if (place in keep) Glyphs.lock else Glyphs.check, tint = good)
        Text("In move ${place + 1}", style = t.label, color = good, maxLines = 1, softWrap = false)
    } else marks.usage?.let {
        Text("${sharePercent(it)}%", style = t.numberDense, fontWeight = FontWeight.SemiBold, color = if (chosen) LocalContentColor.current else MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
    }
}

/** What a move brings: STAB, and how many types it would add to what the set hits hard, with their icons. */
@Composable
private fun FitTags(marks: MoveMarks) {
    if (marks.stab) MiniTag("STAB", dense = true)
    if (marks.adds.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("+${marks.adds.size}", style = MaterialTheme.pokiType.label, color = MaterialTheme.pokiColors.success, maxLines = 1, softWrap = false)
        marks.adds.take(ADDS_ICONS).forEach { TypeIcon(it, size = 16.dp, nameOnLongPress = false) }
    }
}

/** How many of the added types show as icons; the count before them always says the whole number. */
private const val ADDS_ICONS = 3
/** How many missing types show in the closed coverage line. */
private const val MISSING_ICONS = 4

/**
 * What the other places hit super-effectively, on one line: "4/18 · Missing" with the first missing types and "+10". Open (T13b), all 18
 * types stand under it in three columns, a ✓ at each one hit. Every type covered: "Hits all 18 types". Only when another place holds an attack.
 */
@Composable
private fun CoverageBlock(ctx: MovePickContext, open: Boolean, onToggle: () -> Unit) {
    val covered = coveredTypes(ctx)
    val missing = ALL_TYPES.filter { it !in covered }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val good = MaterialTheme.pokiColors.success
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onToggle).clearAndSetSemantics {
            contentDescription = "Coverage, ${coverageCountSpoken(covered)}. ${coverageSpoken(covered)}"
            role = Role.Button
            stateDescription = if (open) "Expanded" else "Collapsed"
            onClick { onToggle(); true }
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(coverageCount(covered), style = t.cardTitle, color = if (missing.isEmpty()) good else Color.Unspecified, maxLines = 1, softWrap = false)
        if (missing.isEmpty()) Text(COVERS_ALL, Modifier.weight(1f), style = t.body, color = good, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else {
            Text("· Missing", style = t.body, color = soft, maxLines = 1, softWrap = false)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                missing.take(MISSING_ICONS).forEach { TypeIcon(it, size = 16.dp, nameOnLongPress = false) }
                if (missing.size > MISSING_ICONS) Text("+${missing.size - MISSING_ICONS}", style = t.caption, color = soft, maxLines = 1, softWrap = false)
            }
        }
        PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
    }
    if (open) Column(Modifier.padding(bottom = 8.dp).clearAndSetSemantics {}) {
        ALL_TYPES.chunked(3).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { type ->
                    val hit = type in covered
                    Row(Modifier.weight(1f).heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TypeIcon(type, size = 16.dp, nameOnLongPress = false)
                        Text(type, Modifier.weight(1f), style = t.body, color = if (hit) Color.Unspecified else soft, maxLines = 1, softWrap = false)
                        if (hit) PixelGlyph(Glyphs.check, tint = good)
                    }
                }
            }
        }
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
internal fun MovePickerPreview(dark: Boolean, filtersOpen: Boolean = false, filters: MoveFilters = MoveFilters(), coverageOpen: Boolean = false) = PickerDialogPreview("Choose move", dark) {
    run {
        val d = previewTeamData
        val sp = d.speciesById.getValue("incineroar")
        val byId = previewMoves.associateBy { it.id }
        val chart = d.typeChart + mapOf("Fire" to mapOf("Grass" to 2.0, "Ice" to 2.0, "Bug" to 2.0, "Steel" to 2.0), "Dark" to mapOf("Psychic" to 2.0, "Ghost" to 2.0))
        val shares = listOf("fakeout" to 0.98, "flareblitz" to 0.91, "partingshot" to 0.84, "knockoff" to 0.62, "protect" to 0.41, "darkestlariat" to 0.27, "uturn" to 0.18, "willowisp" to 0.06)
        val usage = SlotUsage(shares.map { byId.getValue(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), true, "Battle data · updated 22 Dec 2026", false)
        val ctx = MovePickContext(sp, "intimidate", sp.baseStats.atk, sp.baseStats.spa, listOf(byId["fakeout"], byId["flareblitz"], null, null), 0, emptyList(), usage, chart)
        MovePickerBody(previewMoves, ctx, true, {}, onDetails = {}, startOpen = filtersOpen, startFilters = filters, startCoverage = coverageOpen)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f) @Composable private fun MovePickerSmall() = MovePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun MovePickerSmallDark() = MovePickerPreview(true, filtersOpen = true)
