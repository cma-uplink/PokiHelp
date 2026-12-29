package app.pokihelp.feature.teams.page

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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.normalizeForSearch

/** The search over a picker's list: the [query] and its [hint]. */
internal class PickerControls(val query: String, val onQuery: (String) -> Unit, val hint: String)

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
    clear: Pair<String, () -> Unit>? = null, onClearFilters: (() -> Unit)? = null, top: (@Composable ColumnScope.() -> Unit)? = null, note: @Composable (String) -> Unit = {},
    pinned: @Composable ColumnScope.() -> Unit = {}, footer: @Composable ColumnScope.() -> Unit = {}, filters: @Composable ColumnScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) = PickerDialog(
    title, onDismiss, actions = clear?.let { (label, action) -> { SheetClearAction(label, action) } },
) { PickerSheetBody(controls, sections, key, empty, onClearFilters = onClearFilters, top = top, note = note, pinned = pinned, footer = footer, filters = filters, row = row) }

/** The Filters button's words: "Filters", or with the count once some are on ("Filters 2"). */
internal fun filtersLabel(count: Int): String = if (count == 0) "Filters" else "Filters $count"

/**
 * The pickers' Filters button beside the search: its words and an arrow, up while the filters stand [open] under it. Ink with the corner
 * notch while they are open or any is on; 48dp tall like the search.
 */
@Composable
internal fun FiltersButton(count: Int, open: Boolean, onClick: () -> Unit) {
    val on = count > 0 || open
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.heightIn(min = 48.dp).clearAndSetSemantics {
            contentDescription = if (count > 0) "Filters, $count on" else "Filters"; role = Role.Button
            stateDescription = if (open) "Expanded" else "Collapsed"
            onClick { onClick(); true }
        },
        shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (on) pick.content else MaterialTheme.colorScheme.onSurface,
        border = if (on) pick.fill else MaterialTheme.colorScheme.outline, shadow = 2.dp, onClick = onClick, role = Role.Button,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(filtersLabel(count), style = MaterialTheme.pokiType.label, maxLines = 1, softWrap = false)
            PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown)
        }
    }
}

/** The sheet's content without the sheet, so a preview can show it. */
@Composable
internal fun <T> ColumnScope.PickerSheetBody(
    controls: PickerControls, sections: List<Pair<String?, List<T>>>, key: (T) -> String, empty: String,
    onClearFilters: (() -> Unit)? = null, top: (@Composable ColumnScope.() -> Unit)? = null, note: @Composable (String) -> Unit = {},
    pinned: @Composable ColumnScope.() -> Unit = {}, footer: @Composable ColumnScope.() -> Unit = {}, filters: @Composable ColumnScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val list = rememberLazyListState()
    var topPx by remember { mutableIntStateOf(0) } // [top] may draw nothing: then the second item is the first one in sight
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemScrollOffset > 0 || list.firstVisibleItemIndex > (if (topPx == 0) 1 else 0) } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        PixelSearchBar(controls.query, controls.onQuery, controls.hint)
        filters()
    }
    Column(Modifier.padding(horizontal = 16.dp), content = pinned)
    // No fillMaxHeight: the card's own content decides how tall it is (up to its cap, then the list scrolls).
    // Once the list moves under what is pinned, a line says so.
    val line = Modifier.drawWithContent { drawContent(); if (scrolled) drawRect(c.outline, size = Size(size.width, 1.dp.toPx())) }
    LazyColumn(Modifier.fillMaxWidth().then(line).hideKeyboardOnDrag(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        if (top != null && normalizeForSearch(controls.query).isEmpty()) item(key = "picker:top") { Column(Modifier.heightIn(min = 1.dp).onSizeChanged { topPx = it.height }, content = top) } // never 0 high, or the list would count as scrolled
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
