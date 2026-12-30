package app.pokihelp.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.updateNotes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.components.DialogTitle
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.home.NoteHeading
import app.pokihelp.feature.home.NoteLine

/** Everything the update dialog can do; [UpdateDialogHost] wires each to the updater and the saved answers. */
class UpdateDialogActions(
    val onUpdateNow: () -> Unit,
    val onCancel: () -> Unit,
    val onInstall: () -> Unit,
    val onAllow: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenPage: () -> Unit,
    val onLater: () -> Unit,
    val onSkip: () -> Unit,
    val onHide: () -> Unit,
)

/**
 * The update pop-up: one title that says where the update stands, one line under it, and its buttons. The offer and the ready update also show
 * the first notes. Back or a tap outside is [UpdateDialogActions.onHide] while it downloads or installs, else [UpdateDialogActions.onLater].
 * [state] is read lazily: while a download runs only the progress part reads it, so the rest of the dialog stays still.
 */
@Composable
fun UpdateDialog(release: AppRelease, state: () -> UpdateDialogState, actions: UpdateDialogActions) {
    val settled by remember(state) { derivedStateOf { settledState(state()) } }
    PixelDialog(onDismissRequest = { closeUpdate(settled, actions) }) { UpdateDialogBody(release, settled, state, actions) }
}

/** Closing without an answer: Later before a download starts, else only hidden. */
private fun closeUpdate(settled: UpdateDialogState?, actions: UpdateDialogActions) = if (settled?.let(::closeRecordsLater) == true) actions.onLater() else actions.onHide()

/** [settled] is null while downloading (see [settledState]); [state] gives the live numbers then. */
@Composable
internal fun ColumnScope.UpdateDialogBody(release: AppRelease, settled: UpdateDialogState?, state: () -> UpdateDialogState, actions: UpdateDialogActions) {
    val title = updateTitle(release.versionName, settled)
    val gold = settled?.let(::goldAction)
    if (settled is UpdateDialogState.Failed) DialogTitle(title) { closeUpdate(settled, actions) }
    else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        if (settled == UpdateDialogState.NeedsPermission) SoftLine(ALLOW_UPDATES_LINE) else if (settled == UpdateDialogState.Ready) SoftLine("Your teams stay.")
    }
    when (settled) {
        null -> {
            DownloadProgress(state)
            TwoButtons { m ->
                PixelButton("Hide", actions.onHide, m, style = PixelButtonStyle.Secondary, spokenText = "Hide, keep downloading")
                PixelButton("Cancel", actions.onCancel, m, style = PixelButtonStyle.Secondary, spokenText = "Cancel the download")
            }
        }
        UpdateDialogState.Offer -> {
            FirstNotes(release)
            SoftLine(sizeLine(release))
            PixelButton(gold!!, actions.onUpdateNow, Modifier.fillMaxWidth().padding(top = 8.dp))
            TwoButtons(0.dp) { m ->
                PixelButton("Later", actions.onLater, m, style = PixelButtonStyle.Secondary, spokenText = "Later, ask again in 3 days")
                PixelButton("Skip this version", actions.onSkip, m, style = PixelButtonStyle.Secondary)
            }
        }
        // Only reached through [settledState], which never lets a download through.
        is UpdateDialogState.Downloading -> Unit
        UpdateDialogState.NeedsPermission -> TwoButtons { m ->
            PixelButton("Later", actions.onLater, m, style = PixelButtonStyle.Secondary, spokenText = "Later, ask again in 3 days")
            PixelButton(gold!!, actions.onAllow, m, spokenText = "Allow updates in Android settings")
        }
        UpdateDialogState.Ready -> {
            FirstNotes(release)
            TwoButtons { m ->
                PixelButton("Later", actions.onLater, m, style = PixelButtonStyle.Secondary, spokenText = "Later, ask again in 3 days")
                PixelButton(gold!!, actions.onInstall, m)
            }
        }
        UpdateDialogState.Installing -> {
            PixelProgressBar(null, Modifier.padding(top = 4.dp))
            SoftLine(INSTALLING_LINE, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        is UpdateDialogState.Failed -> {
            Column {
                Text(settled.reason, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.pokiType.body)
                SoftLine("Your version still works")
            }
            if (settled.canRetry) TwoButtons(4.dp) { m ->
                PixelButton(RELEASE_PAGE, actions.onOpenPage, m, style = PixelButtonStyle.Secondary, icon = Glyphs.external.icon, spokenText = "Open the release page")
                PixelButton(gold!!, actions.onRetry, m)
            } else PixelButton(gold!!, actions.onOpenPage, Modifier.fillMaxWidth().padding(top = 4.dp), icon = Glyphs.external.icon, spokenText = "Open the release page")
        }
    }
}

@Composable
private fun SoftLine(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** At most three notes of the new version, each under its heading. */
@Composable
private fun FirstNotes(release: AppRelease) {
    val groups = remember(release) { updateNotes(release) }
    if (groups.isEmpty()) return
    Column(Modifier.padding(vertical = 4.dp)) {
        groups.forEachIndexed { i, g ->
            val top = Modifier.padding(top = if (i > 0) 8.dp else 0.dp)
            if (g.title == null) Spacer(top) else NoteHeading(g.title, top)
            g.lines.forEach { NoteLine(it) }
        }
    }
}

/** Two buttons of one width and one height side by side, [top] more than the pop-up's gap above them. */
@Composable
private fun TwoButtons(top: Dp = 8.dp, buttons: @Composable RowScope.(Modifier) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = top).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f).fillMaxHeight()) }

/** "63%" large beside "2.9 of 4.6 MB", over the bar. The only part that reads the moving numbers, so a tick redraws just this; its digits are tabular, so nothing jitters. */
@Composable
private fun DownloadProgress(state: () -> UpdateDialogState) {
    val d = state() as? UpdateDialogState.Downloading ?: return
    val t = MaterialTheme.pokiType
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Not a live region: it changes five times a second. The bar carries the value for TalkBack.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (d.percent != null) Text(d.percentText, Modifier.weight(1f).alignByBaseline(), style = t.numberHero, maxLines = 1)
            Text(d.line, Modifier.alignByBaseline(), style = t.caption.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelProgressBar(d.percent?.let { it / 100f })
    }
}

/** the line under the update button, for example 18.5 MB then a restart. The size is left out when the release doesn't state it. */
internal fun sizeLine(release: AppRelease): String {
    if (release.apkSize <= 0) return "Downloads here, then restarts ${AppIdentity.APP_NAME}. Your teams stay."
    val tenths = (release.apkSize + 50_000) / 100_000
    return "${tenths / 10}.${tenths % 10} MB download, then ${AppIdentity.APP_NAME} restarts. Your teams stay."
}

// Previews: every state, in light, dark and 360 dp at 1.3× text.

private val previewRelease = AppRelease(
    "0.18.0", 1800,
    "## Added\n- Updates download and install inside ${AppIdentity.APP_NAME}, with a moving percentage. No more trips to GitHub.\n" +
        "- Four kinds of notifications.\n- A home-screen widget for your team.",
    "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0", apkSize = 18_500_000,
)

private val previewActions = UpdateDialogActions({}, {}, {}, {}, {}, {}, {}, {}, {})

internal class UpdateDialogStates : PreviewParameterProvider<UpdateDialogState> {
    override val values = sequenceOf(
        UpdateDialogState.Offer,
        UpdateDialogState.Downloading(67, "67%", "12.4 of 18.5 MB"),
        UpdateDialogState.NeedsPermission,
        UpdateDialogState.Ready,
        UpdateDialogState.Installing,
        UpdateDialogState.Failed("The download stopped. Check your connection and try again.", canRetry = true),
        UpdateDialogState.Failed("This update can't download here. Open the release page instead.", canRetry = false),
    )
}

@Composable
private fun UpdateDialogPreview(state: UpdateDialogState, dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)) {
        Box(contentAlignment = Alignment.Center) {
            PixelDialogSurface { UpdateDialogBody(previewRelease, settledState(state), { state }, previewActions) }
        }
    }
}

@Preview(name = "Update dialog, light", widthDp = 411, heightDp = 760)
@Composable private fun UpdateDialogLight(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, false)

@Preview(name = "Update dialog, dark", widthDp = 411, heightDp = 760, backgroundColor = 0xFF1B1B1F)
@Composable private fun UpdateDialogDark(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, true)

@Preview(name = "Update dialog, 360 dp at 1.3×", widthDp = 360, heightDp = 760, fontScale = 1.3f)
@Composable private fun UpdateDialogNarrowLargeText(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, false)
