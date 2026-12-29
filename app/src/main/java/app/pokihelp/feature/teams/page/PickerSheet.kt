package app.pokihelp.feature.teams.page

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.normalizeForSearch

/**
 * The controls over a picker's list: the search ([query], [hint]), a Filters button when [filters] is not null (its number on),
 * and an Order row when [order] is not null (the sort's name; [columns] draws the column heads at its end).
 */
internal class PickerControls(
    val query: String, val onQuery: (String) -> Unit, val hint: String, val filters: Int? = null, val onFilters: () -> Unit = {},
    val order: String? = null, val onOrder: () -> Unit = {}, val columns: (@Composable () -> Unit)? = null,
)

/**
 * The frame of the team editor's pickers (html 137, 137b): search and Filters on one row, the Order row (hidden while the list is
 * scrolled), an optional clear action, then the list in [sections] under their headers. [top] shows first while the query is blank; [note] sits at the end of a section's header line.
 * [pinned] sits between the controls and the list and stays in view while the list scrolls.
 * [footer] ends the list: where its numbers come from, once per picker (A4/A8). [filters] sits under the search: one compact
 * filter row (the item picker's categories).
 */
@Composable
internal fun <T> SetPickerSheet(
    title: String, controls: PickerControls, sections: List<Pair<String?, List<T>>>, key: (T) -> String, empty: String, onDismiss: () -> Unit,
    clear: Pair<String, () -> Unit>? = null, onClearFilters: (() -> Unit)? = null, top: @Composable ColumnScope.() -> Unit = {}, note: @Composable (String) -> Unit = {},
    pinned: @Composable ColumnScope.() -> Unit = {}, footer: @Composable ColumnScope.() -> Unit = {}, filters: @Composable ColumnScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) = PickerDialog(
    title, onDismiss, actions = clear?.let { (label, action) -> { SheetClearAction(label, action) } },
) { PickerSheetBody(controls, sections, key, empty, onClearFilters = onClearFilters, top = top, note = note, pinned = pinned, footer = footer, filters = filters, row = row) }

/** The Filters button's words: "Filters", or with the count once some are on ("Filters: 2"). */
internal fun filtersLabel(count: Int): String = if (count == 0) "Filters" else "Filters: $count"

/**
 * The pickers' Filters button (wave 3, item 9): the sliders glyph and [filtersLabel]. Off, the quiet secondary tile; with filters on,
 * the app's one selection look (ink fill, corner notch), never gold: gold stays with the screen's one main action. 48 dp tall.
 */
@Composable
internal fun PickerFiltersButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val on = count > 0
    val pick = MaterialTheme.selection
    val label = filtersLabel(count)
    PixelSurface(
        modifier.heightIn(min = 48.dp).clearAndSetSemantics {
            contentDescription = if (on) "Filters, $count on" else "Add a filter"; role = Role.Button; if (on) selected = true
            onClick { onClick(); true }
        },
        shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (on) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = Role.Button,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).heightIn(min = 48.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.settings, null)
            Text(label, style = MaterialTheme.pokiType.body, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** The sheet's content without the sheet, so a preview can show it. */
@Composable
internal fun <T> ColumnScope.PickerSheetBody(
    controls: PickerControls, sections: List<Pair<String?, List<T>>>, key: (T) -> String, empty: String,
    onClearFilters: (() -> Unit)? = null, top: @Composable ColumnScope.() -> Unit = {}, note: @Composable (String) -> Unit = {},
    pinned: @Composable ColumnScope.() -> Unit = {}, footer: @Composable ColumnScope.() -> Unit = {}, filters: @Composable ColumnScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val reduced = rememberReducedMotion()
    val list = rememberLazyListState()
    val atTop by remember(list) { derivedStateOf { list.firstVisibleItemIndex == 0 } }
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelSearchBar(controls.query, controls.onQuery, controls.hint, Modifier.weight(1f))
            controls.filters?.let { n -> PickerFiltersButton(n, controls.onFilters) }
        }
        filters()
        controls.order?.let { order ->
            val glide = if (reduced) snap() else tween<androidx.compose.ui.unit.IntSize>(Motion.glideMs)
            AnimatedVisibility(
                atTop, enter = expandVertically(glide) + fadeIn(if (reduced) snap() else tween(Motion.glideMs)),
                exit = shrinkVertically(glide) + fadeOut(if (reduced) snap() else tween(Motion.glideMs)),
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Order", style = t.body, color = c.onSurfaceVariant)
                    Row(
                        Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = controls.onOrder).semantics { contentDescription = "Order by $order" },
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(order, style = t.body, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        PixelIcon(PixelIcons.chevronDown, null)
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { controls.columns?.invoke() }
                }
            }
        }
    }
    Column(Modifier.padding(horizontal = 16.dp), content = pinned)
    // No fillMaxHeight: the card's own content decides how tall it is (up to its cap, then the list scrolls).
    // Once the list moves under what is pinned, a line says so.
    val line = Modifier.drawWithContent { drawContent(); if (scrolled) drawRect(c.outline, size = Size(size.width, 1.dp.toPx())) }
    LazyColumn(Modifier.fillMaxWidth().then(line).hideKeyboardOnDrag(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        if (normalizeForSearch(controls.query).isEmpty()) item(key = "picker:top") { Column(Modifier.heightIn(min = 1.dp), content = top) } // never 0 high, or the list would count as scrolled
        sections.forEach { (header, rows) ->
            if (header != null && rows.isNotEmpty()) item(key = "header:$header") { SectionLabel(header, Modifier.padding(top = 12.dp), trailing = { note(header) }) }
            itemsIndexed(rows, key = { _, it -> key(it) }) { i, it -> row(it); if (i < rows.lastIndex) PixelDivider() }
        }
        if (sections.all { it.second.isEmpty() }) item(key = "picker:empty") {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(empty, style = t.body, color = c.onSurfaceVariant)
                onClearFilters?.let { PixelButton("Clear filters", it, style = PixelButtonStyle.Secondary) }
            }
        }
        item(key = "picker:footer") { Column(content = footer) }
    }
}
