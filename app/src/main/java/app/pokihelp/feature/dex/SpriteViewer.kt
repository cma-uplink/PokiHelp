package app.pokihelp.feature.dex

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.ShinySprite
import app.pokihelp.core.designsystem.components.ShinyToggleButton
import app.pokihelp.core.designsystem.components.SlotPicture
import app.pokihelp.core.designsystem.components.shinyNote
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NotInChampionsNote

/**
 * Every form of [species]' family in the data: the base first, then its Megas, then the other forms (regional, battle-only).
 * Wider than [formGroup], which holds only what the page's own switcher can open.
 */
fun viewerForms(data: GameData, species: Species): List<Species> =
    data.species.filter { it.baseSpecies == species.baseSpecies }.sortedBy { if (it.forme == null) 0 else if (it.isMega) 1 else 2 }

/** "Base", "Mega X", "Galar", "Paldea Aqua"... */
fun viewerFormLabel(species: Species): String = when (val f = species.forme) {
    null -> "Base"
    "F" -> "Female"
    else -> f.replace('-', ' ')
}

/**
 * The sprite, as large as fits, in the app's centred pop-up card: from the Pokémon page and from the long-press peek. It opens on
 * the caller's form and shiny state; changes here stay here. X, back or a tap outside closes it.
 */
@Composable
fun SpriteViewer(data: GameData, species: Species, shiny: Boolean, onDismiss: () -> Unit) {
    var formId by rememberSaveable { mutableStateOf(species.id) }
    var shinyOn by rememberSaveable { mutableStateOf(shiny) }
    val forms = remember(data, species.id) { viewerForms(data, species) }
    val form = forms.firstOrNull { it.id == formId } ?: species
    PickerDialog(displayName(form), onDismiss, actions = { ShinyToggleButton(shinyOn) { shinyOn = it } }, titleLines = 2) {
        SpriteViewerBody(form, forms, shinyOn) { formId = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpriteViewerBody(form: Species, forms: List<Species>, shiny: Boolean, onForm: (String) -> Unit) = BoxWithConstraints {
    // Short windows (landscape) leave room for the types and forms; the rest scrolls.
    val tile = minOf(maxWidth - Spacing.lg * 2, maxHeight * 0.7f)
    var picture by remember(form.id) { mutableStateOf(SlotPicture.Loading) }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Rhythm.item),
    ) {
        TypeChipFlow(Modifier.fillMaxWidth()) {
            form.types.forEach { TypeChip(it, size = ChipSize.Full) }
            if (form.isUpcoming) NotInChampionsNote()
        }
        ShinySprite(form.spriteId, form.types.first(), tile, shiny, displayName(form), uncropped = true) { picture = it }
        shinyNote(shiny, picture)?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (forms.size > 1) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            LabelGroup(forms.map { f -> viewerFormLabel(f) + if (f.isUpcoming) " · Upcoming" else "" }) { forms.forEach { f ->
                PixelFilterChip(
                    viewerFormLabel(f) + if (f.isUpcoming) " · Upcoming" else "", f.id == form.id, { onForm(f.id) },
                    leading = if (f.isUpcoming) ({ PixelIcon(PixelIcons.clock, null) }) else null,
                )
            } }
        }
    }
}

@Composable
private fun SpriteViewerPreview(id: String, dark: Boolean, shiny: Boolean) {
    val species = previewDetailData.speciesById.getValue(id)
    PickerDialogPreview(displayName(species), dark, actions = { ShinyToggleButton(shiny) {} }) {
        SpriteViewerBody(species, viewerForms(previewDetailData, species), shiny) {}
    }
}

@Preview(showBackground = true) @Composable private fun SpriteViewerLight() = SpriteViewerPreview("garchomp", dark = false, shiny = false)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SpriteViewerNarrowDark() = SpriteViewerPreview("garchompmega", dark = true, shiny = true)
