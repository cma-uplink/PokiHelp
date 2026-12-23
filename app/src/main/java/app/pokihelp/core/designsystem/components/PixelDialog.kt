package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pixelBorder

/** The widest a [PixelDialog] gets, so a tablet or landscape phone keeps a readable column. */
val PixelDialogMaxWidth = 420.dp

/**
 * The pixel dialog chrome (the sprite viewer's): c8 tile with the outline border on surfaceContainerLow, at most
 * [PixelDialogMaxWidth] wide. It opens and closes with no animation, so reduced motion needs no second version. The content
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
    PixelDialogSurface(modifier, content)
}

/** The dialog's tile without the window, so previews and screenshots can draw it inline. */
@Composable
fun PixelDialogSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.padding(12.dp).widthIn(max = PixelDialogMaxWidth), contentAlignment = Alignment.Center) {
        Surface(
            modifier.fillMaxWidth().pixelBorder(color = c.outline, shape = PixelShapes.c8),
            shape = PixelShapes.c8, color = c.surfaceContainerLow, contentColor = c.onSurface,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Rhythm.item), content = content,
            )
        }
    }
}
