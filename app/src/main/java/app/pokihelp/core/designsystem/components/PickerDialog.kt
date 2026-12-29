package app.pokihelp.core.designsystem.components

import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The picker card's test tag: a test finds an open chooser by it. */
const val PICKER_DIALOG_TAG = "pickerDialog"

/** The dimmed page around the card: a tap on it closes the picker. */
const val PICKER_SCRIM_TAG = "pickerScrim"

/** The widest a [PickerDialog] card gets (tablets, landscape), so the rows stay a readable column. */
val PickerDialogMaxWidth = 560.dp

/** The gap between the card and the window's (or keyboard's) edges. */
val PickerDialogMargin = 16.dp

/** The tallest the card gets, as a share of the window; past it the list scrolls inside the card. */
internal const val PICKER_DIALOG_MAX_SHARE = 0.85f

/** How long the card takes to fade and grow in (and out): three steps. Reduced motion: no animation. */
internal const val PICKER_DIALOG_MS = 150

/** The card's height cap: [share] of the [window], and never more than the [room] left beside the keyboard. */
internal fun pickerCardMaxHeight(window: Dp, room: Dp, share: Float = PICKER_DIALOG_MAX_SHARE): Dp = minOf(window * share, room)

/** The scrim's opacity at [progress] 0..1 of the open, in the same whole steps as the card ([dialogPopFrame]). */
internal fun pickerScrimAlpha(progress: Float): Float =
    if (progress <= 0f) 0f else if (progress >= 1f) 1f else kotlin.math.ceil(progress * DIALOG_POP_FRAMES) / DIALOG_POP_FRAMES

/**
 * A chooser as a card in the middle of the screen over the dimmed page (owner 2026-12-26: "a pop up window or screen in the
 * middle of the screen"): the move, item, nature, ability, Pokémon and type pickers. The card is the window's width less
 * [PickerDialogMargin] each side (at most [PickerDialogMaxWidth]) and wraps its content up to [PICKER_DIALOG_MAX_SHARE] of the window,
 * so a long list scrolls inside it. Its header is [title] (read as a heading), optional [actions] and the close ×. Back, the × and a
 * tap on the dimmed page close it. It fades and grows in over [PICKER_DIALOG_MS] (at once under reduced motion). The keyboard never
 * opens with it (0.35.0: the search focuses only when tapped); once open, the card moves up and shrinks above it, so the search
 * and the first rows stay in view.
 */
@Composable
fun PickerDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    titleLines: Int = 1, // more for a card named by its content (a long form name), which must read in full
    maxShare: Float = PICKER_DIALOG_MAX_SHARE, // a card drawn higher than the others
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!rememberPickerShown()) return
    val reduced = rememberReducedMotion()
    val pop = rememberPickerPop(onDismissRequest, reduced)
    // The dialog is a window of its own, whose root density is the context's: carry the screen's (as PixelBottomSheet does).
    val density = LocalDensity.current
    Dialog(
        pop::close,
        DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.run {
                setWindowAnimations(0) // the card's own fade and grow, not the platform's
                setDimAmount(0f) // the scrim is drawn below, in the modal scrim colour, and fades with the card
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            }
        }
        CompositionLocalProvider(LocalDensity provides density) {
            PickerDialogLayout(title, pop::close, modifier, pop::progress, actions = actions, titleLines = titleLines, maxShare = maxShare, content = content)
        }
    }
}

/**
 * The dimmed page and the centred card, without the window, so previews and layout tests can draw it inline. [insets] are the
 * window's edges the card keeps clear of (bars, cutout and keyboard); [progress] 0..1 is the open's fade and grow.
 */
@Composable
fun PickerDialogLayout(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    progress: () -> Float = { 1f },
    insets: WindowInsets = WindowInsets.safeDrawing,
    actions: (@Composable RowScope.() -> Unit)? = null,
    titleLines: Int = 1,
    maxShare: Float = PICKER_DIALOG_MAX_SHARE,
    content: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val c = MaterialTheme.colorScheme
    val windowHeight = maxHeight
    val latestClose by rememberUpdatedState(onClose)
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = pickerScrimAlpha(progress()) }.background(MaterialTheme.pokiColors.scrim)
            .pointerInput(Unit) { detectTapGestures { latestClose() } }
            // TalkBack closes with the × or Back; the scrim is not a second "Close" in its list.
            .clearAndSetSemantics { testTag = PICKER_SCRIM_TAG },
    )
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(insets).padding(PickerDialogMargin),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier.testTag(PICKER_DIALOG_TAG).widthIn(max = PickerDialogMaxWidth).fillMaxWidth()
                .heightIn(max = pickerCardMaxHeight(windowHeight, maxHeight, maxShare))
                .graphicsLayer { val f = dialogPopFrame(progress()); scaleX = f.scale; scaleY = f.scale; alpha = f.alpha }
                .background(c.surfaceContainerLow, PixelShapes.c8).pixelBorder(color = c.outline, shape = PixelShapes.c8)
                // A tap on the card's own padding is not a tap on the scrim beneath it.
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
                .semantics { paneTitle = title },
        ) {
            PickerDialogHeader(title, onClose, actions, titleLines)
            content()
        }
    }
}

/** The card's header: the title in the `title` style ([titleLines] at most), the [actions], and the bare close × in the ink. 48 dp tall. */
@Composable
private fun PickerDialogHeader(title: String, onClose: () -> Unit, actions: (@Composable RowScope.() -> Unit)?, titleLines: Int) = Row(
    Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
    actions?.invoke(this)
    PixelIconButton(PixelIcons.close, "Close", onClick = onClose, boxed = false)
}

/** [sheetShown] for the picker's screen: a dialog is a window too, so it waits for its screen to be resumed (predictive Back). */
@Composable
private fun rememberPickerShown(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val last = remember { BooleanArray(1) } // not state: it only follows [state], which already recomposes this
    last[0] = sheetShown(state, last[0])
    return last[0]
}

/**
 * The card's open and close: [progress] goes 0 → 1 on open and back to 0 on close, then [dismiss] runs once. Under reduced motion
 * it starts open and closes at once. Kept open by the caller, it comes back up a frame later.
 */
@Stable
private class PickerPop(private val scope: CoroutineScope, private val reduced: Boolean, private val dismiss: () -> Unit) {
    val anim = Animatable(if (reduced) 1f else 0f)
    private var closing = false

    fun progress(): Float = anim.value

    suspend fun open() {
        if (reduced) anim.snapTo(1f) else anim.animateTo(1f, tween(PICKER_DIALOG_MS, easing = LinearEasing))
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduced) anim.animateTo(0f, tween(PICKER_DIALOG_MS, easing = LinearEasing))
            dismiss()
            withFrameNanos { }
            anim.snapTo(1f); closing = false
        }
    }
}

@Composable
private fun rememberPickerPop(onDismissRequest: () -> Unit, reduced: Boolean): PickerPop {
    val latest by rememberUpdatedState(onDismissRequest)
    val scope = rememberCoroutineScope()
    val pop = remember(reduced) { PickerPop(scope, reduced) { latest() } }
    LaunchedEffect(pop) { pop.open() }
    return pop
}

/**
 * A picker as previews and screenshots show it: [page] (the screen it opened from) dimmed, filling the space given, and the card in
 * its middle, with no window insets. [content] is the picker's body, as inside [PickerDialog].
 */
@Composable
fun PickerDialogPreview(
    title: String, dark: Boolean, actions: (@Composable RowScope.() -> Unit)? = null, page: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = PokiHelpTheme(darkTheme = dark) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            page()
            PickerDialogLayout(title, {}, insets = WindowInsets(0), actions = actions, content = content)
        }
    }
}
