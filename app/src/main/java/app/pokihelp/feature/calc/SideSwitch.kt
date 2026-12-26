package app.pokihelp.feature.calc

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.unselectedInk
import app.pokihelp.core.designsystem.components.SelectedNotch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.round
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest

/**
 * What a screen reader hears for a side tile: the side, name, item and nature (the visual line under the name is gone, C9). The open
 * side's state is its state description ([SIDE_EDITING], the visual tag's word), not "selected" in the label.
 */
internal fun sideTileSpoken(side: CalcSide, name: String, item: String, nature: String): String =
    "${if (side == CalcSide.ATTACKER) "Attacker" else "Defender"}, $name, $item, $nature"

internal const val SIDE_EDITING = "Editing"

/** The hint inside the side tile that is not open. */
internal const val SIDE_HINT = "Tap to edit"

/** 40dp sprite on a normal tile, 32dp when the tile is under 150dp wide. */
internal fun sideSpriteDp(tileWidthDp: Float): Float = if (tileWidthDp >= 150f) 40f else 32f

/**
 * The eyebrow and name sit beside the sprite only when both fit there at full size (padding 8 + 6, the sprite, an 8 dp gap,
 * the 16 dp chevron and its gap); else the eyebrow takes the tile's top line and the name gets the room beside the sprite.
 */
internal fun sideTileStacked(tileWidthDp: Float, spriteDp: Float, eyebrowDp: Float, nameDp: Float): Boolean {
    val column = tileWidthDp - 8f - 6f - spriteDp - 8f - 16f - 8f
    return eyebrowDp > column || nameDp > column
}

/** Steps of the swap's criss-cross: the shared-element count, over its time. */
internal const val CROSS_STEPS = PokiMotion.sharedElementSteps

/**
 * Where a side tile is drawn [progress] 0..1 into the criss-cross after a swap (item 16), px from its place, in whole steps:
 * it starts on the other side ([distancePx] away, the attacker coming from the defender's side) and arcs over (attacker) or
 * under (defender) by up to [liftPx] on its way back. [rtl] mirrors the sides.
 */
internal fun crissCross(progress: Float, distancePx: Float, liftPx: Float, attacker: Boolean, rtl: Boolean): Pair<Float, Float> {
    val q = if (progress <= 0f) 0f else if (progress >= 1f) 1f else ceil(progress * CROSS_STEPS) / CROSS_STEPS
    val side = (if (attacker) 1f else -1f) * (if (rtl) -1f else 1f)
    val arc = sin(PI * q).toFloat() * liftPx * (if (attacker) -1f else 1f)
    return round(side * distancePx * (1f - q)) + 0f to round(arc) + 0f // + 0f: never -0, which reads as a different Float
}

/** Did the pair of Pokémon go from [before] to its mirror image, i.e. did a swap land? */
internal fun swapLanded(before: Pair<String, String>, now: Pair<String, String>): Boolean =
    before.first != before.second && now == before.second to before.first

/** The criss-cross's state: a swap asked for ([armed]), the pair last shown, and the run's progress (1 = still). */
@Stable
private class SwapCross(var last: Pair<String, String>) {
    var armed = false
    var progress by mutableFloatStateOf(1f)
    var run by mutableIntStateOf(0)
}

/**
 * Attacker tile, swap, defender tile (frames 21, 22). The selected tile shows the side whose panel is open; tapping it again
 * changes that Pokémon. The row takes its tallest tile's height, so the two always match.
 */
@Composable
internal fun SideSwitch(
    state: CalcUiState, selected: CalcSide, onSelect: (CalcSide) -> Unit, onChangePokemon: (CalcSide) -> Unit, onSwap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Measured out here: the sprite size needs the tile width, and a BoxWithConstraints inside an intrinsic-height Row would crash.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val tileWidth = (maxWidth - 48.dp - 4.dp) / 2
        val sprite = sideSpriteDp(tileWidth.value).dp
        // Both tiles take the same layout, decided from the wider eyebrow and the longer name.
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val type = MaterialTheme.pokiType
        val eyebrow = maxOf(measurer.widthDp("ATTACKER", type.eyebrow, density), measurer.widthDp("DEFENDER", type.eyebrow, density))
        val nameStyle = type.body.copy(fontWeight = FontWeight.SemiBold)
        val name = maxOf(measurer.widthDp(displayName(state.attacker.species), nameStyle, density), measurer.widthDp(displayName(state.defender.species), nameStyle, density))
        val stacked = sideTileStacked(tileWidth.value, sprite.value, eyebrow, name)
        // Item 16: when a swap lands (the new pair can arrive a frame or more after the tap) the tiles cross to their new sides.
        val reduced = rememberReducedMotion()
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val pair = state.attacker.species.id to state.defender.species.id
        val cross = remember { SwapCross(pair) }
        // Before the swapped tiles are first drawn, so they never flash in place.
        SideEffect {
            if (pair == cross.last) return@SideEffect
            val landed = cross.armed && swapLanded(cross.last, pair)
            cross.last = pair; cross.armed = false
            if (landed && !reduced) { cross.progress = 0f; cross.run++ }
        }
        LaunchedEffect(cross, reduced) {
            if (reduced) { cross.progress = 1f; return@LaunchedEffect }
            snapshotFlow { cross.run }.collectLatest {
                if (cross.progress < 1f) animate(0f, 1f, animationSpec = tween(PokiMotion.sharedElementMs, easing = LinearEasing)) { v, _ -> cross.progress = v }
            }
        }
        val distance = with(density) { (tileWidth + 48.dp + 4.dp).toPx() } // the other tile's place: a tile, the swap button and both gaps
        val lift = with(density) { 8.dp.toPx() }
        val crossing = { attacker: Boolean ->
            Modifier.zIndex(if (attacker) 1f else 0f).graphicsLayer {
                val (x, y) = crissCross(cross.progress, distance, lift, attacker, rtl)
                translationX = x; translationY = y
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            SideTile(CalcSide.ATTACKER, state, selected == CalcSide.ATTACKER, sprite, stacked, onSelect, onChangePokemon, Modifier.weight(1f).fillMaxHeight().then(crossing(true)))
            SideSwapButton(state.canSwap) { cross.armed = true; onSwap() }
            SideTile(CalcSide.DEFENDER, state, selected == CalcSide.DEFENDER, sprite, stacked, onSelect, onChangePokemon, Modifier.weight(1f).fillMaxHeight().then(crossing(false)))
        }
    }
}

/** The swap button's word shows up to 1.5× text; past that it no longer fits the 48 dp column. */
internal fun swapWordShown(fontScale: Float): Boolean = fontScale <= 1.5f

/** B14: a sideways ⇄ (the swap glyph turned a quarter) over the word "Swap", in the 48dp column between the tiles. */
@Composable
private fun SideSwapButton(enabled: Boolean, onSwap: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ink = if (enabled) c.onSurface else c.onSurface.copy(alpha = 0.38f)
    Column(
        Modifier.width(48.dp).heightIn(min = 48.dp)
            .pixelClickable(role = Role.Button, enabled = enabled, onClick = onSwap)
            .clearAndSetSemantics { contentDescription = "Swap attacker and defender"; role = Role.Button; if (enabled) onClick { onSwap(); true } else disabled() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        PixelIcon(PixelIcons.swap, null, Modifier.rotate(90f), tint = ink)
        // The column stays 48 dp so the tiles keep their width; at very large text the word would spill onto the defender tile,
        // so the glyph stands alone there (the button still says "Swap attacker and defender").
        if (swapWordShown(LocalDensity.current.fontScale)) Text("Swap", style = MaterialTheme.pokiType.caption, color = ink, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun SideTile(
    side: CalcSide, state: CalcUiState, selected: Boolean, sprite: Dp, stacked: Boolean, onSelect: (CalcSide) -> Unit, onChangePokemon: (CalcSide) -> Unit,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val attacker = side == CalcSide.ATTACKER
    val view = if (attacker) state.attacker else state.defender
    val s = if (attacker) state.inputs.attacker else state.inputs.defender
    val name = displayName(view.species)
    val spoken = sideTileSpoken(side, name, view.itemName, s.nature.displayName)
    val who = if (attacker) "attacker" else "defender"
    val label = if (selected) "Change Pokémon" else "Show the $who panel"
    val tap = { if (selected) onChangePokemon(side) else onSelect(side) }
    // The Pro rows are denser: the tile follows the density's row minimum there, else the design's 60dp.
    val dense = LocalDenseTokens.current.rowMin
    val minHeight = if (dense < 48.dp) dense else 60.dp
    // Wave 3 (items 9, 17a): the open side wears the app's one selection look, the ink fill with the corner notch (cream by night),
    // like a segmented control; the other stays on the raised fill with "Tap to edit" under its name. No tags on the border any
    // more, so nothing can collide with the eyebrow at large text; TalkBack still says "Editing" for the open side.
    val pick = MaterialTheme.selection
    Box(modifier) {
    PixelSurface(
        Modifier.fillMaxSize().heightIn(min = minHeight)
            .semantics {
                // The open tile is a Button whose state says "Editing"; a selected flag on a Button would read as "checked".
                if (!selected) this.selected = false else stateDescription = SIDE_EDITING
                onClick(label) { tap(); true }
            },
        shape = PixelShapes.c6, color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else c.onSurface,
        // A selected Tab exposes no click to TalkBack, so the open side is a Button: its tap changes the Pokémon.
        border = if (selected) pick.fill else c.outline, onClick = tap, role = if (selected) Role.Button else Role.Tab,
    ) {
        if (selected) SelectedNotch(pick.notch)
        // Eyebrow and name keep one line each: the name shrinks to the caption size, then ends in "…" (the tile says it in full).
        val eyebrowInk = if (selected) pick.content.copy(alpha = 0.8f) else c.onSurfaceVariant
        val eyebrow: @Composable (Modifier) -> Unit = { m ->
            Text(if (attacker) "ATTACKER" else "DEFENDER", m, style = MaterialTheme.pokiType.eyebrow, color = eyebrowInk, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        val shownName: @Composable (Modifier) -> Unit = { m -> FitText(name, MaterialTheme.pokiType.body, m, fontWeight = FontWeight.SemiBold) }
        // The other side's hint under its name (wave 3 follow-up): one line in the body face, shrinking, then "…"; the open side has none.
        val hintInk = unselectedInk(c.onSurface, MaterialTheme.pokiColors.raisedFill)
        val hint: @Composable () -> Unit = { if (!selected) FitText(SIDE_HINT, MaterialTheme.pokiType.body, color = hintInk) }
        val spriteSlot: @Composable () -> Unit = {
            SpriteSlot(view.species.spriteId, view.species.types.first(), sprite, shiny = shownShiny(side, s), contentDescription = null)
        }
        val content = Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 4.dp)
            .clearAndSetSemantics { contentDescription = spoken }
        if (stacked) Column(content.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                eyebrow(Modifier.weight(1f))
                if (selected) PixelIcon(PixelIcons.chevronDown, null)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                spriteSlot()
                Column(Modifier.weight(1f)) {
                    shownName(Modifier)
                    hint()
                }
            }
        } else Row(content, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            spriteSlot()
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                eyebrow(Modifier)
                shownName(Modifier)
                hint()
            }
            if (selected) PixelIcon(PixelIcons.chevronDown, null)
        }
        // The open side is the selection ink, not a gold bar: gold stays with the one main action (A1).
    }
    }
}
