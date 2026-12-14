package app.pokihelp.feature.teams

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.Dense

import app.pokihelp.core.designsystem.components.keepParensTogether

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName

/** Search-as-you-type over [items] by name; the whole list when the query is blank. */
internal fun <T> filterByName(items: List<T>, query: String, name: (T) -> String): List<T> {
    val q = normalizeForSearch(query)
    return if (q.isEmpty()) items else rankByName(items, q, items.size, name)
}

/** Full-height pick-one sheet: title, optional search, optional [clear] action, then the rows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> PickSheet(
    title: String, items: List<T>, key: (T) -> String, name: (T) -> String, onDismiss: () -> Unit,
    searchHint: String? = null, clear: Pair<String, () -> Unit>? = null, row: @Composable (T) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(items, query) { filterByName(items, query, name) }
    // Full height from the start so the results stay visible above the keyboard.
    PixelBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.pixel24Bold)
            if (searchHint != null) PixelSearchBar(query, { query = it }, searchHint)
            clear?.let { (label, action) -> PixelButton(label, action, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross) }
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            items(shown, key = key) { row(it); DashedDivider() }
        }
    }
}

@Composable
internal fun SpeciesSheet(roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit) =
    PickSheet("Choose Pokémon", roster, { it.id }, { it.name }, onDismiss, searchHint = "Search ${roster.size} Pokémon") { s ->
        PokemonListRow(s.num, s.name, s.types, s.spriteId, onClick = { onPick(s.id) })
    }

@Composable
internal fun MoveSheet(moves: List<Move>, hasMove: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit) =
    PickSheet(
        "Choose move", moves, { it.id }, { it.name }, onDismiss, searchHint = "Search ${moves.size} moves",
        clear = if (hasMove) "Remove move" to { onPick(null) } else null,
    ) { m -> MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onPick(m.id) }) }

@Composable
internal fun ItemSheet(items: List<Item>, hasItem: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit) =
    PickSheet(
        "Choose item", items, { it.id }, { it.name }, onDismiss, searchHint = "Search ${items.size} items",
        clear = if (hasItem) "No item" to { onPick(null) } else null,
    ) { item -> TextRow(item.name, item.desc) { onPick(item.id) } }

@Composable
internal fun NatureSheet(onPick: (Nature) -> Unit, onDismiss: () -> Unit) =
    PickSheet("Choose nature", Nature.entries, { it.name }, { it.displayName }, onDismiss) { n ->
        TextRow(n.displayName, n.plus?.let { p -> n.minus?.let { m -> "+10% ${p.short}, −10% ${m.short}" } } ?: "No stat change") { onPick(n) }
    }

@Composable
private fun TextRow(title: String, body: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.pokiType.cardTitle)
        if (body.isNotEmpty()) Text(
            body, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 48dp text field drawn like the search bar, for the team name. */
@Composable
internal fun TeamNameField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    BasicTextField(
        value, onValueChange,
        modifier.fillMaxWidth().heightIn(min = Dense.searchHeight).semantics { contentDescription = "Team name" }
            .pixelSurface(shape = PixelShapes.c4, fill = c.surfaceContainerLowest, shadowOffset = 2.dp),
        textStyle = MaterialTheme.pokiType.cardTitle.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.onSurface),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isBlank()) Text("Untitled team", style = MaterialTheme.pokiType.cardTitle, color = c.onSurfaceVariant)
                inner()
            }
        },
    )
}

/** Labelled value that opens a picker: "ITEM / Life Orb ▾". */
@Composable
internal fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    PixelSurface(modifier.fillMaxWidth().heightIn(min = Dense.rowMin), shape = PixelShapes.c4, color = c.surfaceContainerLowest, shadow = 2.dp, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                PixelText(label, color = c.onSurfaceVariant)
                // Wraps at word boundaries (a parenthetical stays whole); item and nature names are never cut.
                Text(keepParensTogether(value), style = MaterialTheme.pokiType.bodyLarge)
            }
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** Rename sheet for the team list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RenameSheet(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("RENAME TEAM", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.pixel24Bold)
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
            Text("IMPORTED WITH NOTES", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.pixel24Bold)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(notes) { NoteRow(it) }
            }
            PixelButton("Open team", onOpen, Modifier.fillMaxWidth(), icon = PixelIcons.chevronRight)
        }
    }
}

/** Warn icon + sentence: every warning reads as an icon and words, never color alone. */
@Composable
internal fun NoteRow(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        PixelIcon(PixelIcons.warn, "Warning", tint = MaterialTheme.colorScheme.error)
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
}
