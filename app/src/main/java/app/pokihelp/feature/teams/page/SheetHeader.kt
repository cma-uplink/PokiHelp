package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.components.MiniTag
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.teams.SlotView

/** The Mega toggle's state: [stones] the Pokémon can use (sorted by id), [on] while its Mega form is the one it battles as. Null: it has no Mega. */
data class MegaToggle(val on: Boolean, val stones: List<String>)

internal fun megaToggle(view: SlotView): MegaToggle? =
    if (view.stones.isEmpty()) null else MegaToggle(on = view.form?.isMega == true, stones = view.stones.sorted())

/**
 * The slot editor's header (T10): back, the picture, the name over its type tags, Undo and the menu at the end, then one line of small
 * buttons: Shiny, Change, Calc and, for a Pokémon with a Mega, Mega. The small buttons stop growing with the font at 15sp, so all four
 * stay on one line. [compact]: once the page has scrolled, one row of back, picture, name, Undo and menu; Mega and Shiny head the menu
 * then ([headerToggleActions]). [side] is the room beside the icon buttons, [pad] beside the small buttons.
 * [onMega] gives the stone to hold, or null to take it off; [onChooseMega] asks which when there are two. [onOpenPage] opens the
 * Pokémon's page from its picture.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SheetHeader(
    view: SlotView, look: SlotLook, compact: Boolean, canUndo: Boolean,
    onUndo: () -> Unit, onMega: (String?) -> Unit, onChooseMega: () -> Unit, onShiny: (Boolean) -> Unit, onMore: () -> Unit,
    onBack: () -> Unit, onChange: () -> Unit, onCalc: () -> Unit, onOpenPage: () -> Unit,
    stoneName: (String) -> String = { it }, baseName: String = look.name, side: Dp = 4.dp, pad: Dp = screenPadding(), /** The team's main Pokémon: a small tag says so. */ main: Boolean = false,
) {
    val t = MaterialTheme.pokiType
    val reduced = rememberReducedMotion()
    val pageWords = "Open ${look.name}'s page"
    val toPage = Modifier.pixelClickable(onClickLabel = pageWords, role = Role.Button, onClick = onOpenPage).semantics { contentDescription = pageWords }
    val actions: @Composable () -> Unit = {
        PixelIconButton(Glyphs.undo.icon, "Undo", onUndo, enabled = canUndo, boxed = false, iconSize = UNDO_ICON)
        PixelIconButton(PixelIcons.more, "More for $baseName", onMore, boxed = false)
    }
    Column(Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else tween(Motion.glideMs))) {
        if (compact) BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = side)) {
            // One line: the name shrinks to the caption size, and the picture steps aside before the name is cut with "…".
            val plan = compactName(look.name.length, maxWidth.value, 3, t.cardTitle.fontSize.value, t.caption.fontSize.value, LocalDensity.current.fontScale)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                BackArrow(onBack)
                Row(Modifier.weight(1f).heightIn(min = 48.dp).then(toPage), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    if (plan.sprite) SpriteSlot(look.spriteId, look.types.first(), Sprites.inline, shiny = look.shiny, contentDescription = null)
                    FitText(look.name, t.cardTitle, Modifier.weight(1f).realName(look.name))
                }
                actions()
            }
        } else {
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(start = side, end = side, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackArrow(onBack)
                    SpriteSlot(look.spriteId, look.types.first(), Sprites.hero, toPage, shiny = look.shiny, contentDescription = null)
                    Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitText(look.name, t.title, Modifier.fillMaxWidth().padding(end = ACTIONS_ROOM).realName(look.name)) // one line, clear of Undo and the menu
                        TypeChipFlow(gap = 8.dp) { look.types.forEach { TypeChip(it, size = ChipSize.Full) }; if (main) MiniTag("Main") }
                    }
                }
                Row(Modifier.align(Alignment.TopEnd).padding(end = side)) { actions() }
            }
            SmallButtons(view, look, stoneName, baseName, pad, onMega, onChooseMega, onShiny, onChange, onCalc)
        }
    }
}

/** Shiny, Change, Calc and Mega on one line of 56: raised 40dp buttons, Shiny and Mega in the selection's ink while they are on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmallButtons(
    view: SlotView, look: SlotLook, stoneName: (String) -> String, baseName: String, side: Dp,
    onMega: (String?) -> Unit, onChooseMega: () -> Unit, onShiny: (Boolean) -> Unit, onChange: () -> Unit, onCalc: () -> Unit,
) {
    val mega = megaToggle(view)
    val held = mega?.stones?.firstOrNull { it == view.slot.item } ?: mega?.stones?.first()
    val shinyOn = view.slot.shiny
    val density = LocalDensity.current
    val large = isLargeText()
    val pad = if (large) narrowPad(6.dp, 4.dp) else narrowPad(10.dp, 6.dp)
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, SMALL_BUTTON_SCALE))) {
        LabelGroup(pixel = false) {
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = side, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                PixelFilterChip(
                    "Shiny", shinyOn, { onShiny(!shinyOn) }, pad = pad,
                    leading = { PixelImage(appIconVector(IconMeaning.Shiny, onSelection = shinyOn), targetDp = 16.dp, contentDescription = null) },
                )
                PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, maxLines = 1, spokenText = "Change $baseName", size = PixelButtonSize.Compact, pad = pad)
                PixelButton("Calc", onCalc, style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, maxLines = 1, spokenText = "Open $baseName in the calc", size = PixelButtonSize.Compact, pad = pad)
                if (mega != null && held != null) PixelFilterChip(
                    "Mega", mega.on, { if (mega.on) onMega(null) else if (mega.stones.size == 1) onMega(held) else onChooseMega() }, pad = pad,
                    spoken = if (mega.on) "Mega Evolve, holds ${stoneName(held)}" else if (mega.stones.size == 1) "Mega Evolve, give ${stoneName(held)}" else "Mega Evolve, choose a Mega Stone",
                )
            }
        }
    }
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

/** The room Undo and the menu take over the name. */
private val ACTIONS_ROOM = 84.dp
/** Undo's drawing: 14dp high. */
private val UNDO_ICON = 14.dp
/** The small buttons' words grow to 15sp and no further. */
private const val SMALL_BUTTON_SCALE = 15f / 13f
