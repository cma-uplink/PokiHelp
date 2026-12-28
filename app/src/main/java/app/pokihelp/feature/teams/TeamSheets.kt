package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.art.ItemArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetClearAction
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.statusName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.teams.page.NatureChange
import app.pokihelp.feature.teams.page.SetItemSheet
import app.pokihelp.feature.teams.page.SetNatureSheet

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
    PickerDialog(title, onDismiss, actions = clear?.let { (label, action) -> { SheetClearAction(label, action) } }) {
        if (searchHint != null && !isShortPicker(items.size)) PixelSearchBar(query, { query = it }, searchHint, Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            // Suggestions above the list, hidden while searching (spec 8.4).
            if (normalizeForSearch(query).isEmpty()) item(key = "picker:top") { Column(content = top) }
            sections.forEach { (header, list) ->
                if (header != null) item(key = "header:$header") { SectionLabel(header, Modifier.padding(top = 16.dp)) }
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
 * The item picker outside a team slot (the calc, My Pokémon builds, the counter and optimizer screens): the team editor's own frame
 * ([SetItemSheet]: search, the current item pinned with its ×, rows with a one-line effect) without teammates; [usage] gives the
 * shares where the caller has them (the calc).
 * [megaTypes] colours the Mega Stones and groups them ([items] should hold only the Pokémon's own: [itemsForSlot]); [notInChampions]
 * items are listed last, greyed out and can't be picked. [popular]: its top items by rank (the Popular chip and the first rows).
 */
@Composable
internal fun ItemSheet(
    items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, onPick: (String?) -> Unit, onDismiss: () -> Unit,
    notInChampions: Set<String> = emptySet(),
    suggested: @Composable ColumnScope.() -> Unit = {}, // the team brain's picks (H9), above the list while the search is empty
    popular: List<String> = emptyList(), usage: SlotUsage? = null,
) = SetItemSheet(items, current, megaTypes, usage, { null }, notInChampions, megaTypes.keys, onPick, onDismiss, suggested, popular)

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
    SelectRow("Ability", onClick, modifier) { colour ->
        Column {
            SelectValue(ability.name, if (ability.champions) colour else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!ability.champions) NotInChampionsNote()
        }
    }

/**
 * The nature picker outside a team slot (the calc and other screens): the team editor's grid ([SetNatureSheet]: the current nature
 * pinned, the others by the stat they raise) without usage numbers or stat numbers.
 */
@Composable
internal fun NatureSheet(current: Nature, onPick: (Nature) -> Unit, onDismiss: () -> Unit) =
    SetNatureSheet(current, emptyList(), null, null, onPick, onDismiss)

/**
 * One pick-sheet row, at least 56dp. Selected: the selection ink with cream words and the corner notch, like a selected chip
 * (UI audit A1: gold is the primary button only); [content] gets the secondary text colour that reads on the row.
 */
@Composable
internal fun PickRow(
    selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, minHeight: Dp = 56.dp, role: Role = Role.Button, spoken: String? = null,
    content: @Composable ColumnScope.(muted: Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val body: @Composable () -> Unit = {
        Row(
            // [spoken]: the row reads as that one sentence, so its texts stay out of TalkBack.
            Modifier.fillMaxWidth().heightIn(min = minHeight).then(if (spoken != null) Modifier.clearAndSetSemantics {} else Modifier).padding(start = if (selected) 8.dp else 0.dp, end = if (!selected) 0.dp else if (trailing != null) 20.dp else 8.dp, top = 7.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                content(if (selected) pick.content else c.onSurfaceVariant)
            }
            trailing?.invoke()
        }
    }
    // Both branches: Role.Button and the selected flag, so TalkBack reads a row the same either way.
    val m = modifier.fillMaxWidth().semantics { this.selected = selected; if (spoken != null) contentDescription = spoken }
    if (!enabled) {
        Box(m.semantics { disabled() }) { body() }
    } else if (selected) {
        PixelSurface(m, shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, onClick = onClick, role = role) { SelectedNotch(pick.notch); body() }
    } else {
        Box(m.pixelClickable(role = role, onClick = onClick)) { body() }
    }
}

/** A set value's teal; on a selected row's selection fill (ink by day, cream by night) the theme teal that reads there. */
@Composable
internal fun valueInk(onSelection: Boolean): Color = if (onSelection) MaterialTheme.pokiColors.selectedValue else MaterialTheme.pokiColors.value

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

/** The team's name, in the one text field. */
@Composable
internal fun TeamNameField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) =
    PixelTextField(value, onValueChange, "Team name", "Untitled team", modifier)

/** "Item  [art] Life Orb ▾"; disabled (a Mega's stone) it shows the item and does not open. [bare]: a section label above names it. */
@Composable
internal fun ItemField(
    itemId: String?, name: String, megaTypes: List<String>?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    bare: Boolean = false,
) = SelectRow("Item", name, onClick, modifier, enabled, labelShown = !bare, leading = itemId?.let { id -> { ItemArt(id, megaTypes, ITEM_FIELD_ART) } })

/** An item's picture in a field: the row's 20 dp icon column. */
internal val ITEM_FIELD_ART = 20.dp

/** "Nature  Adamant ▲Atk ▼SpA" with pixel arrows; read aloud as "Adamant, raises Attack, lowers Sp. Atk". [bare]: a section label above names it. */
@Composable
internal fun NatureField(nature: Nature, onClick: () -> Unit, modifier: Modifier = Modifier, bare: Boolean = false) =
    SelectRow("Nature", onClick, modifier, labelShown = !bare) { colour -> NatureValue(nature, colour) }

/** The nature's name and what it changes, in a [SelectRow]: the change keeps its room, the name gives way. */
@Composable
internal fun NatureValue(nature: Nature, colour: Color) = Row(
    Modifier.clearAndSetSemantics { contentDescription = natureSpoken(nature) },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    SelectValue(nature.displayName, colour, Modifier.weight(1f, fill = false))
    NatureChange(nature, MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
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
        StatusMark(tone, Modifier.padding(top = 1.dp), spoken = statusName(tone) ?: "Note")
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
}
