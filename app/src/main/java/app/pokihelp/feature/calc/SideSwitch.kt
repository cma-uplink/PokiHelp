package app.pokihelp.feature.calc

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.selection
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
    // Measured out here: the criss-cross needs the tile width, and a BoxWithConstraints inside an intrinsic-height Row would crash.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val tileWidth = (maxWidth - SWAP_COLUMN - 8.dp) / 2
        val nameStyle = sideNameStyle(
            CalcSide.entries.map { s -> displayName((if (s == CalcSide.ATTACKER) state.attacker else state.defender).species) to nameRoom(tileWidth, s == selected) },
        )
        val density = LocalDensity.current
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
        val distance = with(density) { (tileWidth + SWAP_COLUMN + 8.dp).toPx() } // the other tile's place: a tile, the swap button and both gaps
        val lift = with(density) { 8.dp.toPx() }
        val crossing = { attacker: Boolean ->
            Modifier.zIndex(if (attacker) 1f else 0f).graphicsLayer {
                val (x, y) = crissCross(cross.progress, distance, lift, attacker, rtl)
                translationX = x; translationY = y
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SideTile(CalcSide.ATTACKER, state, selected == CalcSide.ATTACKER, onSelect, onChangePokemon, nameStyle, Modifier.weight(1f).fillMaxHeight().then(crossing(true)))
            SideSwapButton(state.canSwap) { cross.armed = true; onSwap() }
            SideTile(CalcSide.DEFENDER, state, selected == CalcSide.DEFENDER, onSelect, onChangePokemon, nameStyle, Modifier.weight(1f).fillMaxHeight().then(crossing(false)))
        }
    }
}

/** The room the swap glyph takes between the tiles; its target is 48dp and reaches into the two gaps. */
private val SWAP_COLUMN = 40.dp

@Composable
private fun SideSwapButton(enabled: Boolean, onSwap: () -> Unit) = Box(Modifier.width(SWAP_COLUMN), contentAlignment = Alignment.Center) {
    PixelIconButton(PixelIcons.compare, "Swap attacker and defender", onSwap, Modifier.requiredWidth(48.dp), enabled = enabled, boxed = false, iconSize = Dense.glyph)
}

@Composable
private fun SideTile(side: CalcSide, state: CalcUiState, selected: Boolean, onSelect: (CalcSide) -> Unit, onChangePokemon: (CalcSide) -> Unit, nameStyle: TextStyle, modifier: Modifier) {
    val attacker = side == CalcSide.ATTACKER
    val view = if (attacker) state.attacker else state.defender
    val s = if (attacker) state.inputs.attacker else state.inputs.defender
    val name = displayName(view.species)
    val spoken = sideTileSpoken(side, name, view.itemName, s.nature.displayName)
    val label = if (selected) "Change Pokémon" else "Show the ${if (attacker) "attacker" else "defender"} panel"
    val tap = { if (selected) onChangePokemon(side) else onSelect(side) }
    // The Pro rows are denser: the tile follows the density's row minimum there, else the design's 56dp.
    val dense = LocalDenseTokens.current.rowMin
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.heightIn(min = if (dense < 48.dp) dense else 56.dp)
            .semantics {
                // The open tile is a Button whose state says "Editing"; a selected flag on a Button would read as "checked".
                if (!selected) this.selected = false else stateDescription = SIDE_EDITING
                onClick(label) { tap(); true }
            },
        shape = PixelShapes.c4, color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (selected) pick.content else c.onSurface,
        // A selected Tab exposes no click to TalkBack, so the open side is a Button: its tap changes the Pokémon.
        border = if (selected) pick.fill else c.outline, shadow = if (selected) 0.dp else 2.dp, onClick = tap, role = if (selected) Role.Button else Role.Tab,
    ) {
        if (selected) SelectedNotch(pick.notch)
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(view.species.spriteId, view.species.types.first(), 32.dp, shiny = shownShiny(side, s), contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(if (attacker) "Attacker" else "Defender", style = MaterialTheme.pokiType.caption, color = if (selected) pick.content.copy(alpha = 0.8f) else c.onSurfaceVariant, maxLines = 1)
                // Two lines at most: a long form's name ("Mega Charizard Y") never pushes the tile wider.
                Text(name, style = nameStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (selected) PixelGlyph(Glyphs.chevronDown)
        }
    }
}

/** A name's room: the tile less its padding, the sprite, the arrow and the gaps. */
private fun nameRoom(tile: Dp, selected: Boolean): Dp = tile - 12.dp - 32.dp - 6.dp - if (selected) 16.dp else 0.dp

/**
 * One size for both tiles' [names] (each with its room): the card title's, or smaller, down to the caption's, until both stand on one
 * line. Two names too long for that take two lines, at a size that breaks no word.
 */
@Composable
private fun sideNameStyle(names: List<Pair<String, Dp>>): TextStyle {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val big = t.label.copy(fontSize = t.cardTitle.fontSize)
    val density = LocalDensity.current
    return remember(names, density, big, t, measurer) {
        val sizes = listOf(big, t.label, big.copy(fontSize = big.fontSize * 12f / 14f), t.caption.copy(fontWeight = big.fontWeight))
        fun fits(s: TextStyle, text: String, room: Dp) = measurer.measure(text, s, softWrap = false, maxLines = 1).size.width <= with(density) { room.roundToPx() }
        sizes.firstOrNull { s -> names.all { (n, room) -> fits(s, n, room) } }
            ?: sizes.firstOrNull { s -> names.all { (n, room) -> n.split(' ').all { fits(s, it, room) } } } ?: sizes.last()
    }
}
