package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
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
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.components.chipSymbolWidth
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NotInChampionsNote
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeciesPickerSheet(roster: List<Species>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    // Full height from the start so the results stay visible above the keyboard; the pixel sheet handles the keyboard inset.
    PixelBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose Pokémon", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", onClear = { query = "" })
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            items(shown, key = { it.id }) { s ->
                // The Dex list's compact row (density pass): 40dp sprite, small chips, 56dp min.
                PokemonListRow(
                    s.num, s.name, s.types, s.spriteId, Modifier.padding(horizontal = 16.dp), onClick = { onPick(s.id) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovePickerSheet(moves: List<MoveOption>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    PixelBottomSheet(onDismiss) {
        Text("Choose move", Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.pokiType.title)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            items(moves, key = { it.move.id }) { o ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = o.supported) { onPick(o.move.id) }
                        .alpha(if (o.supported) 1f else 0.38f).heightIn(min = 60.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val symbol = isRoomyWindow()
                    // A fixed width keeps the names aligned.
                    Box(Modifier.widthIn(min = 80.dp + if (symbol) chipSymbolWidth(ChipSize.Sm) else 0.dp)) { TypeChip(o.move.type, size = ChipSize.Sm, symbol = symbol) }
                    Column(Modifier.weight(1f)) {
                        Text(o.move.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${o.move.category} · ${moveLine(o.move, o.supported)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
