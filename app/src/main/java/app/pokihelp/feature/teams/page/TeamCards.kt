package app.pokihelp.feature.teams.page

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.spriteFrameShape
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.SlotView
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A filled slot that still misses a move, item or ability, or has Stat Points to spend. Ditto knows one move, so one is enough. */
fun isUnfinished(v: SlotView, rules: Rules): Boolean = v.slot.speciesId != null &&
    (v.slot.item == null || v.slot.ability == null || v.slot.moves.count { it != null } < minOf(MOVES_PER_SLOT, v.learnable.size) || v.slot.sp.total < rules.maxSpTotal)

/** What TalkBack says for a card. */
internal fun cardWords(index: Int, name: String?, item: String?, unfinished: Boolean, check: Boolean = false): String =
    if (name == null) "Slot ${index + 1}, empty. Pick a Pokémon"
    else "Slot ${index + 1}, $name, ${item ?: "no item"}" + (if (unfinished) ", unfinished" else "") + if (check) ", its set has something to check" else ""

/** The slot under a member from [index] let go [dx] px away, in cells of [cellW] (cell and gap); past the edge, the nearest one. Right is slot 1 in RTL. */
internal fun dropTarget(index: Int, dx: Float, cellW: Float, rtl: Boolean = false): Int =
    (index + (dx / cellW).roundToInt() * (if (rtl) -1 else 1)).coerceIn(0, TEAM_SIZE - 1)

/** Where a dropped member settles, px from its own place: the middle of the [to] cell ([cellW] = cell and gap). */
internal fun settleOffset(from: Int, to: Int, cellW: Float, rtl: Boolean): Float = (to - from) * cellW * (if (rtl) -1 else 1)

/** The swap a drop asked for, kept on screen until the team comes back with it (slot species [before] the swap). */
private data class PendingSwap(val before: List<String?>)

fun Team.withSlotsSwapped(a: Int, b: Int): Team =
    copy(slots = slots.mapIndexed { i, s -> when (i) { a -> slots[b]; b -> slots[a]; else -> s } })

/** Where the six stand: in a row of their own under the bar, or in the bar itself, small (scrolled) or full size (a wide page). */
internal enum class StripPlace(val sprite: Dp, val gap: Dp) {
    ROW(Sprites.party, 8.dp), BAR(Sprites.inline, 4.dp), WIDE_BAR(Sprites.party, 8.dp);

    /** All six and the gaps between them. */
    val width: Dp get() = sprite * TEAM_SIZE + gap * (TEAM_SIZE - 1)
}

/** The sprite's side on a strip [widthDp] wide: [place]'s own, or the whole dp that still lets six stand beside each other. */
internal fun stripSprite(widthDp: Float, place: StripPlace): Int =
    minOf(place.sprite.value, floor((widthDp - place.gap.value * (TEAM_SIZE - 1)) / TEAM_SIZE)).toInt()

/** A held member is this much larger than its slot, and stands this much higher than the row. */
internal val LIFT_GROW = 8.dp
private val LIFT_UP = 14.dp

/**
 * The six as one row of sprites with the held item and a to-do mark; an empty slot is a raised tile with a plus. Tap opens [onOpen];
 * hold and drag moves one with [onSwap]: it grows and follows the finger, its place stays empty and the slot it would go to gets an
 * edge. TalkBack has "Move left" and "Move right" for the same.
 */
@Composable
internal fun TeamStrip(
    slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, place: StripPlace, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit, modifier: Modifier = Modifier,
    flagged: Set<Int> = emptySet(), // slots with something in the set check
) {
    var dragged by remember { mutableStateOf<Int?>(null) }
    var by by remember { mutableFloatStateOf(0f) }
    // Item 14: the slot the held member is over, and a dropped swap until the team has it.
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
    // The held member stays on its new place until the new order arrives (or a second at most), so the row never flashes back.
    if (pending != null && pending?.before != ids) SideEffect { pending = null; dragged = null; over = -1 }
    LaunchedEffect(pending) { if (pending != null) { delay(1000); pending = null; dragged = null; over = -1 } }
    val step: FiniteAnimationSpec<Float> = if (reduced) snap() else tween(PokiMotion.tabFadeMs, easing = PokiMotion.stepEasing(3))
    val settleSpec by rememberUpdatedState(step) // read by the drag handler, which outlives a reduced-motion change
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val side = stripSprite(maxWidth.value, place).dp
        val cell = with(density) { (side + place.gap).toPx() }
        Row(horizontalArrangement = Arrangement.spacedBy(place.gap), verticalAlignment = Alignment.CenterVertically) {
            slots.forEachIndexed { i, v ->
                val species = v.species
                val words = cardWords(i, species?.let(::displayName), v.itemName.takeIf { v.slot.item != null }, isUnfinished(v, rules), i in flagged)
                Box(
                    Modifier.size(side, 48.dp)
                        .pointerInput(i, species?.id, rtl, cell) {
                            if (species == null) return@pointerInput
                            // Ends a drag: the member settles on [to] in steps, then the swap is asked for and held on screen until it lands.
                            val drop = { to: Int ->
                                settling = true
                                scope.launch {
                                    animate(by, settleOffset(i, to, cell, rtl), animationSpec = settleSpec) { x, _ -> by = x }
                                    if (to != i) {
                                        pending = PendingSwap(currentIds)
                                        swap(i, to)
                                        fire(Feedback.Success)
                                    } else { dragged = null; over = -1 }
                                    settling = false
                                }
                            }
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    if (!settling && pending == null) { dragged = i; by = 0f; over = i; fire(Feedback.LongPress) }
                                },
                                onDragCancel = { if (dragged == i) drop(i) },
                                onDragEnd = { if (dragged == i) drop(dropTarget(i, by, cell, rtl)) },
                            ) { change, amount ->
                                change.consume()
                                if (dragged != i || settling) return@detectDragGesturesAfterLongPress
                                by += amount.x
                                val now = dropTarget(i, by, cell, rtl)
                                if (now != over) { over = now; fire(Feedback.Step) } // one tick per slot crossed
                            }
                        }
                        .clearAndSetSemantics {
                            contentDescription = words
                            role = Role.Button
                            onClick(if (species == null) "Pick a Pokémon" else "Edit") { onOpen(i); true }
                            if (species != null) customActions = listOfNotNull(
                                if (i > 0) CustomAccessibilityAction("Move left") { swap(i, i - 1); true } else null,
                                if (i < TEAM_SIZE - 1) CustomAccessibilityAction("Move right") { swap(i, i + 1); true } else null,
                            )
                        }
                        // While one is held the row is no button: no pressed look on the place it left.
                        .then(if (dragged == null) Modifier.pixelClickable { onOpen(i) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    val look = slotLook(v)
                    if (look == null) EmptySlot(side)
                    else if (dragged == i) Box(Modifier.size(side).pixelSurface(spriteFrameShape(side), MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.outlineVariant))
                    else SlotSprite(v, side, rules, megaTypes, i in flagged)
                    if (dragged != null && over == i && dragged != i) Box(Modifier.requiredSize(side + 6.dp).pixelBorder(2.dp, MaterialTheme.pokiColors.value, spriteFrameShape(side)))
                }
            }
        }
        dragged?.let { i ->
            val grown = side + LIFT_GROW
            // Over the row, never part of its height: the tabs under it stay where they are.
            Box(
                Modifier.zIndex(1f).matchParentSize().wrapContentSize(Alignment.TopStart, unbounded = true).offset(y = (48.dp - side) / 2 - LIFT_UP)
                    .offset { IntOffset((cell * i + by * (if (rtl) -1 else 1) - (LIFT_GROW / 2).toPx()).roundToInt(), 0) }.clearAndSetSemantics {},
            ) {
                Box(Modifier.offset(y = 4.dp).size(grown).background(MaterialTheme.pokiColors.scrim, spriteFrameShape(grown)))
                SlotSprite(slots[i], grown, rules, megaTypes, i in flagged)
            }
        }
    }
}

/**
 * The six in the bar once the header has scrolled away (T2a): 32dp sprites that show who is on the team. The whole strip is one 48dp
 * target back to the top ([onTop]), where each one opens; six targets of their own would be 36dp wide. The sprites are drawn into the
 * empty edge of the buttons beside them; the target is not.
 */
@Composable
internal fun MiniStrip(slots: List<SlotView>, onTop: () -> Unit) {
    val names = slots.mapNotNull { v -> v.species?.let(::displayName) }.joinToString(", ")
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(48.dp).semantics(mergeDescendants = true) { contentDescription = "Your team: $names" }.pixelClickable(role = Role.Button, onClickLabel = "Back to the top", onClick = onTop),
        contentAlignment = Alignment.Center,
    ) {
        val width = minOf(StripPlace.BAR.width, maxWidth + BAR_REACH * 2)
        val side = stripSprite(width.value, StripPlace.BAR).dp
        Row(Modifier.requiredWidth(width).clearAndSetSemantics {}, Arrangement.spacedBy(StripPlace.BAR.gap, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            slots.forEach { v ->
                val look = slotLook(v)
                if (look == null) EmptySlot(side, plus = false, quiet = true) else SpriteSlot(look.spriteId, look.types.first(), side, shiny = look.shiny, contentDescription = null, ownSet = v.slot, tapRetries = false)
            }
        }
    }
}

/** The empty part of the 48dp buttons at both sides of the strip that its sprites may be drawn into. */
private val BAR_REACH = 10.dp

/** One member's sprite. "!" stands for a choice left to make or something in the set check; the Summary says which. */
@Composable
private fun SlotSprite(v: SlotView, side: Dp, rules: Rules, megaTypes: Map<String, List<String>>, flagged: Boolean) {
    val look = slotLook(v) ?: return
    val item = v.slot.item
    SpriteSlot(
        look.spriteId, look.types.first(), side, shiny = look.shiny, contentDescription = null, peekable = false, // a hold drags the slot
        itemId = item, itemMegaTypes = item?.let { megaTypes[it] }, watch = isUnfinished(v, rules) || flagged,
    )
}
