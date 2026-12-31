package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** How big a Speed line is drawn: the [sprite], the [step] from one row of sprites to the next, and how far in from the ends the first and last stand. */
internal enum class SpeedLineSize(val sprite: Dp, val step: Dp, val edge: Dp) { TAB(28.dp, 31.dp, 29.dp), PAGE(40.dp, 43.dp, 56.dp) }

/** The band with the numbers, and the ticks that show each one's real place. */
private val BAND = 16.dp
private val TICK = 4.dp
/** The room a name takes under its sprite on the full page. */
private val NAME_WIDTH = 72.dp

/** A tap this far from a sprite's middle (dp) still means it: half a 48dp target. */
private const val TAP_REACH = 24f

/** How far two places are apart in the direction they are furthest: squares of half that around each never overlap. */
private fun apart(a: Offset, b: Offset) = maxOf(abs(a.x - b.x), abs(a.y - b.y))

/** The side of each sprite's target in dp: 48 where the neighbours leave the room, else as far as halfway to the nearest one, never under [sprite]. */
internal fun spotTargets(middles: List<Offset>, sprite: Float): List<Float> = middles.mapIndexed { i, m ->
    val room = middles.filterIndexed { j, _ -> j != i }.minOfOrNull { apart(m, it) } ?: Float.MAX_VALUE
    room.coerceIn(sprite, TAP_REACH * 2)
}

/** The sprite nearest to [tap], or null when none is within reach. */
internal fun nearestSpot(middles: List<Offset>, tap: Offset): Int? =
    middles.indices.minByOrNull { (middles[it] - tap).getDistanceSquared() }?.takeIf { apart(middles[it], tap) <= TAP_REACH }

/** What TalkBack reads for a sprite on the full line: "Garchomp, yours, Speed 169". */
fun speedMarkSpoken(r: SpeedRow): String = "${displayName(r.line.species)}, ${if (r.line.slot != null) "yours" else "foe"}, Speed ${r.speed}"

/** Those of yours that move before [r], a foe, first the one that moves first. */
internal fun movesBeforeFoe(rows: List<SpeedRow>, r: SpeedRow, trickRoom: Boolean): List<SpeedRow> =
    rows.filter { it.line.slot != null && orderOf(it.speed, r.speed, trickRoom) == Order.FIRST }

/** A tapped foe against yours: "Moves after 2 of yours", "Moves before all of yours", with ", ties with 1". Null with none of yours. */
internal fun foeOrderWords(rows: List<SpeedRow>, r: SpeedRow, trickRoom: Boolean): String? {
    val mine = rows.filter { it.line.slot != null }
    if (mine.isEmpty()) return null
    val after = movesBeforeFoe(rows, r, trickRoom).size
    val ties = mine.count { it.speed == r.speed }
    return when {
        after == mine.size -> "Moves after all of yours"
        after == 0 && ties == 0 -> "Moves before all of yours"
        else -> "Moves after $after of yours" + if (ties > 0) ", ties with $ties" else ""
    }
}

/**
 * The Speed line (T8): one axis of real Speed, the side that moves first always on the right, so Trick Room turns it around. Yours
 * stand above it and foes below; those too close to stand side by side stand on top of each other, and the tick under each is its
 * real place. A tap on a sprite opens its card (T8c). [names]: under the sprites, on the full page.
 */
@Composable
internal fun SpeedLineView(rows: List<SpeedRow>, trickRoom: Boolean, width: Dp, size: SpeedLineSize, modifier: Modifier = Modifier, names: Boolean = false, startPicked: Int = -1, onEdit: (slot: Int) -> Unit) {
    if (rows.isEmpty()) return
    val density = LocalDensity.current
    val fold = density.fontScale.coerceAtLeast(1f)
    val nameRoom = if (names) 16.dp * fold else 0.dp
    val step = size.step + nameRoom
    val track = (width - size.edge * 2).coerceAtLeast(1.dp)
    val across = if (names) NAME_WIDTH else size.sprite + 2.dp
    val speeds = remember(rows) { rows.map { it.speed } }
    val lo = speeds.min()
    val hi = speeds.max()
    // The places are kept as they are without Trick Room and turned as a whole, so nobody changes rows while it turns.
    val spots = remember(rows, track, across) { speedLineSlots(speeds, rows.map { it.line.slot != null }, false, rows.size, (across / track).toDouble()) }
    val turned by animateFloatAsState(if (trickRoom) 1f else 0f, if (rememberReducedMotion()) snap() else tween(200), label = "speedLineTurn")
    fun x(fraction: Double): Dp = size.edge + track * (fraction.toFloat() + (1f - 2f * fraction.toFloat()) * turned)
    val above = TICK + step * (spots.filter { it.mine }.maxOfOrNull { it.lane + 1 } ?: 0)
    val below = TICK + step * (spots.filterNot { it.mine }.maxOfOrNull { it.lane + 1 } ?: 0)
    val band = BAND * fold
    val ink = MaterialTheme.colorScheme.onSurface
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val caption = MaterialTheme.pokiType.caption
    val measurer = rememberTextMeasurer()
    val widest = remember(measurer, caption) { measurer.measure("888", caption, maxLines = 1).size.width }
    val ticks = remember(lo, hi, track, widest) { speedTicks(lo, hi, with(density) { (track.toPx() / (widest * 2.5f)).toInt() }.coerceAtLeast(1)) }
    val labels = remember(ticks, measurer, caption) { ticks.map { measurer.measure(it.toString(), caption, maxLines = 1) } }
    val shiny = LocalSlotShiny.current
    val own = LocalSlotSet.current
    var picked by rememberSaveable { mutableIntStateOf(startPicked) }
    Box(modifier.width(width).height(above + band + below)) {
        Canvas(Modifier.matchParentSize()) {
            val line = 1.dp.toPx().roundToInt().coerceAtLeast(1).toFloat()
            val top = above.toPx().roundToInt().toFloat()
            val bottom = (above + band).toPx().roundToInt().toFloat()
            drawRect(ink, Offset(0f, top), Size(this.size.width, line))
            drawRect(ink, Offset(0f, bottom - line), Size(this.size.width, line))
            spots.forEach { s ->
                val at = x(s.fraction).toPx().roundToInt().toFloat()
                drawRect(ink, Offset(at, if (s.mine) top - TICK.toPx() else bottom), Size(line, TICK.toPx()))
            }
            ticks.forEachIndexed { i, v ->
                val l = labels[i]
                drawText(l, soft, Offset(x(speedFraction(v, lo, hi, false)).toPx() - l.size.width / 2f, top + (bottom - top - l.size.height) / 2f))
            }
        }
        val tops = spots.map { s -> if (s.mine) above - TICK - step * (s.lane + 1) + (size.step - size.sprite) else above + band + TICK + step * s.lane }
        val middles = spots.mapIndexed { i, s -> Offset(x(s.fraction).value, (tops[i] + size.sprite / 2).value) }
        val targets = remember(middles) { spotTargets(middles, size.sprite.value) }
        val nearest by rememberUpdatedState { tap: Offset -> nearestSpot(middles, with(density) { Offset(tap.x.toDp().value, tap.y.toDp().value) })?.let { picked = spots[it].index } }
        // Under the sprites: a tap between them picks the nearest one, so those that stand close are as easy to hit as the rest.
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { nearest(it) } })
        spots.forEachIndexed { i, s ->
            val r = rows[s.index]
            val at = x(s.fraction)
            val y = tops[i]
            val target = targets[i].dp
            Box(
                Modifier.absoluteOffset(at - target / 2, y + (size.sprite - target) / 2).size(target).semantics { contentDescription = speedMarkSpoken(r) }
                    .pixelClickable(role = Role.Button, onClickLabel = "Explain") { picked = s.index },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(size.sprite)) {
                    SpriteSlot(r.line.species.spriteId, r.line.species.types.first(), size.sprite, shiny = shiny(r.line.slot), ownSet = own(r.line.slot), contentDescription = null)
                    if (picked == s.index) SpeedLineCard(rows, r, trickRoom, { onEdit(it); picked = -1 }) { picked = -1 }
                }
            }
            if (names) Text(
                displayName(r.line.species), Modifier.absoluteOffset(at - NAME_WIDTH / 2 + 1.dp, y + size.sprite + 1.dp).width(NAME_WIDTH - 2.dp).clearAndSetSemantics {},
                style = caption, color = soft, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** T8c: a tapped sprite's set and Speed, and who of yours moves before it; for one of yours, how many foes it moves before and "Edit". A tap anywhere else closes it. */
@Composable
private fun SpeedLineCard(rows: List<SpeedRow>, r: SpeedRow, trickRoom: Boolean, onEdit: (slot: Int) -> Unit, onClose: () -> Unit) {
    val density = LocalDensity.current
    val place = remember(density) { with(density) { BesideSprite(8.dp.roundToPx(), 16.dp.roundToPx()) } }
    val t = MaterialTheme.pokiType
    Popup(place, onClose, PopupProperties(focusable = true)) {
        Column(Modifier.width(240.dp * density.fontScale.coerceIn(1f, 1.3f)).pixelSurface(PixelShapes.c6, MaterialTheme.pokiColors.cardFill, MaterialTheme.colorScheme.outline).padding(12.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(r.line.species.spriteId, r.line.species.types.first(), Sprites.row, shiny = LocalSlotShiny.current(r.line.slot), ownSet = LocalSlotSet.current(r.line.slot), contentDescription = null)
                    Column(Modifier.weight(1f)) {
                        Text(displayName(r.line.species), style = t.cardTitle)
                        Text(speedRowWho(r), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${r.speed}", style = t.numberMid)
                }
                val slot = r.line.slot
                (if (slot != null) movesBeforeText(rows, slot, trickRoom) else foeOrderWords(rows, r, trickRoom))?.let { Text(it, Modifier.padding(top = Spacing.sm, bottom = Spacing.xs), style = t.body) }
                if (slot != null) SmallAction("Edit", "Edit ${displayName(r.line.species)}", { onEdit(slot) }, feedback = Feedback.Tap)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    movesBeforeFoe(rows, r, trickRoom).forEach { m -> SpriteSlot(m.line.species.spriteId, m.line.species.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(m.line.slot), ownSet = LocalSlotSet.current(m.line.slot), contentDescription = displayName(m.line.species)) }
                }
            }
        }
    }
}

/** [gap] under the tapped sprite, or above it where the window has no room; never nearer than [edge] to the window's sides. */
private class BesideSprite(private val gap: Int, private val edge: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(edge, (windowSize.width - popupContentSize.width - edge).coerceAtLeast(edge))
        val under = anchorBounds.bottom + gap
        val y = if (under + popupContentSize.height <= windowSize.height) under else (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

/** "Yours above, foes below" and which end moves first; the tab adds the button that opens the full page. */
@Composable
internal fun SpeedLineCaption(foes: Boolean, modifier: Modifier = Modifier, onFull: (() -> Unit)? = null) = Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    val t = MaterialTheme.pokiType.caption
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(if (foes) "Yours above, foes below" else "Your team by Speed", Modifier.weight(1f), style = t, color = soft)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Moves first", style = t, color = soft)
        PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
    onFull?.let { PixelIconButton(PixelIcons.expand, "Full screen", it, Modifier.offset(x = Spacing.md), boxed = false, iconSize = AppIconSize.bar) }
}

/** − or +: a raised 40dp tile in a 48dp target. */
@Composable
private fun ZoomButton(glyph: Glyph, spoken: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) = PixelSurface(
    modifier.semantics { contentDescription = spoken }, PixelShapes.c4, MaterialTheme.pokiColors.raisedFill, MaterialTheme.colorScheme.onSurface,
    shadow = 2.dp, onClick = onClick, enabled = enabled, tileHeight = 40.dp, tileWidth = 40.dp,
) { PixelGlyph(glyph, Modifier.align(Alignment.Center)) }

private const val MAX_ZOOM = 4f
private const val NAMES_FROM = 3f

/**
 * T8b: the line on a page of its own, wider than the screen and moved sideways; it opens at the end that moves first. − and + or two
 * fingers spread it, and names stand under the sprites from the third step on. Trick Room is the same switch as in the conditions.
 */
@Composable
internal fun SpeedLinePage(part: SpeedPart, switches: SpeedSwitches, onSwitches: (SpeedSwitches) -> Unit, onEdit: (slot: Int) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val rows = remember(part, switches) { speedOrder(part.lines, switches, part.turnOne) }
    var zoom by rememberSaveable { mutableFloatStateOf(2f) }
    val pinch = rememberTransformableState { by, _, _ -> zoom = (zoom * by).coerceIn(1f, MAX_ZOOM) }
    Column(Modifier.fillMaxSize()) {
        PixelTopAppBar(
            "Speed line",
            navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) },
            actions = {
                ZoomButton(Glyphs.minus, "Zoom out", { zoom = (ceil(zoom) - 1f).coerceAtLeast(1f) }, zoom > 1f)
                ZoomButton(Glyphs.plus, "Zoom in", { zoom = (floor(zoom) + 1f).coerceAtMost(MAX_ZOOM) }, zoom < MAX_ZOOM, Modifier.padding(end = Spacing.sm))
            },
        )
        Row(
            Modifier.padding(horizontal = screenPadding()).fillMaxWidth().drawnHeight(44.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).heightIn(min = 48.dp)
                .toggleable(switches.trickRoom, role = Role.Switch) { onSwitches(switches.copy(trickRoom = it)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Trick Room", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
            PixelSwitch(switches.trickRoom, null)
        }
        PixelDivider()
        SpeedLineCaption(rows.any { it.line.slot == null }, Modifier.padding(horizontal = screenPadding()).heightIn(min = 32.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).transformable(pinch, canPan = { false })) {
            val wide = maxWidth * zoom
            val across = rememberScrollState(Int.MAX_VALUE) // the end that moves first
            val density = LocalDensity.current
            var last by remember { mutableStateOf(wide) }
            LaunchedEffect(wide) {
                if (last == wide) return@LaunchedEffect
                val half = with(density) { maxWidth.toPx() } / 2
                val middle = (across.value + half) * (wide / last)
                withFrameNanos { } // the new width is measured, so the scroll can reach it
                across.scrollTo((middle - half).roundToInt().coerceAtLeast(0))
                last = wide // only now: a pinch that goes on starts again from the last place reached
            }
            Box(Modifier.horizontalScroll(across).padding(vertical = Spacing.lg)) {
                SpeedLineView(rows, switches.trickRoom, wide, SpeedLineSize.PAGE, names = zoom >= NAMES_FROM) { onBack(); onEdit(it) }
            }
        }
    }
}
