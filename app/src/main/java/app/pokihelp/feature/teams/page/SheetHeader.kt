package app.pokihelp.feature.teams.page

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.calc.FitText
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
 * The editor's pinned header (frames 40, 41). Full: sprite, then the name with Undo and More beside it and the type chips in one
 * row under it, then one row of outline chips (Mega, Shiny, Change, Calc) that scrolls sideways rather than wrap (wave 3, item 10).
 * [compact]: one row of back, picture, name, Undo and More, so the name keeps its room: Mega and Shiny head the ⋯ menu then
 * ([headerToggleActions], built by the editor), and Change and Calc wait at the top. The toggles, Undo and More are for our own sets only ([own]).
 * [onMega] gives the stone to hold, or null to take it off; [stoneName] and [megaName] word the choices.
 * [onOpenPage] opens the Pokémon's page from its picture (compact: the picture and the name), for foes' sets too.
 * [onBack]: the slot editor is a page (B27), and its header starts with the back arrow. [onChange] and [onCalc] (B24) are outline
 * chips on the full header's second row, in the Mega and Shiny chips' own style.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SheetHeader(
    view: SlotView, look: SlotLook, compact: Boolean, own: Boolean, megaTypes: Map<String, List<String>>, canUndo: Boolean,
    onUndo: () -> Unit, onMega: (String?) -> Unit, onShiny: (Boolean) -> Unit, onMore: () -> Unit,
    stoneName: (String) -> String = { it }, megaName: (String) -> String = { "Mega" }, baseName: String = look.name,
    onOpenPage: (() -> Unit)? = null, onBack: (() -> Unit)? = null, onChange: (() -> Unit)? = null, onCalc: (() -> Unit)? = null,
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
    val pageWords = "Open ${look.name}'s page"
    val toPage = if (onOpenPage == null) Modifier else Modifier.pixelClickable(onClickLabel = pageWords, role = Role.Button, onClick = onOpenPage).semantics { contentDescription = pageWords }
    // 8 dp over the name, so it never touches the page's top edge.
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).animateContentSize(if (reduced) snap() else tween(Motion.glideMs))) {
        if (compact) BoxWithConstraints(Modifier.fillMaxWidth()) {
          // One line: the name shrinks to the caption size, and the sprite steps aside before the name is cut with "…".
          val plan = compactName(
            look.name.length, maxWidth.value, (if (own) 2 else 0) + if (onBack != null) 1 else 0,
            t.cardTitle.fontSize.value, t.caption.fontSize.value, LocalDensity.current.fontScale,
          )
          Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            onBack?.let { BackArrow(it) }
            // The 32dp picture and the name are one 48dp tall target, so the gaps (and compactName's sums) stay as they were.
            Row(Modifier.weight(1f).heightIn(min = 48.dp).then(toPage), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
              if (plan.sprite) SpriteSlot(look.spriteId, look.types.first(), Sprites.inline, shiny = look.shiny, contentDescription = null)
              FitText(look.name, t.cardTitle, Modifier.weight(1f).realName(look.name))
            }
            if (own) UndoButton(canUndo, onUndo, tile = HEADER_TILE)
            if (own) PixelIconButton(PixelIcons.more, "More for $baseName", onMore, boxed = false)
          }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                onBack?.let { BackArrow(it) }
                SpriteSlot(look.spriteId, look.types.first(), Sprites.hero, toPage, shiny = look.shiny, contentDescription = null)
                // The type chips take the column's whole width under the name and its buttons, so the two sit side by side.
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        FitText(look.name, t.title, Modifier.weight(1f).realName(look.name)) // one line: "Mega Charizard Y" left the Y alone at 360 dp x 1.3
                        if (own) UndoButton(canUndo, onUndo)
                        if (own) PixelIconButton(PixelIcons.more, "More for $baseName", onMore, boxed = false)
                    }
                    TypeChipFlow { look.types.forEach { TypeChip(it, size = ChipSize.Full) } }
                }
            }
            // One row, one style: every action an outline chip; it scrolls sideways at large text instead of wrapping.
            if (own || onCalc != null) LabelGroup(pixel = false) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).horizontalScroll(rememberScrollState()).padding(start = if (onBack != null) BACK_INDENT else 0.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (own && mega != null && held != null) PixelFilterChip(
                        "Mega", mega.on, toggleMega, Modifier.semantics { contentDescription = megaWords },
                        leading = { ItemTile(held, megaTypes[held], size = 20.dp) }, role = Role.Checkbox,
                    )
                    if (own) PixelFilterChip("Shiny", shinyOn, { onShiny(!shinyOn) }, leading = { PixelImage(appIconVector(IconMeaning.Shiny, onSelection = shinyOn), targetDp = 20.dp, contentDescription = null) }, role = Role.Checkbox)
                    onChange?.let { HeaderChipButton("Change", PixelIcons.swap, it, spoken = "Change $baseName") }
                    onCalc?.let { HeaderChipButton("Calc", PixelIcons.calc, it, spoken = "Open $baseName in the calc") }
                }
            }
        }
    }
    if (asking && mega != null) ActionSheet("Which Mega?", mega.stones.map { stone -> SheetAction(megaName(stone), PixelIcons.sparkle) { onMega(stone) } }, { asking = false })
}

/** The ⋯ menu's Mega row words for [mega] holding [held]: off with one stone, off with a choice, or on. */
internal fun megaMenuRow(mega: MegaToggle, held: String, stoneName: (String) -> String): Pair<String, String> = when {
    mega.on -> "Undo Mega Evolution" to "Takes off ${stoneName(held)}"
    mega.stones.size == 1 -> "Mega Evolve" to "Gives it ${stoneName(held)}"
    else -> "Mega Evolve" to "Choose a Mega Stone"
}

/** The ⋯ menu's Shiny row label. */
internal fun shinyMenuLabel(shiny: Boolean): String = if (shiny) "Turn shiny off" else "Turn shiny on"

/**
 * The compact header's toggles as ⋯ menu rows (wave 3 follow-up): Mega (when it has one) and Shiny, so they work without scrolling
 * up to the full header. [onChooseMega] opens "Which Mega?" when there are two stones.
 */
internal fun headerToggleActions(
    view: SlotView, stoneName: (String) -> String, onMega: (String?) -> Unit, onChooseMega: () -> Unit, onShiny: (Boolean) -> Unit,
): List<SheetAction> = buildList {
    val mega = megaToggle(view)
    val held = mega?.stones?.firstOrNull { it == view.slot.item } ?: mega?.stones?.first()
    if (mega != null && held != null) {
        val (label, detail) = megaMenuRow(mega, held, stoneName)
        add(SheetAction(label, PixelIcons.sparkle, detail) {
            when {
                mega.on -> onMega(null)
                mega.stones.size == 1 -> onMega(held)
                else -> onChooseMega()
            }
        })
    }
    add(SheetAction(shinyMenuLabel(view.slot.shiny), IconMeaning.Shiny) { onShiny(!view.slot.shiny) })
}

/** The page's back arrow: a bare 48dp target at the header's start, as on every pushed page. */
@Composable
private fun BackArrow(onBack: () -> Unit) = PixelIconButton(PixelIcons.back, "Back to the team", onBack, boxed = false)

/** The second row lines up with the sprite when the back arrow leads the first: the 48dp arrow and its 8dp gap. */
private val BACK_INDENT = 56.dp

/** The compact header's Undo tile: smaller than the 48dp default; its tap target stays 48dp. */
private val HEADER_TILE = 36.dp
