package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion

/** The widest a [PixelDialog] gets, so a tablet or landscape phone keeps a readable column. */
val PixelDialogMaxWidth = 420.dp

/**
 * The pixel dialog chrome (the sprite viewer's): c8 tile with the outline border on surfaceContainerLow, at most
 * [PixelDialogMaxWidth] wide. It pops open in three quick steps (item 15; at once under reduced motion) and closes at once. The content
 * scrolls, so 1.3× text and landscape always fit. Back, and a tap outside when [dismissOnOutside], call [onDismissRequest].
 */
@Composable
fun PixelDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) = Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnOutside)) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setWindowAnimations(0) }
    val pop = rememberDialogPop()
    PixelDialogSurface(modifier.graphicsLayer { val f = dialogPopFrame(pop()); scaleX = f.scale; scaleY = f.scale; alpha = f.alpha }, content)
}

/** The dialog's tile without the window, so previews and screenshots can draw it inline. */
@Composable
fun PixelDialogSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.padding(16.dp).widthIn(max = PixelDialogMaxWidth), contentAlignment = Alignment.Center) {
        Surface(
            modifier.fillMaxWidth(), shape = PixelShapes.c8, color = c.surfaceContainerLow, contentColor = c.onSurface,
        ) {
            Column(
                Modifier.pixelBorder(color = c.outline, shape = PixelShapes.c8).verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Rhythm.item), content = content,
            )
        }
    }
}

/**
 * A question before something that cannot be undone: [title] (the question), at most one [text] line, and two equal buttons with Cancel at
 * the left. [delete]: the main button is never gold but a plain one with the bin and its label in the problem colour. Back, a tap
 * outside and Cancel are the same. [cancel] words the way back; [deleteIcon] false leaves the bin out ("Discard").
 */
@Composable
fun ConfirmDialog(title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, text: String? = null, delete: Boolean = false, cancel: String = "Cancel", deleteIcon: Boolean = true) =
    PixelDialog(onDismiss, Modifier.semantics { paneTitle = title }) { ConfirmDialogBody(title, confirm, onConfirm, onDismiss, text, delete, cancel, deleteIcon) }

/** The [ConfirmDialog]'s content, for screenshots in a [PixelDialogSurface]. */
@Composable
fun ConfirmDialogBody(title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, text: String? = null, delete: Boolean = false, cancel: String = "Cancel", deleteIcon: Boolean = true) = Column {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    if (text != null) Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.fillMaxWidth().padding(top = 16.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(cancel, onDismiss, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
        if (delete && !deleteIcon) PixelButton(confirm, onConfirm, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Delete, icon = null)
        else PixelButton(confirm, onConfirm, Modifier.weight(1f).fillMaxHeight(), style = if (delete) PixelButtonStyle.Delete else PixelButtonStyle.Primary)
    }
}

/** Frames of the dialog's pop: three, one [PokiMotion.dissolveFrameMs] each. */
internal const val DIALOG_POP_FRAMES = 3

/** The dialog tile's size and opacity at [progress] 0..1 of its pop, in whole frames: 88% → 100% and 40% → 100%. */
internal data class DialogPop(val scale: Float, val alpha: Float)

internal fun dialogPopFrame(progress: Float): DialogPop {
    val q = if (progress <= 0f) 0f else if (progress >= 1f) 1f else kotlin.math.ceil(progress * DIALOG_POP_FRAMES) / DIALOG_POP_FRAMES
    return DialogPop(0.88f + 0.12f * q, 0.4f + 0.6f * q)
}

/** The pop's progress for drawing; already done under reduced motion and in previews. */
@Composable
private fun rememberDialogPop(): () -> Float {
    val reduced = rememberReducedMotion()
    val p = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) p.snapTo(1f)
        else p.animateTo(1f, tween(PokiMotion.dissolveFrameMs * DIALOG_POP_FRAMES, easing = androidx.compose.animation.core.LinearEasing))
    }
    return { p.value }
}
