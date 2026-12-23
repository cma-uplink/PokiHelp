package app.pokihelp.feature.teams.page

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.feature.calc.FitText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SelectedEdge
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.SlotView
import app.pokihelp.feature.teams.history.UndoButton

/** The Mega toggle's state: [stones] the Pokémon can use (sorted by id), [on] while its Mega form is the one it battles as. Null: it has no Mega. */
data class MegaToggle(val on: Boolean, val stones: List<String>)

internal fun megaToggle(view: SlotView): MegaToggle? =
    if (view.stones.isEmpty()) null else MegaToggle(on = view.form?.isMega == true, stones = view.stones.sorted())

/** Why a Pokémon with no usage numbers still gets a list and tips. */
internal fun noUsageWhy(format: String): String =
    "Neither the live ladder nor Smogon lists it in $format yet. The lists sort by name and the tips use the app's own scoring."

/**
 * The editor's pinned header (frames 40, 41). Full: sprite, name and types, Undo and More, then the Mega and shiny chips.
 * [compact]: one row, with the toggles as icon buttons. The toggles, Undo and More are for our own sets only ([own]).
 * [onMega] gives the stone to hold, or null to take it off; [stoneName] and [megaName] word the choices.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SheetHeader(
    view: SlotView, look: SlotLook, compact: Boolean, own: Boolean, megaTypes: Map<String, List<String>>, canUndo: Boolean,
    onUndo: () -> Unit, onMega: (String?) -> Unit, onShiny: (Boolean) -> Unit, onMore: () -> Unit,
    stoneName: (String) -> String = { it }, megaName: (String) -> String = { "Mega" }, baseName: String = look.name,
) {
    val t = MaterialTheme.pokiType
    val mega = if (own) megaToggle(view) else null
    val held = mega?.stones?.firstOrNull { it == view.slot.item } ?: mega?.stones?.first()
    var asking by rememberSaveable { mutableStateOf(false) }
    val toggleMega = {
        if (mega != null) when {
            mega.on -> onMega(null)
            mega.stones.size == 1 -> onMega(mega.stones.first())
            else -> asking = true
        }
    }
    val megaWords = if (mega == null || held == null) "" else if (mega.on) "Mega Evolve, holds ${stoneName(held)}"
        else if (mega.stones.size == 1) "Mega Evolve, give ${stoneName(held)}" else "Mega Evolve, choose a Mega Stone"
    val shinyOn = view.slot.shiny
    val reduced = rememberReducedMotion()
    Column(Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else tween(Motion.glideMs))) {
        if (compact) BoxWithConstraints(Modifier.fillMaxWidth()) {
          // One line: the name shrinks to the caption size, and the sprite steps aside before the name is cut with "…".
          val plan = compactName(
            look.name.length, maxWidth.value, (if (mega != null && held != null) 1 else 0) + if (own) 3 else 0,
            t.cardTitle.fontSize.value, t.caption.fontSize.value, LocalDensity.current.fontScale,
          )
          Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (plan.sprite) SpriteSlot(look.spriteId, look.types.first(), Sprites.inline, shiny = look.shiny, contentDescription = null)
            FitText(look.name, t.cardTitle, Modifier.weight(1f).realName(look.name))
            if (mega != null && held != null) CompactToggle(mega.on, megaWords, toggleMega) { ItemTile(held, megaTypes[held], size = 24.dp) }
            if (own) PixelIconButton(appIconVector(IconMeaning.Shiny, onGold = shinyOn), "Shiny", { onShiny(!shinyOn) }, selected = shinyOn, boxed = false)
            if (own) UndoButton(canUndo, onUndo)
            if (own) PixelIconButton(PixelIcons.more, "More for $baseName", onMore, boxed = false)
          }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(look.spriteId, look.types.first(), Sprites.hero, shiny = look.shiny, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(breakAfterHyphen(look.name), Modifier.realName(look.name), style = t.title)
                    TypeChipFlow { look.types.forEach { TypeChip(it, size = ChipSize.Full) } }
                }
                if (own) UndoButton(canUndo, onUndo)
                if (own) PixelIconButton(PixelIcons.more, "More for $baseName", onMore, boxed = false)
            }
            if (own) FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.Center) {
                if (mega != null && held != null) PixelFilterChip(
                    "Mega", mega.on, toggleMega, Modifier.semantics { contentDescription = megaWords },
                    leading = { ItemTile(held, megaTypes[held], size = 20.dp) }, role = Role.Checkbox,
                )
                PixelFilterChip("Shiny", shinyOn, { onShiny(!shinyOn) }, leading = { PixelImage(appIconVector(IconMeaning.Shiny, onGold = shinyOn), targetDp = 20.dp, contentDescription = null) }, role = Role.Checkbox)
            }
        }
    }
    if (asking && mega != null) ActionSheet("Which Mega?", mega.stones.map { stone -> SheetAction(megaName(stone), PixelIcons.sparkle) { onMega(stone) } }, { asking = false })
}

/** The compact header's Mega toggle: a 48dp target; on it takes the gold fill and ink edge a selected icon button has. */
@Composable
private fun CompactToggle(selected: Boolean, words: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = words }
            .then(if (selected) Modifier.background(c.primaryContainer, PixelShapes.c4) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) SelectedEdge(PixelShapes.c4)
        content()
    }
}
