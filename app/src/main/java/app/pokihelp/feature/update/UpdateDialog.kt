package app.pokihelp.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.whatsNew
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.ranked.OneLineText

/** Everything the update dialog can do; [UpdateDialogHost] wires each to the updater and the saved answers. */
class UpdateDialogActions(
    val onUpdateNow: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onInstall: () -> Unit = {},
    val onAllow: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenPage: () -> Unit = {},
    val onLater: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onHide: () -> Unit = {},
)

/**
 * The pixel update dialog (spec 3): the mascot, "Wardeko <v> is here", the release's first lines, then the area for [state].
 * Back or a tap outside is [UpdateDialogActions.onLater] before a download starts and [UpdateDialogActions.onHide] after.
 */
@Composable
fun UpdateDialog(release: AppRelease, state: UpdateDialogState, actions: UpdateDialogActions) =
    PixelDialog(onDismissRequest = if (closeRecordsLater(state)) actions.onLater else actions.onHide) {
        UpdateDialogBody(release, state, actions)
    }

@Composable
internal fun UpdateDialogBody(release: AppRelease, state: UpdateDialogState, actions: UpdateDialogActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val notes = whatsNew(release.notes)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        BittoImage(poseFor(state), 48.dp)
        Column(Modifier.weight(1f)) {
            OneLineText("Update available", style = t.eyebrow, color = muted)
            OneLineText("${AppIdentity.APP_NAME} ${release.versionName} is here", Modifier.semantics { heading() }, style = t.title)
        }
    }
    if (notes.isNotEmpty()) {
        OneLineText("What's new", style = t.body.copy(fontWeight = FontWeight.SemiBold))
        // Sentences: they wrap at word breaks, never mid-word.
        notes.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("•", style = t.body, color = muted)
                Text(line, Modifier.weight(1f), style = t.body)
            }
        }
    }
    StateArea(release, state, actions)
}

@Composable
private fun StateArea(release: AppRelease, state: UpdateDialogState, actions: UpdateDialogActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val wide = Modifier.fillMaxWidth()
    val gold = goldAction(state)
    Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        when (state) {
            UpdateDialogState.Offer -> {
                Text(sizeLine(release), style = t.body, color = muted)
                PixelButton(gold!!, actions.onUpdateNow, wide)
                LaterAndSkip(actions)
            }
            is UpdateDialogState.Downloading -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    PixelProgressBar(state.percent?.let { it / 100f }, Modifier.weight(1f))
                    // Fixed room for "100%", so the bar doesn't jump as the number grows.
                    Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) {
                        if (state.percent != null) OneLineText(state.percentText, style = t.numberMid)
                    }
                }
                // Not a live region: it changes five times a second. The bar carries the value for TalkBack.
                OneLineText(if (state.percent == null) "${state.percentText} ${state.line}" else state.line, style = t.body, color = muted)
                Text("It keeps downloading if you close this.", style = t.caption, color = muted)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelButton("Cancel", actions.onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Cancel the download")
                    PixelButton("Hide", actions.onHide, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Hide, keep downloading")
                }
            }
            UpdateDialogState.NeedsPermission -> {
                Text(ALLOW_UPDATES_LINE, style = t.body)
                PixelButton(gold!!, actions.onAllow, wide, spokenText = "Allow updates in Android settings")
                PixelButton("Later", actions.onHide, wide, style = PixelButtonStyle.Secondary)
            }
            UpdateDialogState.Ready -> {
                Text("Downloaded and checked. Your teams stay.", style = t.body)
                PixelButton(gold!!, actions.onInstall, wide, shorter = listOf("Update"))
                PixelButton("Later", actions.onHide, wide, style = PixelButtonStyle.Secondary)
            }
            UpdateDialogState.Installing -> {
                PixelProgressBar(null)
                Text(INSTALLING_LINE, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.body)
            }
            is UpdateDialogState.Failed -> {
                Text(state.reason, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.body)
                if (state.canRetry) {
                    PixelButton(gold!!, actions.onRetry, wide)
                    PixelButton(RELEASE_PAGE, actions.onOpenPage, wide, style = PixelButtonStyle.Secondary, spokenText = "Open the release page")
                } else {
                    PixelButton(gold!!, actions.onOpenPage, wide, spokenText = "Open the release page")
                }
                LaterAndSkip(actions)
            }
        }
    }
}

/** Two secondary buttons side by side; "Skip this version" becomes "Skip" when half the row is too narrow (360 dp at 1.3×). */
@Composable
private fun LaterAndSkip(actions: UpdateDialogActions) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    PixelButton("Later", actions.onLater, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Later, ask again in 3 days")
    PixelButton("Skip this version", actions.onSkip, Modifier.weight(1f), style = PixelButtonStyle.Secondary, shorter = listOf("Skip"))
}

/** "18.5 MB download. Your teams stay." The size is left out when the release doesn't state it. */
internal fun sizeLine(release: AppRelease): String {
    if (release.apkSize <= 0) return "Downloads here, then restarts Wardeko. Your teams stay."
    val tenths = (release.apkSize + 50_000) / 100_000
    return "${tenths / 10}.${tenths % 10} MB download, then Wardeko restarts. Your teams stay."
}

private fun poseFor(state: UpdateDialogState): BittoPose = when (state) {
    UpdateDialogState.Offer -> BittoPose.Wave
    is UpdateDialogState.Downloading -> BittoPose.Searching
    UpdateDialogState.NeedsPermission -> BittoPose.Thinking
    UpdateDialogState.Ready -> BittoPose.Happy
    UpdateDialogState.Installing -> BittoPose.Determined
    is UpdateDialogState.Failed -> BittoPose.Worried
}

// Previews: every state, in light, dark and 360 dp at 1.3× text.

private val previewRelease = AppRelease(
    "0.18.0", 1800,
    "## Added\n- Updates download and install inside Wardeko, with a moving percentage. No more trips to GitHub.\n" +
        "- Four kinds of notifications.\n- A home-screen widget for your team.",
    "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0", apkSize = 18_500_000,
)

internal class UpdateDialogStates : PreviewParameterProvider<UpdateDialogState> {
    override val values = sequenceOf(
        UpdateDialogState.Offer,
        UpdateDialogState.Downloading(67, "67%", "12.4 of 18.5 MB · 8s left"),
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
        Box(contentAlignment = Alignment.Center) { PixelDialogSurface { UpdateDialogBody(previewRelease, state, UpdateDialogActions()) } }
    }
}

@Preview(name = "Update dialog, light", widthDp = 411, heightDp = 760)
@Composable private fun UpdateDialogLight(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, false)

@Preview(name = "Update dialog, dark", widthDp = 411, heightDp = 760, backgroundColor = 0xFF1B1B1F)
@Composable private fun UpdateDialogDark(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, true)

@Preview(name = "Update dialog, 360 dp at 1.3×", widthDp = 360, heightDp = 760, fontScale = 1.3f)
@Composable private fun UpdateDialogNarrowLargeText(@PreviewParameter(UpdateDialogStates::class) s: UpdateDialogState) = UpdateDialogPreview(s, false)
