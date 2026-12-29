package app.pokihelp.feature.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.ui.LocalAppContainer
import java.util.UUID
import kotlinx.coroutines.launch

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
        onMessage("Used your ${buildName(data, builds[i], i)}")
    }) { picking = false }
    return listOfNotNull(
        SheetAction("Save as my build", Glyphs.folder.icon) {
            if (hasBuild(s.entries, key, slot)) onMessage("This build is already in My Pokémon")
            else scope.launch {
                val ok = writer.write { if (hasBuild(it, key, slot)) it else upsertBuild(it, key, OwnedBuild(UUID.randomUUID().toString(), slot = slot), writer.now) }
                onMessage(if (ok) "Saved to My Pokémon" else COLLECTION_SAVE_FAILED)
            }
        },
        if (builds.isNotEmpty()) SheetAction(USE_MY_BUILD, IconMeaning.Collection) { picking = true } else null,
    )
}

internal const val USE_MY_BUILD = "Use my build"

/** The Pokémon's builds, one row each; tapping one picks it. */
@Composable
internal fun BuildPickSheet(data: GameData, builds: List<OwnedBuild>, onPick: (Int) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Use my build") {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        itemsIndexed(builds, key = { _, b -> b.id }) { i, b ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).pixelClickable(role = Role.Button) { onPick(i) }.semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(buildName(data, b, i), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BuildLines(data, b)
                }
                PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (i < builds.lastIndex) PixelDivider()
        }
    }
}
