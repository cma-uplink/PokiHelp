package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.launch

/**
 * Whether a sheet may show for its screen's [state], given whether it [wasShown] already. A sheet is a window of its own: drawn
 * on a screen that predictive Back is only revealing, it took the gesture and Back was cancelled (Vs the meta opened from a slot
 * sheet could not be swiped back). So it shows once its screen is resumed, stays through a pause (a system dialog, split
 * screen), and goes when the screen is covered or stopped.
 */
internal fun sheetShown(state: Lifecycle.State, wasShown: Boolean): Boolean = when {
    state.isAtLeast(Lifecycle.State.RESUMED) -> true
    state.isAtLeast(Lifecycle.State.STARTED) -> wasShown
    else -> false
}

/** [sheetShown] for the screen the sheet sits on. */
@Composable
private fun rememberSheetShown(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val last = remember { BooleanArray(1) } // not state: it only follows [state], which already recomposes this
    last[0] = sheetShown(state, last[0])
    return last[0]
}

/**
 * M3 ModalBottomSheet restyled: c8 top corners, 1dp outline border, no shadow, 55% scrim, 3-dash handle.
 * Under reduced motion it neither slides up nor down (see [rememberStillSheetState]).
 * [title] adds a header row: the title and a close X.
 *
 * Open and close slide in whole steps over [PokiMotion.sheetInMs] / [PokiMotion.sheetOutMs] (item 15). M3's own slide specs are
 * internal, so the sheet itself never slides: it starts open, like the reduced-motion sheet, and its content is drawn stepping up
 * from below. A scrim tap, back or a drag past the threshold asks the state about Hidden; the answer is no, and the content steps
 * down from wherever it is and then dismisses. Drags, flings and predictive back stay M3's; letting go a quarter of the seen
 * height down also closes it (see [sheetDragCloses]), so the keyboard's hidden part no longer counts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    titleAction: (@Composable () -> Unit)? = null, // a small action before the close X, such as SheetClearAction
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!rememberSheetShown()) return
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val dismissOnce = rememberDismissOnce(onDismissRequest)
    val slide = rememberSheetSlide(dismissOnce, reduced)
    val close = if (reduced) dismissOnce else slide::close
    val sheetState = rememberStillSheetState(close)
    val latestClose by rememberUpdatedState(close)
    slide.state = sheetState
    // The sheet is a window of its own, whose root density is the context's: carry the screen's, so a sheet always scales its text
    // as the screen under it does (wave 3 item 5: with a density set in code, as the screenshot tests do, it was lost).
    val density = LocalDensity.current
    ModalBottomSheet(
        onDismissRequest = close,
        modifier = modifier,
        sheetState = sheetState,
        shape = PixelShapes.c8Top,
        // The pixel chrome (fill, stepped border, handle) is drawn inside the content so it moves with the sheet.
        containerColor = Color.Transparent,
        contentColor = c.onSurface,
        tonalElevation = 0.dp,
        scrimColor = c.scrim.copy(alpha = 0.55f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) { CompositionLocalProvider(LocalDensity provides density) {
        val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
        Column(
            // Top inset first, outside the fill: the strip is transparent, so tall sheets stop below the status bar/cutout.
            (if (reduced) Modifier else Modifier.graphicsLayer { translationY = slide.shiftPx(size.height) })
                .closeOnDragDown({ slide.state }, bottomInsets) { latestClose() }
                .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top))
                .fillMaxWidth().background(c.surfaceContainerLow, PixelShapes.c8Top).pixelBorder(color = c.outline, shape = PixelShapes.c8Top)
                // Nav bar and keyboard in one place; the union is consumed, so callers need no imePadding of their own.
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))),
        ) {
            // UI audit A7: with a title, the handle and the title row are one header at least 48dp tall, so the whole row is the
            // place to grab (M3 drags the sheet from anything that does not scroll itself), not only the dashes.
            if (title != null) Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetHandle(top = 8.dp, bottom = 0.dp) }
                SheetTitle(title, close, titleAction)
            } else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetHandle() }
            content()
        }
    } }
}

/**
 * Whether letting go of a drag closes the sheet: it went down at least a quarter of the sheet's seen height. M3 alone closes
 * a slow drag only past half the whole sheet, and with the keyboard up that half reaches into the part hidden behind it, so
 * a drag to the keyboard's edge sprang back. [hiddenBelowPx] is the keyboard (or nav bar) part of [sheetHeightPx].
 */
internal fun sheetDragCloses(startPx: Float, endPx: Float, sheetHeightPx: Float, hiddenBelowPx: Float): Boolean {
    val seen = sheetHeightPx - hiddenBelowPx
    if (startPx.isNaN() || endPx.isNaN() || seen <= 0f) return false
    val moved = endPx - startPx
    return moved > 0f && moved >= seen / 4f
}

/**
 * Watches each gesture on the sheet without taking it: drags stay M3's (and a fling still closes). On the last finger up,
 * [onClose] runs if the sheet went far enough down per [sheetDragCloses]; M3 then springs it back, which the close's
 * step-down already allows for.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.closeOnDragDown(state: () -> SheetState?, hiddenBelow: WindowInsets, onClose: () -> Unit): Modifier =
    pointerInput(Unit) {
        fun offset(): Float = state()?.let { s -> runCatching { s.requireOffset() }.getOrNull() } ?: Float.NaN
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = offset()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
            if (sheetDragCloses(start, offset(), size.height.toFloat(), hiddenBelow.getBottom(this).toFloat())) onClose()
        }
    }

/** Steps of the sheet's slide: one every 50 ms, so 5 in and 4 out. */
internal fun sheetSteps(ms: Int): Int = maxOf(2, ms / 50)

/**
 * How far below its place the sheet's content is drawn, whole px: [enter] 0..1 brings it up from [heightPx] below; [exit] 0..1
 * takes it [heightPx] further down from where the close started; [dragPx] undoes the sheet's own move since then (it springs
 * back open when the close is refused), so the content keeps stepping down.
 */
internal fun sheetShift(enter: Float, exit: Float, heightPx: Float, dragPx: Float): Float =
    kotlin.math.round((1f - enter) * heightPx + exit * heightPx + dragPx)

/** The stepped open and close of a [PixelBottomSheet]; [dismiss] runs when the close has stepped off screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
private class SheetSlide(private val scope: CoroutineScope, private val dismiss: () -> Unit) {
    var state: SheetState? = null
    val enter = Animatable(0f)
    val exit = Animatable(0f)
    private var from = Float.NaN
    private var closing = false

    private fun offset(): Float? = state?.let { s -> runCatching { s.requireOffset() }.getOrNull() }

    fun shiftPx(heightPx: Float): Float {
        val drag = if (from.isNaN()) 0f else from - (offset() ?: from)
        return sheetShift(enter.value, exit.value, heightPx, drag)
    }

    suspend fun open() {
        enter.animateTo(1f, tween(PokiMotion.sheetInMs, easing = PokiMotion.stepEasing(sheetSteps(PokiMotion.sheetInMs))))
    }

    fun close() {
        if (closing) return
        closing = true
        from = offset() ?: Float.NaN
        scope.launch {
            exit.animateTo(1f, tween(PokiMotion.sheetOutMs, easing = PokiMotion.stepEasing(sheetSteps(PokiMotion.sheetOutMs))))
            dismiss()
            // Still here a frame later: the caller kept the sheet open, so it comes back up instead of staying hidden.
            withFrameNanos { }
            exit.snapTo(0f); from = Float.NaN; closing = false
        }
    }
}

@Composable
private fun rememberSheetSlide(dismiss: () -> Unit, reduced: Boolean): SheetSlide {
    val scope = rememberCoroutineScope()
    val slide = remember { SheetSlide(scope, dismiss) }
    LaunchedEffect(slide) { if (reduced) slide.enter.snapTo(1f) else slide.open() }
    return slide
}

/** The titled sheet's header: the title in `title` style, an optional small [action], and a bare close X in the ink (A7: red is for destructive actions only). */
@Composable
private fun SheetTitle(title: String, onClose: () -> Unit, action: (@Composable () -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
    action?.invoke()
    PixelIconButton(PixelIcons.close, "Close", onClick = onClose, boxed = false)
}

/**
 * The sheet's state (both with and without reduced motion). M3's slide specs are internal, so its slides are skipped: the sheet starts
 * Expanded (ModalBottomSheet only slides up from Hidden), and when a scrim tap, back or a drag asks to hide it, the
 * answer is to dismiss at once and refuse the slide down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberStillSheetState(dismiss: () -> Unit): SheetState {
    // Remembered: M3 keys the state on this lambda, so a new one each recomposition would reset the sheet.
    val confirm = remember(dismiss) { { value: SheetValue -> if (value == SheetValue.Hidden) { dismiss(); false } else true } }
    return rememberBottomSheetState(SheetValue.Expanded, setOf(SheetValue.Hidden, SheetValue.Expanded), confirm)
}

/**
 * [onDismissRequest] at most once per close. On back M3 asks the state about Hidden (which dismisses) and then calls
 * onDismissRequest itself, in the same frame; the guard re-arms a frame later in case the caller keeps the sheet open.
 */
@Composable
private fun rememberDismissOnce(onDismissRequest: () -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onDismissRequest)
    val scope = rememberCoroutineScope()
    return remember {
        var armed = true
        val once: () -> Unit = {
            if (armed) {
                armed = false
                latest()
                scope.launch { withFrameNanos { }; armed = true }
            }
        }
        once
    }
}

@Composable
private fun SheetHandle(top: Dp = 12.dp, bottom: Dp = 12.dp) = Row(Modifier.padding(top = top, bottom = bottom).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    repeat(3) { Box(Modifier.size(8.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
}

/** Static look of the sheet for previews and the gallery (a modal sheet can't render inline). */
@Composable
internal fun BottomSheetSamples() = Column(Modifier.padding(16.dp)) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, PixelShapes.c8Top)
            .pixelBorder(color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c8Top).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetHandle()
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rough Skin", style = MaterialTheme.pokiType.title)
            Text("Attackers that make contact lose 1/8 of their max HP.", style = MaterialTheme.pokiType.body)
        }
    }
}

@Preview(showBackground = true) @Composable private fun SheetLight() = PokiHelpTheme(darkTheme = false) { Surface { BottomSheetSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SheetDark() = PokiHelpTheme(darkTheme = true) { Surface { BottomSheetSamples() } }
