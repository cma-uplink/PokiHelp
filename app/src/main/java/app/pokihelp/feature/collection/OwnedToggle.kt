package app.pokihelp.feature.collection

import app.pokihelp.core.designsystem.Feedback
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import app.pokihelp.core.designsystem.components.PixelIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.launch

/**
 * H4, the Pokémon page's hero icon row, before the star (spec 6.2). Acts on [ownedKey], so a Mega page marks its base.
 * Hidden for upcoming species; disabled while My Pokémon can't be read. Removing a Pokémon with builds asks first.
 */
@Composable
fun OwnedToggleButton(
    species: Species, tint: Color, onMessage: (String) -> Unit,
    // The Pokémon page's labelled action row draws its own tile: (owned, ready, spoken label, click).
    render: (@Composable (owned: Boolean, ready: Boolean, spoken: String, onClick: () -> Unit) -> Unit)? = null,
) {
    if (species.isUpcoming) return
    if (LocalInspectionMode.current) { // previews and screenshot tests have no app container: the "not owned yet" look
        if (render != null) render(false, true, "Add to My Pokémon", {})
        else CompositionLocalProvider(LocalContentColor provides tint) { PixelIconButton(PixelIcons.plus, "Add to My Pokémon", {}, boxed = false) }
        return
    }
    val container = LocalAppContainer.current
    val state by container.collection.state.collectAsStateWithLifecycle(null)
    val writer = remember(container) { CollectionWriter(container.collection) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    val key = ownedKey(species)
    // A Mega or battle-only page names its base: "Charizard-Mega-X" less its forme.
    val name = if (species.id == key) species.name else species.forme?.let { species.name.removeSuffix("-$it") } ?: species.name
    val entry = state?.entries?.firstOrNull { it.speciesId == key }
    val ready = state?.error == false
    fun write(done: String, change: (List<OwnedEntry>) -> List<OwnedEntry>) =
        scope.launch { onMessage(if (writer.write(change)) done else COLLECTION_SAVE_FAILED) }
    fun remove() = write("Removed $name from My Pokémon") { removeOwned(it, key) }
    val spoken = when { !ready -> "My Pokémon unavailable"; entry != null -> "In My Pokémon, remove"; else -> "Add to My Pokémon" }
    val onClick = {
        when {
            entry == null -> write("Added $name to My Pokémon") { addOwned(it, key, writer.now) }
            entry.builds.isNotEmpty() -> confirm = true
            else -> remove()
        }
        Unit
    }
    if (render != null) render(entry != null, ready, spoken, onClick)
    // The bar glyph takes the header's ink from LocalContentColor, as the favourite and compare glyphs beside it do.
    else CompositionLocalProvider(LocalContentColor provides tint) {
        PixelIconButton(
            if (entry != null) PixelIcons.check else PixelIcons.plus,
            spoken,
            onClick,
            // Adding always ends in a result bar, which blips Success; removing (neutral bar or the sheet) keeps the Tap.
            enabled = ready, boxed = false, feedback = if (entry == null) null else Feedback.Tap,
        )
    }
    if (confirm && entry != null) RemoveSheet(name, entry.builds.size, { remove() }) { confirm = false }
}

/** Spec 6.2's confirm: "Remove Garchomp and its 2 builds?" with Remove and Keep. */
@Composable
internal fun RemoveSheet(name: String, builds: Int, onRemove: () -> Unit, onDismiss: () -> Unit) = ActionSheet(
    "Remove $name and its ${if (builds == 1) "build" else "$builds builds"}?",
    listOf(SheetAction("Remove", PixelIcons.cross, "Its builds are deleted too.", null, destructive = true, onClick = onRemove), SheetAction("Keep", PixelIcons.check) {}),
    onDismiss,
)
