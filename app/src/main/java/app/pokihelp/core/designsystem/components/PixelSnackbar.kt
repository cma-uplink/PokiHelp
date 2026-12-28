package app.pokihelp.core.designsystem.components

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.resultFeedback
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The bar's 16dp sides and the 8dp under it, over the bottom bar, the keyboard or the screen's edge. */
private val BAR_SIDE = 16.dp
private val BAR_GAP = 8.dp

/** The message bar: 48dp of flat ink, c4, the words on one line (two at most when they do not fit), an optional action in the inverse accent. */
@Composable
fun PixelSnackbar(message: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(start = BAR_SIDE, end = BAR_SIDE, bottom = BAR_GAP).heightIn(min = 48.dp)
            .pixelSurface(shape = PixelShapes.c4, fill = c.inverseSurface, borderColor = c.inverseSurface).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message, Modifier.weight(1f).padding(end = if (actionLabel == null) 16.dp else 0.dp, top = 4.dp, bottom = 4.dp),
            style = MaterialTheme.pokiType.body, color = c.inverseOnSurface, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null) SnackbarAction(actionLabel, onAction)
    }
}

/** Square-cornered 48dp action: no pill ripple; pressed state underlines the label. inversePrimary on inverseSurface is >= 6:1 in both themes. */
@Composable
private fun SnackbarAction(label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(source, null, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.inversePrimary,
            textDecoration = if (pressed) TextDecoration.Underline else TextDecoration.None, maxLines = 1,
        )
    }
}

/** For SnackbarHost: `SnackbarHost(state) { PixelSnackbar(it) }`. */
@Composable
fun PixelSnackbar(data: SnackbarData, modifier: Modifier = Modifier) =
    PixelSnackbar(data.visuals.message, modifier, actionLabel = data.visuals.actionLabel, onAction = data::performAction)

/**
 * A result bar that says what happened ([kind]), so [PixelSnackbarHost] plays the right blip whatever the wording. How long it
 * stays is [snackbarMs]'s.
 */
class ResultVisuals(
    override val message: String,
    val kind: ResultKind,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
) : SnackbarVisuals {
    override val withDismissAction: Boolean get() = false
}

/** showSnackbar for a result: with a [kind] the bar carries it; null (not known here) leaves the blip to the wording. It takes the place of the bar on screen. */
suspend fun SnackbarHostState.showResult(
    message: String,
    kind: ResultKind?,
    actionLabel: String? = null,
    duration: SnackbarDuration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
): SnackbarResult {
    currentSnackbarData?.dismiss()
    return if (kind == null) showSnackbar(message, actionLabel, duration = duration) else showSnackbar(ResultVisuals(message, kind, actionLabel, duration))
}

/** The blip for a bar: its own [ResultKind] when it carries one, else [resultFeedback] on its words. */
fun snackbarFeedback(visuals: SnackbarVisuals): Feedback? = if (visuals is ResultVisuals) visuals.kind.feedback else resultFeedback(visuals.message)

/**
 * Bars that have already blipped. Weak, so a dismissed bar is forgotten; kept outside the host, so a screen's host that leaves
 * and comes back while the same bar is up (tab away and back) doesn't blip it twice. Main thread only (composition).
 */
private val blipped = WeakHashMap<SnackbarData, Unit>()

/** True the first time [bar] is seen, false after (see [blipped]). */
internal fun firstShowing(bar: SnackbarData): Boolean = blipped.put(bar, Unit) == null

/** How long a bar stays: 4 s, 8 s with an action; only one without an action may ask to stay until it is dismissed ("Restoring…"). */
internal fun snackbarMs(duration: SnackbarDuration, hasAction: Boolean): Long = when {
    hasAction -> 8_000L
    duration == SnackbarDuration.Indefinite -> Long.MAX_VALUE
    else -> 4_000L
}

/** True when a sideways drag of [dx] over a bar [width] wide lets go far enough to close it: a third of the way. */
internal fun swipeCloses(dx: Float, width: Float): Boolean = width > 0f && abs(dx) >= width / 3f

/**
 * The app's message bar host: one [PixelSnackbar] at a time, cross-fading, for [snackbarMs] (lengthened by the accessibility settings),
 * said politely by TalkBack; a swipe to either side closes it. It lifts itself over the keyboard. Put it at the bottom of the
 * screen's content; the shell's stands right above the bottom bar.
 */
@Composable
fun PixelSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    // Every result message passes through here, including the view models' ones, so the Success/Reject blip is fired once per
    // bar as it shows (its ResultKind, or failing that its wording; neutral news stays silent), through rememberFeedback like any tap.
    val fire = rememberFeedback()
    val current = state.currentSnackbarData
    LaunchedEffect(current) { current?.takeIf(::firstShowing)?.let { bar -> snackbarFeedback(bar.visuals)?.let(fire) } }
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        val v = current.visuals
        val ms = snackbarMs(v.duration, v.actionLabel != null)
        delay(a11y?.calculateRecommendedTimeoutMillis(ms, containsIcons = false, containsText = true, containsControls = v.actionLabel != null) ?: ms)
        current.dismiss()
    }
    Crossfade(current, modifier, animationSpec = tween(PokiMotion.reducedCrossfadeMs), label = "message") { data ->
        if (data != null) key(data) {
            var dx by remember { mutableFloatStateOf(0f) }
            var width by remember { mutableFloatStateOf(0f) }
            val drag = rememberDraggableState { dx += it }
            PixelSnackbar(
                data,
                Modifier.onSizeChanged { width = it.width.toFloat() }.offset { IntOffset(dx.roundToInt(), 0) }
                    .draggable(drag, Orientation.Horizontal, onDragStopped = { if (swipeCloses(dx, width)) data.dismiss() else dx = 0f })
                    .semantics { liveRegion = LiveRegionMode.Polite; dismiss { data.dismiss(); true } },
            )
        }
    }
}

/**
 * How much of the bottom of the window is taken by a bar (the tabs, a screen's pinned actions), so a message in a window of its
 * own stands right above it. Each bar reports itself with [Modifier.bottomBarRoom] while it is on screen.
 */
@Stable
class BottomBarRoom {
    private val bars = mutableStateMapOf<Any, Int>()
    /** From the window's bottom edge to the top of the highest bar, in px; 0 without a bar. */
    val px: Int get() = bars.values.maxOrNull() ?: 0
    internal fun set(bar: Any, room: Int) { if (bars[bar] != room) bars[bar] = room }
    internal fun remove(bar: Any) { bars.remove(bar) }
}

val LocalBottomBarRoom = staticCompositionLocalOf<BottomBarRoom?> { null }

/** Reports this bar's room to [LocalBottomBarRoom]. */
@Composable
fun Modifier.bottomBarRoom(): Modifier {
    val room = LocalBottomBarRoom.current ?: return this
    val bar = remember { Any() }
    val root = LocalView.current.rootView
    DisposableEffect(room, bar) { onDispose { room.remove(bar) } }
    return onGloballyPositioned { at -> room.set(bar, (root.height - at.positionInWindow().y.roundToInt()).coerceAtLeast(0)) }
}

/**
 * How far above its window's bottom edge the message window stands, in px. The window itself already ends above the system bar
 * ([systemBarPx]), so what the bottom bar ([barPx]) or the keyboard ([keyboardPx]) takes counts only past that.
 */
internal fun messageLiftPx(barPx: Int, keyboardPx: Int, systemBarPx: Int): Int = (maxOf(barPx, keyboardPx) - systemBarPx).coerceAtLeast(0)

/**
 * [state]'s bar in a small window of its own, which opens over every sheet and dialog on the screen: for a message whose action (Undo) must
 * stay in reach whatever it was chosen from. It stands where [PixelSnackbarHost] does: right above the bottom bar ([LocalBottomBarRoom]) or the
 * keyboard, else at the bottom edge above the system bar. The window is as large as the bar and takes no focus, so the page or sheet behind it works on.
 */
@Composable
fun PixelSnackbarWindow(state: SnackbarHostState) {
    val bar = state.currentSnackbarData ?: return
    val density = LocalDensity.current
    val lift = messageLiftPx(LocalBottomBarRoom.current?.px ?: 0, WindowInsets.ime.getBottom(density), WindowInsets.navigationBars.getBottom(density))
    // A window per bar: a later one opens over what was opened since.
    key(bar) {
        Dialog({}, DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                window?.run {
                    setWindowAnimations(0) // the bar's own fade
                    clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
                    attributes = attributes.apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = lift }
                }
            }
            CompositionLocalProvider(LocalDensity provides density) { PixelSnackbarHost(state) }
        }
    }
}
