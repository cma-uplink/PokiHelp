package app.pokihelp.feature.collection

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.SheetAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * H5, the team editor's slot menu (spec 6.6): "Save as my build" for a filled slot (marks the Pokémon owned too), and
 * "Use my build" when the Pokémon has builds, which replaces the slot with the one picked. Hidden while My Pokémon can't be read.
 */
@Composable
internal fun ownedBuildActions(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit): List<SheetAction> {
    val key = slot.speciesId?.let(data.speciesById::get)?.let(::ownedKey) ?: return emptyList()
    val container = LocalAppContainer.current
    val state by container.collection.state.collectAsStateWithLifecycle(null)
    val s = state?.takeUnless { it.error } ?: return emptyList()
    val writer = remember(container) { CollectionWriter(container.collection) }
    val scope = rememberCoroutineScope()
    var picking by rememberSaveable { mutableStateOf(false) }
    val builds = s.entries.firstOrNull { it.speciesId == key }?.builds.orEmpty()
    if (picking) BuildPickSheet(data, builds, { i ->
        picking = false
        onApply(builds[i].slot)
        onMessage("Used your ${buildName(builds[i], i)}")
    }) { picking = false }
    return listOfNotNull(
        SheetAction("Save as my build", PixelIcons.plus, "Keep this set in My Pokémon") {
            if (hasBuild(s.entries, key, slot)) onMessage("This build is already in My Pokémon")
            else scope.launch {
                val ok = writer.write { if (hasBuild(it, key, slot)) it else upsertBuild(it, key, OwnedBuild(UUID.randomUUID().toString(), slot = slot), writer.now) }
                onMessage(if (ok) "Saved to My Pokémon" else COLLECTION_SAVE_FAILED)
            }
        },
        if (builds.isNotEmpty()) SheetAction("Use my build", PixelIcons.dex, "Replace this set with one you saved") { picking = true } else null,
    )
}

/** The Pokémon's builds, one row each; tapping one picks it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuildPickSheet(data: GameData, builds: List<OwnedBuild>, onPick: (Int) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    Text("Use my build", Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.pokiType.title)
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        itemsIndexed(builds, key = { _, b -> b.id }) { i, b ->
            Column(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button) { onPick(i) }.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) { BuildSummary(data, b, i) }
            PixelDivider()
        }
    }
}
