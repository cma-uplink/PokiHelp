package app.pokihelp.core.designsystem.mascot

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalPokiFeedback
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.blinkGapMs
import app.pokihelp.core.designsystem.isLifecycleStarted
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.snapPx
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Set once at the app root from `Preferences.mascot`; previews and tests get the default, Lively. */
val LocalMascotSetting = staticCompositionLocalOf { MascotSetting.LIVELY }

/** The corner spot's art, which is also its touch target. A screen reserves this much room or leaves the spot out. */
val MascotSpotSize: Dp = 48.dp

/**
 * The mascot in a screen's corner: shows [cue]'s mood (a reaction plays three loops, then settles to Idle with the blink and bob),
 * says [cue]'s line under Lively, and answers taps with a tip for [screen]. Renders nothing under Off or in pro mode.
 */
@Composable
fun MascotSpot(cue: MascotCue, screen: MascotScreen, modifier: Modifier = Modifier) {
    if (!mascotSpotShown()) return
    MascotPlayer(cue, screen, MascotSpotSize, LocalMascotSetting.current, modifier)
}

/** False under the Off setting or in pro mode, when [MascotSpot] draws nothing: a screen can then skip the room it keeps for it. */
@Composable
fun mascotSpotShown(): Boolean = LocalMascotSetting.current != MascotSetting.OFF && !LocalProMode.current

/**
 * Draws and plays the mascot at [size]. [rest] is the pose it settles on (an empty state keeps its own pose); [taps] off leaves it
 * still to the touch, as empty states are under Off.
 */
@Composable
internal fun MascotPlayer(
    cue: MascotCue, screen: MascotScreen, size: Dp, setting: MascotSetting, modifier: Modifier = Modifier,
    rest: BittoPose = BittoPose.Idle, taps: Boolean = true,
) {
    val reduced = rememberReducedMotion()
    val started = isLifecycleStarted()
    val feedback by rememberUpdatedState(LocalPokiFeedback.current)
    val cueClock = remember { MascotCueClock() }
    val counter = remember { TapCounter() }
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    // Read every composition: the clock keeps the old start for the same mood, so stepping inputs never replays a reaction.
    val start = cueClock.onCue(cue.mood, SystemClock.uptimeMillis())
    var act by remember { mutableStateOf<MascotAct?>(null) }
    var actStart by remember { mutableLongStateOf(0L) }
    var bubble by remember { mutableStateOf<String?>(null) }
    var bubbleId by remember { mutableIntStateOf(0) }
    var lastSaid by remember { mutableStateOf<String?>(null) }

    fun say(text: String) { bubble = text; lastSaid = text; bubbleId++ }
    fun play(a: MascotAct, at: Long) { act = a; actStart = at; now = at }

    if (setting == MascotSetting.LIVELY) LaunchedEffect(start) { cue.moment?.let { say(MascotLines.line(it, Random.Default, lastSaid)) } }
    if (bubble != null) LaunchedEffect(bubbleId) { delay(MASCOT_BUBBLE_MS); bubble = null }
    act?.let { a -> LaunchedEffect(a, actStart) { delay(a.durationMs); act = null } }

    val actFrame = act?.frameAt(now - actStart, reduced)
    val playing = mascotPlaying(cue.mood, now - start, setting, reduced)
    val ticking = started && !reduced && (playing || act != null)
    if (ticking) LaunchedEffect(start, actStart) {
        while (true) {
            now = SystemClock.uptimeMillis()
            delay(MASCOT_FRAME_MS)
        }
    }

    val shown = actFrame ?: mascotFrameAt(cue.mood, now - start, setting, reduced, rest)
    val resting = actFrame == null && !playing
    val up = rememberBobUp(resting && !reduced)
    var blink by remember { mutableStateOf(false) }
    val blinking = resting && !reduced && started && shown.pose.blinks
    if (blinking) LaunchedEffect(shown.pose) {
        blink = false // a blink cut off by a pose change or a stop must not leave the eyes shut
        while (true) {
            delay(blinkGapMs(Random.Default))
            blink = true
            delay(PokiMotion.blinkMs.toLong())
            blink = false
        }
    }
    val hop = act == MascotAct.FLASH && !reduced
    val stars = act == MascotAct.DIZZY
    val spoken = mascotSpoken(bubble)
    val starColor = MaterialTheme.pokiColors.warning

    Box(
        modifier.size(size)
            .clearAndSetSemantics { spoken?.let { contentDescription = it; liveRegion = LiveRegionMode.Polite } }
            .then(if (!taps) Modifier else Modifier.pointerInput(screen) {
                detectTapGestures(
                    onTap = {
                        val t = SystemClock.uptimeMillis()
                        feedback(Feedback.Tap)
                        if (counter.tap(t)) play(MascotAct.DIZZY, t) else { play(MascotAct.FLASH, t); say(MascotLines.tip(screen, Random.Default, lastSaid)) }
                    },
                    onLongPress = { val t = SystemClock.uptimeMillis(); feedback(Feedback.Tap); play(MascotAct.PET, t) },
                )
            }),
        contentAlignment = Alignment.Center,
    ) {
        BittoImage(
            shown.pose, size,
            Modifier.graphicsLayer {
                val lift = (if (hop) MASCOT_HOP_DP.dp.snapPx(density) else 0f) + (if (up.value) PokiMotion.bobDp.dp.snapPx(density) else 0f)
                translationY = -lift
            },
            shut = blink && blinking, frame = shown.frame,
        )
        if (stars) Canvas(Modifier.size(size)) { drawStars(if (reduced) 0 else actFrame?.frame ?: 0, starColor) }
        bubble?.let { text -> MascotBubble(text) { bubble = null } }
    }
}

private const val MASCOT_HOP_DP = 4

/** Three 3-pixel stars circling over the hood; [step] moves each one a place round the ring. */
private fun DrawScope.drawStars(step: Int, color: Color) {
    val px = (size.minDimension / 32f).roundToInt().coerceAtLeast(1).toFloat()
    val ring = listOf(Offset(10f, 3f), Offset(16f, 1f), Offset(22f, 3f), Offset(16f, 6f))
    for (i in 0 until 3) {
        val c = ring[(i + step) % ring.size]
        val x = c.x * px
        val y = c.y * px
        drawRect(color, Offset(x, y - px), Size(px, px * 3))
        drawRect(color, Offset(x - px, y), Size(px * 3, px))
    }
}

/** A pixel-bordered card with a tail toward the mascot, above it when there is room. Tapping it closes it; TalkBack hears the spot. */
@Composable
private fun MascotBubble(text: String, onClose: () -> Unit) {
    var below by remember { mutableStateOf(false) }
    var tailX by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { Spacing.xs.roundToPx() }
    val position = remember(gap) {
        BubblePosition(gap) { b, x -> if (below != b) below = b; if (tailX != x) tailX = x }
    }
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    val edge = MaterialTheme.colorScheme.outline
    Popup(position, onDismissRequest = onClose, properties = PopupProperties(focusable = false)) {
        Column(Modifier.width(IntrinsicSize.Max).clearAndSetSemantics {}.pointerInput(Unit) { detectTapGestures { onClose() } }) {
            if (below) Tail(up = true, tailX, fill, edge)
            Box(Modifier.widthIn(max = BUBBLE_MAX_DP.dp).pixelSurface(PixelShapes.c4, fill, shadowOffset = 0.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurface)
            }
            if (!below) Tail(up = false, tailX, fill, edge)
        }
    }
}

private const val BUBBLE_MAX_DP = 240

/** A stepped pixel triangle, [up] pointing up, centred [centerX] px from the bubble's left edge. */
@Composable
private fun Tail(up: Boolean, centerX: Int, fill: Color, edge: Color) {
    Canvas(Modifier.fillMaxWidth().height(Spacing.sm)) {
        val px = 1.dp.snapPx(density).coerceAtLeast(1f)
        val rows = (size.height / px).toInt()
        val mid = centerX.toFloat().coerceIn((rows + 1) * px, maxOf((rows + 1) * px, size.width - (rows + 1) * px))
        for (r in 0 until rows) {
            val half = (rows - r) // widest next to the card
            val y = if (up) size.height - (r + 1) * px else r * px
            val left = mid - half * px
            drawRect(edge, Offset(left - px, y), Size((half * 2 + 2) * px, px))
            if (half > 0) drawRect(fill, Offset(left, y), Size(half * 2 * px, px))
        }
    }
}

/** Above the anchor, right edges lined up, kept inside the window; below when there is no room above. */
private class BubblePosition(private val gap: Int, private val placed: (below: Boolean, tailX: Int) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val above = anchorBounds.top - gap - popupContentSize.height
        val below = above < 0
        placed(below, anchorBounds.center.x - x)
        return IntOffset(x, if (below) anchorBounds.bottom + gap else above)
    }
}
