package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** The options dialog's tag, so a test can find it. */
const val OPTIONS_DIALOG_TAG = "optionsDialog"

/**
 * Every option of one filter row in a pop-up in the middle of the screen (owner, 2026-12-26: pickers and choosers open centred, never
 * a bottom sheet): [title] (the row's label) and a close ×, then all [options] as small chips wrapping inside the tile (wrapping is
 * fine here, never in the row), then "Clear" (only with [onClear] while any is picked) and "Done". A tap picks at once, with the
 * row's own rules ([single]: one choice, a tap on the picked one clears it); the dialog stays open, so several can be picked. An
 * option whose [FilterOption.role] is a button (it opens a list of its own) closes the dialog first. Back or a tap outside closes it. [below]: a setting
 * that belongs to the choice, between the options and "Done".
 */
@Composable
fun OptionsDialog(title: String, options: List<FilterOption>, single: Boolean, onDismiss: () -> Unit, onClear: (() -> Unit)? = null, below: (@Composable () -> Unit)? = null) =
    PixelDialog(onDismiss, Modifier.testTag(OPTIONS_DIALOG_TAG).semantics { paneTitle = title }) { OptionsDialogBody(title, options, single, onDismiss, onClear, below) }

/** The [OptionsDialog]'s content without the window, so screenshots can draw it inline in a [PixelDialogSurface]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.OptionsDialogBody(title: String, options: List<FilterOption>, single: Boolean, onDismiss: () -> Unit, onClear: (() -> Unit)? = null, below: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
        PixelIconButton(PixelIcons.close, "Close", onClick = onDismiss, boxed = false)
    }
    FlowRow(
        Modifier.fillMaxWidth().then(if (single) Modifier.selectableGroup() else Modifier),
        // No gap between lines: each chip's 48 dp touch area already leaves 16 dp between the 32 dp chips.
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
    ) {
        options.forEach { o ->
            val role = o.role ?: if (single) Role.RadioButton else Role.Checkbox
            val tap = if (role == Role.Button) ({ onDismiss(); o.onClick() }) else o.onClick
            SmallFilterChip(o.label, o.selected, tap, enabled = o.enabled, leading = o.leading, role = role, spoken = o.spoken)
        }
    }
    below?.invoke()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onClear != null && options.any { it.selected }) SheetClearAction("Clear", onClear, Modifier.semantics { contentDescription = "Clear $title" })
        Spacer(Modifier.weight(1f))
        PixelButton("Done", onDismiss, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
    }
}
