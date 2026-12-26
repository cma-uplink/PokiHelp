package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pixelBorder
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

/** The sprite, as large as fits. It opens on the page's form and shiny state; changes here stay here. X, back or a tap outside closes it. */
@Composable
fun SpriteViewer(data: GameData, species: Species, shiny: Boolean, onDismiss: () -> Unit) =
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        // Opens and closes with no animation, so reduced motion needs no second version.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setWindowAnimations(0) }
        SpriteViewerContent(data, species, shiny, onDismiss)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpriteViewerContent(data: GameData, species: Species, openShiny: Boolean, onDismiss: () -> Unit) {
    val forms = remember(data, species.id) { viewerForms(data, species) }
    var formId by rememberSaveable { mutableStateOf(species.id) }
    var shiny by rememberSaveable { mutableStateOf(openShiny) }
    val form = forms.firstOrNull { it.id == formId } ?: species
    val name = displayName(form)
    val c = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.padding(12.dp).widthIn(max = 560.dp), contentAlignment = Alignment.Center) {
        // Short windows (landscape) leave room for the name; the rest scrolls.
        val tile = minOf(maxWidth - Spacing.sm * 2, maxHeight * 0.6f)
        Surface(Modifier.fillMaxWidth().pixelBorder(color = c.outline, shape = PixelShapes.c8), shape = PixelShapes.c8, color = c.surfaceContainerLow, contentColor = c.onSurface) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Rhythm.item),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
                    PixelIconButton(PixelIcons.cross, "Close", onDismiss, boxed = false) // the Surface's content colour is onSurface
                }
                TypeChipFlow(Modifier.fillMaxWidth().padding(start = Spacing.sm)) {
                    form.types.forEach { TypeChip(it, size = ChipSize.Full) }
                    if (form.isUpcoming) NotInChampionsNote()
                }
                SpriteSlot(form.spriteId, form.types.first(), tile, shiny = shiny, contentDescription = if (shiny) "$name, shiny" else name, uncropped = true, peekable = false)
                SegmentedControl(listOf("Normal", "Shiny"), if (shiny) 1 else 0, { shiny = it == 1 }, Modifier.fillMaxWidth())
                if (forms.size > 1) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    LabelGroup(forms.map { f -> viewerFormLabel(f) + if (f.isUpcoming) " · Upcoming" else "" }) { forms.forEach { f ->
                        PixelFilterChip(
                            viewerFormLabel(f) + if (f.isUpcoming) " · Upcoming" else "", f.id == form.id, { formId = f.id },
                            leading = if (f.isUpcoming) ({ PixelIcon(PixelIcons.clock, null) }) else null,
                        )
                    } }
                }
            }
        }
    }
}

@Preview(showBackground = true) @Composable private fun SpriteViewerLight() =
    PokiHelpTheme(darkTheme = false) { SpriteViewerContent(previewDetailData, previewDetailData.speciesById.getValue("garchomp"), false, {}) }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SpriteViewerNarrowDark() =
    PokiHelpTheme(darkTheme = true) { SpriteViewerContent(previewDetailData, previewDetailData.speciesById.getValue("garchompmega"), true, {}) }
