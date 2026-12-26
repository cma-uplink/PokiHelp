package app.pokihelp.feature.teams

import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusName
import app.pokihelp.feature.teams.brainui.StatusGlyph
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.art.ItemArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.bestContrast
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.keepParensTogether
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName

/** Search-as-you-type over [items] by name; the whole list when the query is blank. */
internal fun <T> filterByName(items: List<T>, query: String, name: (T) -> String): List<T> {
    return if (normalizeForSearch(query).isEmpty()) items else rankByName(items, query, items.size, name)
}

/** Twelve rows or fewer (the calc's five items) fit without help: one flat list, no search bar, no section headers. */
internal fun isShortPicker(size: Int) = size <= 12

/** The sheet's rows: under [group]'s headers when the list is long and the search empty, else one list ranked by [query]. */
internal fun <T> pickSections(
    items: List<T>, query: String, name: (T) -> String, group: ((List<T>) -> List<Pair<String, List<T>>>)?,
): List<Pair<String?, List<T>>> =
    if (group != null && !isShortPicker(items.size) && normalizeForSearch(query).isEmpty()) group(items)
    else listOf(null to filterByName(items, query, name))

/**
 * Full-height pick-one sheet: title, optional search, optional [clear] action, then the rows ([pickSections]). A short list
 * ([isShortPicker]) gets no search bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> PickSheet(
    title: String, items: List<T>, key: (T) -> String, name: (T) -> String, onDismiss: () -> Unit,
    searchHint: String? = null, clear: Pair<String, () -> Unit>? = null,
    group: ((List<T>) -> List<Pair<String, List<T>>>)? = null, top: @Composable ColumnScope.() -> Unit = {},
    row: @Composable (T) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val sections = remember(items, query) { pickSections(items, query, name, group) }
    // Full height from the start so the results stay visible above the keyboard.
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
                clear?.let { (label, action) -> SheetClearAction(label, action) }
            }
            if (searchHint != null && !isShortPicker(items.size)) PixelSearchBar(query, { query = it }, searchHint)
        }
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            // Suggestions above the list, hidden while searching (spec 8.4).
            if (normalizeForSearch(query).isEmpty()) item(key = "picker:top") { Column(content = top) }
            sections.forEach { (header, list) ->
                if (header != null) item(key = "header:$header") { SectionHeader(header, Modifier.padding(top = 16.dp)) }
                items(list, key = key) { row(it); PixelDivider() }
            }
        }
    }
}

@Composable
internal fun MoveSheet(moves: List<Move>, hasMove: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit) =
    PickSheet(
        "Choose move", moves, { it.id }, { it.name }, onDismiss, searchHint = "Search ${moves.size} moves",
        clear = if (hasMove) "Remove move" to { onPick(null) } else null,
    ) { m -> MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onPick(m.id) }) }

/**
 * Shared by the team editor and the calc. [current] gets the selected look; [megaTypes] colours the Mega Stones;
 * [notInChampions] items are listed last, greyed out and can't be picked.
 */
@Composable
internal fun ItemSheet(
    items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, onPick: (String?) -> Unit, onDismiss: () -> Unit,
    notInChampions: Set<String> = emptySet(),
    suggested: @Composable ColumnScope.() -> Unit = {}, // the team brain's picks (H9), above the list while the search is empty
) = PickSheet(
    "Choose item", remember(items, notInChampions) { items.sortedBy { it.id in notInChampions } }, { it.id }, { it.name }, onDismiss,
    searchHint = "Search ${items.size} items",
    clear = if (current != null) "No item" to { onPick(null) } else null, group = { itemSections(it, megaTypes.keys) }, top = suggested,
) { item ->
    val available = item.id !in notInChampions
    PickRow(item.id == current, { onPick(item.id) }, enabled = available, leading = { ItemTile(item.id, megaTypes[item.id], Modifier.alpha(if (available) 1f else 0.4f)) }) { muted ->
        Text(item.name, style = MaterialTheme.pokiType.cardTitle, color = if (available) Color.Unspecified else muted)
        if (!available) NotInChampionsNote(muted)
        // The whole description wraps: it is how the player tells items apart.
        if (item.desc.isNotEmpty()) Text(item.desc, style = MaterialTheme.pokiType.body, color = muted)
    }
}

/** Abilities in [abilities] first, then the rest by name, with the ones Champions lacks last of all. */
internal fun abilitySections(all: List<Ability>, own: List<Ability>): List<Pair<String, List<Ability>>> {
    val ids = own.mapTo(HashSet()) { it.id }
    val rest = all.filter { it.id !in ids }.sortedWith(compareBy({ !it.champions }, { it.name }))
    return listOf("Its abilities" to own, "Other abilities" to rest).filter { it.second.isNotEmpty() }
}

/**
 * The calc's ability picker: [own] (the species' abilities) first, then every other one. Abilities Champions does not have yet
 * are greyed and labelled but can still be picked, so the player can try them knowing they can't use them in game.
 */
@Composable
internal fun AbilitySheet(all: List<Ability>, own: List<Ability>, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val sections = remember(all, own) { abilitySections(all, own) }
    PickSheet(
        "Choose ability", sections.flatMap { it.second }, { it.id }, { it.name }, onDismiss, searchHint = "Search ${all.size} abilities",
        group = { sections },
    ) { a ->
        PickRow(a.id == current, { onPick(a.id) }) { muted ->
            Text(a.name, style = MaterialTheme.pokiType.cardTitle, color = if (a.champions) Color.Unspecified else muted)
            if (!a.champions) NotInChampionsNote(muted)
            if (a.desc.isNotEmpty()) Text(a.desc, style = MaterialTheme.pokiType.body, color = muted)
        }
    }
}

/** Cross icon and "Not in Champions yet": the mark on items and abilities the game does not have. */
@Composable
internal fun NotInChampionsNote(colour: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier, text: String = "Not in Champions yet") =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.cross, null, tint = colour)
        Text(text, style = MaterialTheme.pokiType.body, color = colour)
    }

/** "Ability  Multiscale ▾"; a greyed name when Champions does not have it. */
@Composable
internal fun AbilityField(ability: Ability, onClick: () -> Unit, modifier: Modifier = Modifier) =
    PickerFrame("Ability", onClick, modifier) { colour ->
        Column {
            Text(ability.name, style = MaterialTheme.pokiType.body, color = if (ability.champions) colour else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!ability.champions) NotInChampionsNote()
        }
    }

/**
 * Shared by the team editor and the calc: natures by the stat they raise, each with its stat change and a plain hint. The four
 * Champions lacks are listed last, greyed with the items' "Not in Champions yet" mark, and can't be picked.
 */
@Composable
internal fun NatureSheet(current: Nature, onPick: (Nature) -> Unit, onDismiss: () -> Unit) =
    PickSheet("Choose nature", PICKER_NATURES, { it.name }, { it.displayName }, onDismiss, group = { natureGroups() }) { n ->
        val selected = n == current
        val available = n.inChampions
        PickRow(selected, { onPick(n) }, enabled = available) { muted ->
            Text(n.displayName, style = MaterialTheme.pokiType.cardTitle, color = if (available) Color.Unspecified else muted)
            if (!available) NotInChampionsNote(muted)
            else {
                if (n.plus != null) StatChangeLine(n, if (selected) muted else null)
                Text(natureHint(n), style = MaterialTheme.pokiType.body, color = muted)
            }
        }
    }

/**
 * One pick-sheet row, at least 56dp. Selected: the selection ink with cream words and the corner notch, like a selected chip
 * (UI audit A1: gold is the primary button only); [content] gets the secondary text colour that reads on the row.
 */
@Composable
internal fun PickRow(
    selected: Boolean, onClick: () -> Unit, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, minHeight: Dp = 56.dp, role: Role = Role.Button, content: @Composable ColumnScope.(muted: Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = minHeight).padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content(if (selected) pick.content else c.onSurfaceVariant)
            }
            trailing?.invoke()
        }
    }
    // Both branches: Role.Button and the selected flag, so TalkBack reads a row the same either way.
    val m = Modifier.fillMaxWidth().semantics { this.selected = selected }
    if (!enabled) {
        Box(m.semantics { disabled() }) { body() }
    } else if (selected) {
        PixelSurface(m, shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, shadow = 2.dp, onClick = onClick, role = role) { SelectedNotch(pick.notch); body() }
    } else {
        Box(m.pixelClickable(role = role, onClick = onClick)) { body() }
    }
}

/** A set value's teal; on a selected row's selection fill (ink by day, cream by night) the theme teal that reads there. */
@Composable
internal fun valueInk(onSelection: Boolean): Color = if (onSelection) valueOnSelection(MaterialTheme.selection.fill) else MaterialTheme.pokiColors.value

/** Of the two themes' teals, the one that reads on a selected row's [fill]: the pale night teal on the day ink, the deep day teal on the night cream. */
internal fun valueOnSelection(fill: Color): Color = bestContrast(fill, PokiLightExtended.value, PokiDarkExtended.value)

/** Light in both themes, so the ink outline of dark art (Colbur Berry, Iron Ball) reads on a night sheet too. */
private val ItemTileFill = PokiLightColors.surfaceContainerLowest

/** The item's HD art on a light tile (40dp in lists, smaller in fields). Decorative: the item name always sits beside it. */
@Composable
internal fun ItemTile(id: String, megaTypes: List<String>?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    PixelSurface(modifier.size(size), shape = PixelShapes.c2, color = ItemTileFill, role = null) {
        ItemArt(id, megaTypes, size, Modifier.align(Alignment.Center))
    }
}

/**
 * "▲ Attack  ▼ Sp. Atk": pixel arrows and words; raise in the success colour, lower in the error colour, or both in [tint] on
 * a selected row. Read aloud as "Raises Attack, lowers Sp. Atk".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatChangeLine(n: Nature, tint: Color?) {
    val plus = n.plus ?: return
    val minus = n.minus!!
    FlowRow(
        Modifier.clearAndSetSemantics { contentDescription = "Raises ${statName(plus)}, lowers ${statName(minus)}" },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StatMark(PixelIcons.arrowUp, statName(plus), tint ?: MaterialTheme.pokiColors.success)
        StatMark(PixelIcons.arrowDown, statName(minus), tint ?: MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun StatMark(arrow: ImageVector, word: String, colour: Color) =
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(arrow, null, tint = colour)
        Text(word, style = MaterialTheme.pokiType.body, color = colour)
    }

/** 48dp text field drawn like the search bar, for the team name. */
@Composable
internal fun TeamNameField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    BasicTextField(
        value, onValueChange,
        modifier.fillMaxWidth().heightIn(min = Dense.searchHeight).semantics { contentDescription = "Team name" }
            .pixelSurface(shape = PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill),
        textStyle = MaterialTheme.pokiType.cardTitle.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.onSurface),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isBlank()) Text("Untitled team", style = MaterialTheme.pokiType.cardTitle, color = c.onSurfaceVariant)
                inner()
            }
        },
    )
}

/** Labelled value that opens a picker, on one row: "Item   Life Orb ▾". */
@Composable
internal fun PickerField(
    label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) = PickerFrame(label, onClick, modifier, enabled, leading) { colour ->
    // Wraps at word boundaries or after a hyphen (a parenthetical stays whole); names are never cut.
    Text(keepParensTogether(breakAfterHyphen(value)), Modifier.realName(value), style = MaterialTheme.pokiType.body, color = colour)
}

/** "Item  [art] Life Orb ▾"; disabled (a Mega's stone) it shows the item and does not open. [bare]: see [PickerFrame]. */
@Composable
internal fun ItemField(
    itemId: String?, name: String, megaTypes: List<String>?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    bare: Boolean = false,
) = PickerFrame("Item", onClick, modifier, enabled, itemId?.let { id -> { ItemTile(id, megaTypes, size = 28.dp) } }, bare) { colour ->
    // Wraps at word boundaries or after a hyphen (a parenthetical stays whole); names are never cut.
    Text(keepParensTogether(breakAfterHyphen(name)), Modifier.realName(name), style = MaterialTheme.pokiType.body, color = colour)
}

/** "Nature  Adamant (▲Atk ▼SpA)" with pixel arrows; read aloud as "Adamant, raises Attack, lowers Sp. Atk". [bare]: see [PickerFrame]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NatureField(nature: Nature, onClick: () -> Unit, modifier: Modifier = Modifier, bare: Boolean = false) =
    PickerFrame("Nature", onClick, modifier, bare = bare) { colour ->
        val style = MaterialTheme.pokiType.body
        // The name and the parenthetical wrap as two whole pieces, like keepParensTogether.
        FlowRow(Modifier.clearAndSetSemantics { contentDescription = natureSpoken(nature) }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(nature.displayName, style = style, color = colour)
            nature.plus?.let { plus ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("(", style = style, color = colour)
                    PixelIcon(PixelIcons.arrowUp, null, tint = MaterialTheme.pokiColors.success)
                    Text("${plus.short} ", style = style, color = colour)
                    PixelIcon(PixelIcons.arrowDown, null, tint = MaterialTheme.colorScheme.error)
                    Text("${nature.minus!!.short})", style = style, color = colour)
                }
            }
        }
    }

@Composable
private fun PickerFrame(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null, bare: Boolean = false, value: @Composable (colour: Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        // Bare: the label is a section header above the field (the team slot editor), so here it is only said aloud.
        modifier.fillMaxWidth().heightIn(min = Dense.rowMin).then(if (bare) Modifier.semantics { contentDescription = label } else Modifier),
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, onClick = onClick, enabled = enabled,
    ) {
        // Density pass: label left, value beside it on the same line (was label stacked over value). The label is measured
        // first at its own width, so only the value wraps, at whole words.
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!bare) PixelText(label, Modifier.widthIn(min = 52.dp), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) // a form label: Inter (F3)
            leading?.invoke()
            Box(Modifier.weight(1f)) { value(if (enabled) c.onSurface else c.onSurfaceVariant) }
            if (enabled) PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** Rename sheet for the team list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RenameSheet(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Text("Rename team", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            TeamNameField(name, { name = it })
            PixelButton("Save", { onSave(name) }, Modifier.fillMaxWidth(), icon = PixelIcons.check, enabled = name.isNotBlank())
        }
    }
}

/** After an import that changed or dropped something: what happened, then open the team. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportNotesSheet(notes: List<String>, onOpen: () -> Unit, onDismiss: () -> Unit) {
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Imported with notes", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(notes) { NoteRow(it) }
            }
            PixelButton("Open team", onOpen, Modifier.fillMaxWidth(), icon = PixelIcons.chevronRight)
        }
    }
}

/** Warn icon + sentence: every warning reads as an icon and words, never color alone. */
@Composable
internal fun NoteRow(text: String, modifier: Modifier = Modifier, tone: StatusTone = StatusTone.BAD) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        StatusGlyph(tone, Modifier.padding(top = 1.dp), spoken = statusName(tone) ?: "Note")
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
}
