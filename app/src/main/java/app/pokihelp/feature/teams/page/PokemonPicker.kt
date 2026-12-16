package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.Species
import app.pokihelp.feature.teams.SpeciesSheet

/** The picker for one slot: every Pokémon by name with the "My Pokémon" filter. [owned]: My Pokémon species ids, badged. */
@Composable
internal fun PokemonPicker(roster: List<Species>, owned: Set<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) = SpeciesSheet(roster, onPick, onDismiss, owned)
