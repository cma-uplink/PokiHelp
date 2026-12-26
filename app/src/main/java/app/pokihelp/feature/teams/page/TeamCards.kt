package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.StatusGlyphs
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.SlotView
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

/** Names show only when the longest of the six fits its own cell, so none is ever cut. */
internal fun stripShowsNames(widestNamePx: Float, cellPx: Float): Boolean = widestNamePx <= cellPx

/**
 * How many cells slot [slot] is drawn away from its place while the member from [from] is held over [over]: the one under the
 * finger slides into the held one's place, showing the swap the drop will make; the rest stay put.
 */
internal fun swapPreviewShift(slot: Int, from: Int, over: Int): Int = if (slot == over && over != from) from - over else 0

/** Where a dropped member settles, px from its own place: the middle of the [to] cell ([cellW] = cell and gap). */
internal fun settleOffset(from: Int, to: Int, cellW: Float, rtl: Boolean): Float = (to - from) * cellW * (if (rtl) -1 else 1)

/** A held member is drawn this much bigger, lifted off the row. */
internal const val LIFT_SCALE = 1.12f

/** The swap a drop asked for, kept on screen until the team comes back with it (slot species [before] the swap). */
private data class PendingSwap(val from: Int, val to: Int, val before: List<String?>)

fun Team.withSlotsSwapped(a: Int, b: Int): Team =
    copy(slots = slots.mapIndexed { i, s -> when (i) { a -> slots[b]; b -> slots[a]; else -> s } })

/**
 * The six as one row of members: sprite, held item, a to-do mark and (when the longest name fits) the name. [compact]: the header
 * shrunk by a scroll, a 40 dp strip of mini sprites with no names or items (A6). Tap opens [onOpen]; hold and drag (or TalkBack's
 * "Move to slot") moves one with [onSwap]. [trailing]: a 48dp action at the row's end (the shrunk header's Undo).
 */
@Composable
internal fun TeamStrip(
    slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, compact: Boolean, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit,
    modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    var dragged by remember { mutableStateOf<Int?>(null) }
    var by by remember { mutableFloatStateOf(0f) }
    // Item 14: the slot the held member is over (the others show the swap live), and a dropped swap until the team has it.
    var over by remember { mutableIntStateOf(-1) }
    var pending by remember { mutableStateOf<PendingSwap?>(null) }
    var settling by remember { mutableStateOf(false) }
    val swap by rememberUpdatedState(onSwap)
    val fire by rememberUpdatedState(rememberFeedback()) // follows the Haptics and Sounds settings
    val reduced = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ids = slots.map { it.species?.id }
    val currentIds by rememberUpdatedState(ids)
    // The drop's swap shows until the new order arrives (or a second at most), so the row never flashes back to the old order.
    val held = pending?.takeIf { it.before == ids }
    if (pending != null && held == null) SideEffect { pending = null }
    LaunchedEffect(pending) { if (pending != null) { delay(1000); pending = null } }
    val step: FiniteAnimationSpec<Float> = if (reduced) snap() else tween(PokiMotion.tabFadeMs, easing = PokiMotion.stepEasing(3))
    val settleSpec by rememberUpdatedState(step) // read by the drag handler, which outlives a reduced-motion change
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.W500, letterSpacing = (-0.03).em)
    val names = slots.map { it.species?.let(::displayName) ?: "Add" }
    BoxWithConstraints(modifier.fillMaxWidth().background(c.background), contentAlignment = Alignment.TopCenter) {
        val rowWidth = minOf(maxWidth, 560.dp)
        val endRoom = if (trailing != null) TRAILING + STRIP_GAP else 0.dp
        val cellPx = with(density) { ((rowWidth - STRIP_SIDE * 2 - endRoom - STRIP_GAP * (TEAM_SIZE - 1)) / TEAM_SIZE).toPx() }
        val gapPx = with(density) { STRIP_GAP.toPx() }
        val showNames = !compact && remember(names, nameStyle, measurer, density) {
            names.maxOf { measurer.measure(it, nameStyle, softWrap = false, maxLines = 1).size.width }.toFloat()
        }.let { stripShowsNames(it, cellPx) }
        val sprite = if (compact) 40.dp else 48.dp
        Row(
            Modifier.width(rowWidth).padding(start = STRIP_SIDE, end = if (trailing != null) STRIP_SIDE - 8.dp else STRIP_SIDE, top = 4.dp, bottom = if (compact) 8.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(STRIP_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            slots.forEachIndexed { i, v ->
                val species = v.species
                val unfinished = isUnfinished(v, rules)
                val words = cardWords(i, species?.let(::displayName), v.itemName.takeIf { v.slot.item != null }, unfinished)
                // The slot under the held member steps into its place while the finger is over it (stepped; snaps under reduced motion).
                val preview by animateFloatAsState(
                    dragged?.let { d -> swapPreviewShift(i, d, over) * (cellPx + gapPx) * (if (rtl) -1 else 1) } ?: 0f, step, label = "swapPreview",
                )
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp).zIndex(if (dragged == i) 1f else 0f)
                        .graphicsLayer {
                            translationX = when {
                                dragged == i -> by
                                held != null && i == held.from -> settleOffset(held.from, held.to, cellPx + gapPx, rtl)
                                held != null && i == held.to -> settleOffset(held.to, held.from, cellPx + gapPx, rtl)
                                dragged != null -> preview
                                else -> 0f
                            }
                            // Lifted while held and while it settles: bigger, on top of the row.
                            val lift = if (dragged == i) LIFT_SCALE else 1f
                            scaleX = lift; scaleY = lift
                        }
                        .pointerInput(i, species?.id, rtl) {
                            if (species == null) return@pointerInput
                            val cell = size.width + gapPx
                            // Ends a drag: the member settles on [to] in steps, then the swap is asked for and held on screen until it lands.
                            val drop = { to: Int ->
                                settling = true
                                scope.launch {
                                    animate(by, settleOffset(i, to, cell, rtl), animationSpec = settleSpec) { v, _ -> by = v }
                                    if (to != i) {
                                        pending = PendingSwap(i, to, currentIds)
                                        swap(i, to)
                                        fire(Feedback.Success)
                                    }
                                    dragged = null; over = -1; settling = false
                                }
                            }
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    if (!settling) { dragged = i; by = 0f; over = i; fire(Feedback.Select) }
                                },
                                onDragCancel = { if (dragged == i) drop(i) },
                                onDragEnd = { if (dragged == i) drop(dropTarget(i, by, cell, rtl)) },
                            ) { change, amount ->
                                change.consume()
                                if (dragged != i) return@detectDragGesturesAfterLongPress
                                by += amount.x
                                val now = dropTarget(i, by, cell, rtl)
                                if (now != over) { over = now; fire(Feedback.Step) } // one tick per slot crossed
                            }
                        }
                        .clearAndSetSemantics {
                            contentDescription = words
                            role = Role.Button
                            onClick(if (species == null) "Pick a Pokémon" else "Edit") { onOpen(i); true }
                            if (species != null) customActions = (0 until TEAM_SIZE).filter { it != i }
                                .map { to -> CustomAccessibilityAction("Move to slot ${to + 1}") { swap(i, to); true } }
                        }
                        .pixelClickable { onOpen(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(sprite), contentAlignment = Alignment.Center) {
                        val look = slotLook(v)
                        if (look != null) {
                            SpriteSlot(look.spriteId, look.types.first(), sprite, shiny = look.shiny, contentDescription = null, peekable = false) // long press drags the slot
                            if (!compact) v.slot.item?.let { ItemTile(it, megaTypes[it], Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 3.dp), size = 20.dp) }
                        } else {
                            Box(Modifier.size(sprite).pixelSurface(PixelShapes.c4, MaterialTheme.pokiColors.raisedFill), contentAlignment = Alignment.Center) { PixelIcon(PixelIcons.plus, null) }
                        }
                        if (unfinished) Box(
                            Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp).size(18.dp)
                                .pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.warningContainer),
                            contentAlignment = Alignment.Center,
                        ) { PixelIcon(StatusGlyphs.watch, null, size = 12.dp, tint = MaterialTheme.pokiColors.onWarningContainer) } // Watch: the status system's "!"
                    }
                    // One line, never wrapped or cut: when the longest name would not fit, no names show at all.
                    if (showNames) Text(names[i], style = nameStyle, color = if (species == null) c.onSurfaceVariant else c.onSurface, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            trailing?.invoke()
        }
    }
}

/** The trailing action's width in the strip: one 48dp target. */
private val TRAILING = 48.dp
