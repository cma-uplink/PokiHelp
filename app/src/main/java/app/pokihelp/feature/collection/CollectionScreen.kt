package app.pokihelp.feature.collection

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates every My Pokémon entry point (H1-H5). SP1 sets it to true in its last commit. */
const val COLLECTION_READY = false

/** H1, route COLLECTION. Stub until SP1. */
@Composable
fun CollectionScreen(data: GameData, onOpenPokemon: (String) -> Unit, onAdd: () -> Unit, onOpenBuild: (species: String, build: String?) -> Unit) =
    ComingSoonScreen("My Pokémon arrives soon", "Mark the Pokémon you have and save their builds.")
