package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.SlotView
import kotlin.math.roundToInt

private val STRIP_GAP = 6.dp
private val STRIP_SIDE = 16.dp

/** A filled slot that still misses a move, item or ability, or has Stat Points to spend. Ditto knows one move, so one is enough. */
fun isUnfinished(v: SlotView, rules: Rules): Boolean = v.slot.speciesId != null &&
    (v.slot.item == null || v.slot.ability == null || v.slot.moves.count { it != null } < minOf(MOVES_PER_SLOT, v.learnable.size) || v.slot.sp.total < rules.maxSpTotal)

/** What TalkBack says for a card. */
internal fun cardWords(index: Int, name: String?, item: String?, unfinished: Boolean): String =
    if (name == null) "Slot ${index + 1}, empty. Pick a Pokémon"
    else "Slot ${index + 1}, $name, ${item ?: "no item"}" + if (unfinished) ", unfinished" else ""

/** The slot under a member from [index] let go [dx] px away, in cells of [cellW] (cell and gap); past the edge, the nearest one. Right is slot 1 in RTL. */
internal fun dropTarget(index: Int, dx: Float, cellW: Float, rtl: Boolean = false): Int =
    (index + (dx / cellW).roundToInt() * (if (rtl) -1 else 1)).coerceIn(0, TEAM_SIZE - 1)

/** Names show only when the longest of the six fits its cell, or a gap beside it. */
internal fun stripShowsNames(widestNamePx: Float, cellPx: Float, gapPx: Float): Boolean = widestNamePx <= cellPx + gapPx

fun Team.withSlotsSwapped(a: Int, b: Int): Team =
    copy(slots = slots.mapIndexed { i, s -> when (i) { a -> slots[b]; b -> slots[a]; else -> s } })

/**
 * The six as one row of members: sprite, held item, a to-do mark and (when the longest name fits) the name. [compact]: the header
 * shrunk by a scroll, sprites at 40 dp and no names or items. Tap opens [onOpen]; hold and drag (or TalkBack's "Move to slot") moves one with [onSwap].
 */
@Composable
internal fun TeamStrip(
    slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, compact: Boolean, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    var dragged by remember { mutableStateOf<Int?>(null) }
    var by by remember { mutableFloatStateOf(0f) }
    val swap by rememberUpdatedState(onSwap)
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.W500, letterSpacing = (-0.03).em)
    val names = slots.map { it.species?.let(::displayName) ?: "Add" }
    BoxWithConstraints(modifier.fillMaxWidth().background(c.background), contentAlignment = Alignment.TopCenter) {
        val rowWidth = minOf(maxWidth, 560.dp)
        val cellPx = with(density) { ((rowWidth - STRIP_SIDE * 2 - STRIP_GAP * (TEAM_SIZE - 1)) / TEAM_SIZE).toPx() }
        val gapPx = with(density) { STRIP_GAP.toPx() }
        val showNames = !compact && remember(names, nameStyle, measurer, density) {
            names.maxOf { measurer.measure(it, nameStyle, softWrap = false, maxLines = 1).size.width }.toFloat()
        }.let { stripShowsNames(it, cellPx, gapPx) }
        val sprite = if (compact) 40.dp else 48.dp
        Row(
            Modifier.width(rowWidth).padding(start = STRIP_SIDE, end = STRIP_SIDE, top = 4.dp, bottom = if (compact) 8.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(STRIP_GAP),
        ) {
            slots.forEachIndexed { i, v ->
                val species = v.species
                val unfinished = isUnfinished(v, rules)
                val words = cardWords(i, species?.let(::displayName), v.itemName.takeIf { v.slot.item != null }, unfinished)
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp).zIndex(if (dragged == i) 1f else 0f)
                        .graphicsLayer { if (dragged == i) translationX = by }
                        .pointerInput(i, species?.id, rtl) {
                            if (species == null) return@pointerInput
                            val cell = size.width + gapPx
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragged = i; by = 0f; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragCancel = { dragged = null },
                                onDragEnd = {
                                    val to = dropTarget(i, by, cell, rtl)
                                    dragged = null
                                    if (to != i) swap(i, to)
                                },
                            ) { change, amount -> change.consume(); by += amount.x }
                        }
                        .clearAndSetSemantics {
                            contentDescription = words
                            role = Role.Button
                            onClick(if (species == null) "Pick a Pokémon" else "Edit") { onOpen(i); true }
                            if (species != null) customActions = (0 until TEAM_SIZE).filter { it != i }
                                .map { to -> CustomAccessibilityAction("Move to slot ${to + 1}") { swap(i, to); true } }
                        }
                        .clickable { onOpen(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(sprite), contentAlignment = Alignment.Center) {
                        val look = slotLook(v)
                        if (look != null) {
                            SpriteSlot(look.spriteId, look.types.first(), sprite, shiny = look.shiny, contentDescription = null)
                            if (!compact) v.slot.item?.let { ItemTile(it, megaTypes[it], Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 3.dp), size = 20.dp) }
                        } else {
                            Box(Modifier.size(sprite).pixelSurface(PixelShapes.c4, MaterialTheme.pokiColors.raisedFill), contentAlignment = Alignment.Center) { PixelIcon(PixelIcons.plus, null) }
                        }
                        if (unfinished) Box(
                            Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp).size(18.dp)
                                .pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.warningContainer),
                            contentAlignment = Alignment.Center,
                        ) { PixelIcon(PixelIcons.warn, null, tint = MaterialTheme.pokiColors.onWarningContainer) }
                    }
                    // One line, never wrapped or cut: when the longest name would not fit, no names show at all.
                    if (showNames) Text(names[i], style = nameStyle, color = if (species == null) c.onSurfaceVariant else c.onSurface, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
