package app.pokihelp.core.designsystem.mascot

import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * What one mascot is doing: its bubble, its tap plays and the clocks behind them. A screen holds one with [rememberMascotState] and
 * passes it to both [MascotSpot] and [MascotBubbleLine], so the bubble sits in the screen's own layout and never covers anything.
 */
@Stable
class MascotState internal constructor(internal val screen: MascotScreen, private val autoLines: Boolean = true) {
    internal val cueClock = MascotCueClock()
    private val counter = TapCounter()
    private val gate = MascotLineGate()
    private var lastSaid: String? = null

    /** The bubble's text while it shows. */
    var bubble: String? by mutableStateOf(null)
        private set
    internal var bubbleId by mutableIntStateOf(0)
        private set
    internal var act by mutableStateOf<MascotAct?>(null)
    internal var actStart by mutableLongStateOf(0L)
        private set

    private fun say(text: String) { bubble = text; lastSaid = text; bubbleId++ }
    internal fun close() { bubble = null }
    private fun play(a: MascotAct, at: Long) { act = a; actStart = at }

    /** A tap: a flash and a tip, or the dizzy play on the seventh quick tap. No flash under reduced motion. */
    internal fun tap(nowMs: Long, reduced: Boolean) {
        if (counter.tap(nowMs)) return play(MascotAct.DIZZY, nowMs)
        // A flash would cut the dizzy play short; the tap still counts and still gets its tip.
        val dizzy = act == MascotAct.DIZZY && nowMs - actStart < MascotAct.DIZZY.durationMs
        if (!reduced && !dizzy) play(MascotAct.FLASH, nowMs)
        say(MascotLines.tip(screen, Random.Default, lastSaid))
    }

    internal fun longPress(nowMs: Long) = play(MascotAct.PET, nowMs)

    /** A cue this player saw while composed; under Lively a new mood with a moment says its line. */
    internal fun see(cue: MascotCue, lively: Boolean) {
        gate.onCue(cue, lively && autoLines)?.let { say(MascotLines.line(it, Random.Default, lastSaid)) }
    }
}

/**
 * [autoLines] off: a fresh moment plays its reaction but opens no bubble, and only taps speak. For screens where the bubble would
 * move what the user is tapping (Calc's inputs, the team editor's cards).
 */
@Composable
fun rememberMascotState(screen: MascotScreen, autoLines: Boolean = true): MascotState = remember(screen, autoLines) { MascotState(screen, autoLines) }

/**
 * The mascot in a screen's corner: shows [cue]'s mood (a reaction plays three loops, then settles to Idle with the blink and bob)
 * and answers taps. Its words show in [MascotBubbleLine] with the same [state]. Renders nothing under Off or in pro mode.
 */
@Composable
fun MascotSpot(cue: MascotCue, state: MascotState, modifier: Modifier = Modifier) {
    if (!mascotSpotShown()) return
    MascotPlayer(cue, state, MascotSpotSize, LocalMascotSetting.current, modifier)
}

/** False under the Off setting or in pro mode, when [MascotSpot] draws nothing: a screen can then skip the room it keeps for it. */
@Composable
fun mascotSpotShown(): Boolean = LocalMascotSetting.current != MascotSetting.OFF && !LocalProMode.current

/**
 * The mascot's speech bubble, for the host's own column directly under the row that holds the spot. It takes no room while
 * closed, grows open, points its tail at the spot's end side, and closes after 4 s or on a tap on itself. TalkBack reads it politely.
 */
@Composable
fun MascotBubbleLine(state: MascotState, modifier: Modifier = Modifier) {
    if (!mascotSpotShown()) return
    BubbleLine(state, alignEnd = true, modifier)
}

/**
 * Draws and plays the mascot at [size]. [rest] is the pose it settles on (an empty state keeps its own pose); [taps] off leaves it
 * still to the touch, as empty states are under Off. Decorative to TalkBack: the bubble line speaks.
 */
@Composable
internal fun MascotPlayer(
    cue: MascotCue, state: MascotState, size: Dp, setting: MascotSetting, modifier: Modifier = Modifier,
    rest: BittoPose = BittoPose.Idle, taps: Boolean = true,
) {
    val reduced = rememberReducedMotion()
    val feedback by rememberUpdatedState(LocalPokiFeedback.current)
    val reducedNow by rememberUpdatedState(reduced)
    val lively = setting == MascotSetting.LIVELY
    LaunchedEffect(cue, lively) { state.see(cue, lively) }
    LaunchedEffect(state.bubbleId) { if (state.bubble != null) { delay(MASCOT_BUBBLE_MS); state.close() } }
    Box(
        modifier.size(size).clearAndSetSemantics {}
            .then(if (!taps) Modifier else Modifier.pointerInput(state) {
                detectTapGestures(
                    onTap = { feedback(Feedback.Tap); state.tap(SystemClock.uptimeMillis(), reducedNow) },
                    onLongPress = { feedback(Feedback.Tap); state.longPress(SystemClock.uptimeMillis()) },
                )
            }),
        contentAlignment = Alignment.Center,
    ) {
        MascotArt(state, cue.mood, size, setting, reduced, rest)
    }
}

/** The art and its clock. The 160 ms tick lives here, so each frame recomposes only this, not the spot's gestures or semantics. */
@Composable
private fun MascotArt(state: MascotState, mood: BittoPose, size: Dp, setting: MascotSetting, reduced: Boolean, rest: BittoPose) {
    val started = isLifecycleStarted()
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    // Read every composition: the clock keeps the old start for the same mood, so stepping inputs never replays a reaction.
    val start = state.cueClock.onCue(mood, SystemClock.uptimeMillis())
    val act = state.act
    val actStart = state.actStart
    act?.let { a -> LaunchedEffect(a, actStart) { delay(a.durationMs); state.act = null } }

    val actFrame = act?.frameAt(now - actStart, reduced)
    val playing = mascotPlaying(mood, now - start, setting, reduced)
    val ticking = started && !reduced && (playing || act != null)
    if (ticking) LaunchedEffect(start, actStart) {
        while (true) {
            now = SystemClock.uptimeMillis()
            delay(MASCOT_FRAME_MS)
        }
    }

    val shown = actFrame ?: mascotFrameAt(mood, now - start, setting, reduced, rest)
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
    val starColor = MaterialTheme.pokiColors.warning
    // Clipped, so the hop and bob never draw over text above the spot.
    Box(Modifier.size(size).clipToBounds(), contentAlignment = Alignment.Center) {
        BittoImage(
            shown.pose, size,
            Modifier.graphicsLayer {
                val lift = (if (hop) MASCOT_HOP_DP.dp.snapPx(density) else 0f) + (if (up.value) PokiMotion.bobDp.dp.snapPx(density) else 0f)
                translationY = -lift
            },
            shut = blink && blinking, frame = shown.frame,
        )
        if (act == MascotAct.DIZZY) Canvas(Modifier.size(size)) { drawStars(if (reduced) 0 else actFrame?.frame ?: 0, starColor) }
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

/** The bubble in the host's layout: [alignEnd] under a corner spot, else centred under the art. Only its own bounds take taps. */
@Composable
internal fun BubbleLine(state: MascotState, alignEnd: Boolean, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val spoken = mascotSpoken(state.bubble)
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    val edge = MaterialTheme.colorScheme.outline
    Box(
        // Always composed, so the text changes in place and the live region announces it. Closed: no description, no size.
        modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else spring())
            .semantics { liveRegion = LiveRegionMode.Polite; spoken?.let { contentDescription = it } },
        contentAlignment = if (alignEnd) Alignment.TopEnd else Alignment.TopCenter,
    ) {
        if (spoken != null) Column(
            Modifier.widthIn(max = BUBBLE_MAX_DP.dp).width(IntrinsicSize.Max)
                .clearAndSetSemantics { }
                .pointerInput(state) { detectTapGestures { state.close() } },
        ) {
            Tail(alignEnd, fill, edge)
            Box(Modifier.fillMaxWidth().pixelSurface(PixelShapes.c4, fill, shadowOffset = 0.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                Text(spoken, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private const val BUBBLE_MAX_DP = 320

/** A stepped pixel triangle pointing up at the mascot, widest next to the card. */
@Composable
private fun Tail(alignEnd: Boolean, fill: Color, edge: Color) {
    Canvas(Modifier.fillMaxWidth().height(Spacing.sm)) {
        val px = 1.dp.snapPx(density).coerceAtLeast(1f)
        val rows = (size.height / px).toInt()
        val mid = bubbleTailX(size.width, MascotSpotSize.toPx(), alignEnd).roundToInt().toFloat()
        for (r in 0 until rows) {
            val y = r * px // the tip is the top row
            val left = mid - r * px
            drawRect(edge, Offset(left - px, y), Size((r * 2 + 2) * px, px))
            if (r > 0) drawRect(fill, Offset(left, y), Size(r * 2 * px, px))
        }
    }
}
