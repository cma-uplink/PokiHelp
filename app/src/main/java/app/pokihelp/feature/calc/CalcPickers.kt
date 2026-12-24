package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.components.chipSymbolWidth
import app.pokihelp.core.designsystem.components.longestChipName
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NotInChampionsNote
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** A saved team member offered first in the picker: [key] says which one, [label] where it is ("Sand, slot 1"). */
data class TeamPick(val key: String, val species: Species, val label: String)

/**
 * Item 30: the Calc picker's "From your teams": every saved team member the calc can put on that side ([roster] is the side's
 * list), each with the side it loads: the whole set (and shiny) as the attacker, as "Open in calc" does; the build as the defender.
 */
internal fun calcTeamPicks(data: GameData, teams: List<Team>, attacker: Boolean, roster: List<Species>): List<Pair<TeamPick, Side>> {
    val allowed = roster.mapTo(HashSet()) { it.id }
    return teams.flatMap { t ->
        t.slots.indices.mapNotNull { i ->
            val slot = t.slots[i]
            if (slot.speciesId == null) return@mapNotNull null
            val side = (if (attacker) calcAttackerFromSlot(data, slot) else calcSideFromSlot(data, slot))?.takeIf { it.speciesId in allowed }
                ?: return@mapNotNull null
            val species = data.speciesById[side.speciesId] ?: return@mapNotNull null
            TeamPick("t:${t.id}:$i", species, "${t.name.ifBlank { "Untitled team" }}, slot ${i + 1}") to side
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeciesPickerSheet(
    roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit,
    fromTeams: List<TeamPick> = emptyList(), onPickTeam: (TeamPick) -> Unit = {}, // "From your teams" lists first, until a search starts
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    // Item 29: a long list, so it opens ready to type (the owner accepted that the keyboard covers part of the list).
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Full height from the start so the results stay visible above the keyboard; the pixel sheet handles the keyboard inset.
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose Pokémon", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", onClear = { query = "" }, focusRequester = focus)
        }
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            if (fromTeams.isNotEmpty() && query.isBlank()) {
                item(key = "from-teams") { MovePickerHeading("From your teams") }
                items(fromTeams, key = { "team:" + it.key }) { t ->
                    PokemonListRow(
                        t.species.num, displayName(t.species), t.species.types, t.species.spriteId, Modifier.padding(horizontal = 16.dp), onClick = { onPickTeam(t) },
                        note = { Text(t.label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                }
                item(key = "all-heading") { MovePickerHeading("All Pokémon") }
            }
            items(shown, key = { it.id }) { s ->
                // The Dex list's row: 32dp sprite, type symbols after the name, 48dp min.
                PokemonListRow(
                    s.num, displayName(s), s.types, s.spriteId, Modifier.padding(horizontal = 16.dp), onClick = { onPick(s.id) },
                    note = if (s.isUpcoming) ({ NotInChampionsNote() }) else null, // Compare lists upcoming forms
                )
            }
            // Said, not blank: a search can match nothing, or Species Clause can hide every form (Rotom-Wash picked hides all Rotom).
            if (shown.isEmpty()) item {
                Text("No Pokémon to choose here.", Modifier.padding(16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The set's moves in set order, then the rest in their usual order. Set moves the species can't list are skipped. */
internal fun movePickerGroups(moves: List<MoveOption>, setMoves: List<String>): Pair<List<MoveOption>, List<MoveOption>> {
    val byId = moves.associateBy { it.move.id }
    val first = setMoves.distinct().mapNotNull(byId::get)
    val ids = first.mapTo(HashSet()) { it.move.id }
    return first to moves.filter { it.move.id !in ids }
}

/** Headings over the two groups, in order. Both appear only when the set has moves; "Other" matches the item picker's last group. */
internal fun movePickerHeadings(fromSet: List<MoveOption>, rest: List<MoveOption>): List<String> =
    if (fromSet.isEmpty()) emptyList() else if (rest.isEmpty()) listOf("This set") else listOf("This set", "Other moves")

@Composable
private fun MovePickerHeading(text: String) = Text(
    text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
    style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovePickerSheet(
    moves: List<MoveOption>, onPick: (String) -> Unit, onDismiss: () -> Unit, doubles: Boolean = true, setMoves: List<String> = emptyList(),
) {
    val (fromSet, rest) = remember(moves, setMoves) { movePickerGroups(moves, setMoves) }
    PixelBottomSheet(onDismiss) {
        Text("Choose move", Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.pokiType.title)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            val headings = movePickerHeadings(fromSet, rest)
            if (headings.isNotEmpty()) item(key = "set-heading") { MovePickerHeading(headings[0]) }
            items(fromSet, key = { it.move.id }) { o -> MoveRow(o, onPick, doubles) }
            if (headings.size > 1) item(key = "rest-heading") { MovePickerHeading(headings[1]) }
            items(rest, key = { it.move.id }) { o -> MoveRow(o, onPick, doubles) }
        }
    }
}

/** The move picker's leading slot: 80 dp, or the longest type name's chip when large text needs more, so no type is cut. */
internal fun moveTypeSlot(longestChip: Dp): Dp = maxOf(80.dp, longestChip)

@Composable
private fun MoveRow(o: MoveOption, onPick: (String) -> Unit, doubles: Boolean) {
    Row(
        Modifier.fillMaxWidth().pixelClickable(enabled = o.supported) { onPick(o.move.id) }
            .alpha(if (o.supported) 1f else 0.38f).heightIn(min = 60.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val symbol = isRoomyWindow()
        // One fixed leading slot for every row, so names start at the same x.
        Box(Modifier.width(moveTypeSlot(longestChipName()) + if (symbol) chipSymbolWidth(ChipSize.Full) else 0.dp), contentAlignment = Alignment.CenterStart) { TypeChip(o.move.type, size = ChipSize.Full, symbol = symbol) }
        Column(Modifier.weight(1f)) {
            FitText(o.move.name, MaterialTheme.pokiType.cardTitle)
            FitText(
                "${o.move.category} · ${moveLine(o.move, o.supported, doubles)}",
                MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
