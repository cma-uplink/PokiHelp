package app.pokihelp.feature.regulation

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.ranked.OneLineText

/**
 * One regulation of the history: what it added and removed, then everything legal in it. Sources are named at the foot.
 * An id the file doesn't have (an old link, or a data update dropped it) shows "Regulation not found".
 */
@Composable
fun RegulationDetailScreen(
    regId: String?, file: RegulationFile, data: GameData, onOpenSpecies: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val reg = regulationById(file, regId)
        ?: return EmptyState(BittoPose.NoResults, "Regulation not found", "It may have left the regulation list.", modifier)
    val legalNow = data.speciesById.keys
    val legal = remember(reg, data) { reg.legal.species.distinct().sortedBy { shownName(it, file, data).lowercase() } } // keys must be unique
    LazyColumn(
        modifier.fillMaxSize(), contentPadding = PaddingValues(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        item { OneLineText(reg.name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title) }
        item { Text(regulationDates(reg.start, reg.end), style = MaterialTheme.pokiType.bodyLarge) }
        reg.added?.species?.takeIf { it.isNotEmpty() }?.let { item { NameCard("Added", it, file, data, onOpenSpecies) } }
        reg.removed?.species?.takeIf { it.isNotEmpty() }?.let { item { NameCard("Removed", it, file, data, onOpenSpecies) } }
        reg.added?.items?.takeIf { it.isNotEmpty() }?.let { item { NameCard("Items added", it, file, data, null) } }
        reg.removed?.items?.takeIf { it.isNotEmpty() }?.let { item { NameCard("Items removed", it, file, data, null) } }
        item { Text("Legal Pokémon (${legal.size})", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title) }
        items(legal, key = { "legal-$it" }) { SpeciesLine(it, file, data, it in legalNow, onOpenSpecies) }
        item { Text("Source: ${file.source} \u00B7 updated ${regulationDay(file.generatedAt)}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The house-style species name; ids the data no longer has keep the regulation file's own name. */
private fun shownName(id: String, file: RegulationFile, data: GameData): String =
    if (id in data.speciesById) displayName(data, id) else file.nameOf(id, data)

@Composable
private fun NameCard(title: String, ids: List<String>, file: RegulationFile, data: GameData, onOpenSpecies: ((String) -> Unit)?) =
    SectionCard("$title (${ids.size})") {
        val shown = if (onOpenSpecies != null) ids.sortedBy { shownName(it, file, data).lowercase() } else ids
        shown.forEach { id ->
            if (onOpenSpecies != null) SpeciesLine(id, file, data, id in data.speciesById, onOpenSpecies)
            else Text(file.nameOf(id, data), Modifier.heightIn(min = Dense.rowMin).padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.bodyLarge)
        }
    }

/** Sprite and name; opens the Dex page only when the species is in the current data. A name the data no longer has is plain text. */
@Composable
private fun SpeciesLine(id: String, file: RegulationFile, data: GameData, known: Boolean, onOpen: (String) -> Unit) {
    val s = data.speciesById[id]
    val name = shownName(id, file, data)
    val click = if (s != null && known) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open Pokémon") { onOpen(id) } else Modifier
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).then(click).clearAndSetSemantics {
            contentDescription = name
            if (s != null && known) { role = Role.Button; onClick("Open Pokémon") { onOpen(id); true } }
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(s?.spriteId, s?.types?.firstOrNull() ?: "Normal", Dense.listSprite, contentDescription = null)
        OneLineText(name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    }
}
