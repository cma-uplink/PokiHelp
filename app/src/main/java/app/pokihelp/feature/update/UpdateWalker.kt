package app.pokihelp.feature.update

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotFrame
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** How long each step of the walk shows: a steady stroll. */
internal const val WALK_FRAME_MS = 150L

/** With no new bytes for this long the scout stops and waits on the spot. */
internal const val WALK_STALL_MS = 1_500L

/** At the end of the bar he holds the lantern up, free arm in the air: the pose with the lifted lantern that reads best this small. */
internal val ARRIVED_POSE = BittoPose.Celebrating

/** The arrival hop plays this many times, then he holds the lantern up, still. */
internal const val ARRIVAL_PLAYS = 2

/** The walker's box: 40dp gets the full-size frame on the 420dpi check phone. */
internal val WALKER_SIZE = 40.dp

/** How far along the bar the scout is: [percent] of the way, the start when the size is unknown. */
internal fun walkerFraction(percent: Int?): Float = (percent ?: 0).coerceIn(0, 100) / 100f

/** The walker's left edge in a [trackPx] track: 0 at the start, and at the end its right edge meets the track's; never outside it. */
internal fun walkerX(fraction: Float, trackPx: Int, walkerPx: Int): Int =
    ((trackPx - walkerPx).coerceAtLeast(0) * fraction.coerceIn(0f, 1f)).roundToInt()

/** He walks while bytes come in: not under reduced motion, not once the bar is full, and not after [WALK_STALL_MS] with no new bytes. */
internal fun walkerWalking(percent: Int?, sinceBytesMs: Long, reduced: Boolean): Boolean =
    !reduced && (percent ?: 0) < 100 && sinceBytesMs < WALK_STALL_MS

/** The step of the walk [elapsedMs] in: one frame every [WALK_FRAME_MS], round and round. */
internal fun walkFrameAt(elapsedMs: Long): Int = ((elapsedMs.coerceAtLeast(0) / WALK_FRAME_MS) % BittoPose.Walking.frames).toInt()

/** What the walker shows during a download: the lantern held up once the bar is full, else the walk, standing on frame 0 when stopped. */
internal fun walkerFrame(percent: Int?, elapsedMs: Long, walking: Boolean): MascotFrame = when {
    (percent ?: 0) >= 100 -> MascotFrame(ARRIVED_POSE, 0)
    walking -> MascotFrame(BittoPose.Walking, walkFrameAt(elapsedMs))
    else -> MascotFrame(BittoPose.Walking, 0)
}

/** The arrival: [ARRIVED_POSE]'s hop [ARRIVAL_PLAYS] times, then its still frame. Reduced motion shows only the still frame. */
internal fun arrivalFrameAt(elapsedMs: Long, reduced: Boolean): Int {
    val n = ARRIVED_POSE.frames
    if (reduced || elapsedMs < 0 || elapsedMs >= arrivalMs()) return 0
    return ((elapsedMs / WALK_FRAME_MS) % n).toInt()
}

/** How long the arrival hop plays. */
internal fun arrivalMs(): Long = ARRIVAL_PLAYS * ARRIVED_POSE.frames * WALK_FRAME_MS

/**
 * The scout walking along the top of the download bar, as far along as [percent]; [line] changes as bytes come in, so a stalled
 * download stops him. An unknown size walks him on the spot at the start. Reduced motion: he stands still at his place.
 * Decorative: the bar carries the value for TalkBack.
 */
@Composable
internal fun DownloadWalker(percent: Int?, line: String, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val start = remember { SystemClock.uptimeMillis() }
    var now by remember { mutableLongStateOf(start) }
    var bytesAt by remember { mutableLongStateOf(start) }
    LaunchedEffect(percent, line) { bytesAt = SystemClock.uptimeMillis() }
    if (!reduced) LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.uptimeMillis()
            delay(WALK_FRAME_MS)
        }
    }
    val shown = walkerFrame(percent, now - start, walkerWalking(percent, now - bytesAt, reduced))
    // Glides between the five-a-second ticks; under reduced motion it only moves as the bar does.
    val fraction by animateFloatAsState(walkerFraction(percent), if (reduced) snap() else tween(WALK_GLIDE_MS, easing = LinearEasing), label = "walker")
    WalkerOnTrack(shown, { fraction }, modifier)
}

/** At the end of the full bar: the scout holds up his lantern with a little hop, then stands holding it up. */
@Composable
internal fun ArrivedWalker(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val start = remember { SystemClock.uptimeMillis() }
    var now by remember { mutableLongStateOf(start) }
    if (!reduced && now - start < arrivalMs()) LaunchedEffect(Unit) {
        while (true) {
            delay(WALK_FRAME_MS)
            now = SystemClock.uptimeMillis()
        }
    }
    WalkerOnTrack(MascotFrame(ARRIVED_POSE, arrivalFrameAt(now - start, reduced)), { 1f }, modifier)
}

/** A [WALKER_SIZE] tall track; [shown] stands [fraction] of the way along it, read at layout so a move only re-places it. */
@Composable
private fun WalkerOnTrack(shown: MascotFrame, fraction: () -> Float, modifier: Modifier) {
    Box(modifier.fillMaxWidth().height(WALKER_SIZE)) {
        BittoImage(
            shown.pose, WALKER_SIZE,
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0))
                layout(constraints.maxWidth, placeable.height) { placeable.place(walkerX(fraction(), constraints.maxWidth, placeable.width), 0) }
            },
            frame = shown.frame,
        )
    }
}

private const val WALK_GLIDE_MS = 200
