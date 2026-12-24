package app.pokihelp.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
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
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.ranked.OneLineText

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
 * The pixel update dialog (spec 3): the mascot, "Wardeko <v> is here", the release's first lines, then the area for [state].
 * Back or a tap outside is [UpdateDialogActions.onLater] before a download starts and [UpdateDialogActions.onHide] after.
 * [state] is read lazily: while a download runs only the progress part reads it, so the rest of the dialog stays still.
 */
@Composable
fun UpdateDialog(release: AppRelease, state: () -> UpdateDialogState, actions: UpdateDialogActions) {
    val settled by remember(state) { derivedStateOf { settledState(state()) } }
    PixelDialog(onDismissRequest = { if (settled?.let(::closeRecordsLater) == true) actions.onLater() else actions.onHide() }) {
        UpdateDialogBody(release, settled, state, actions)
    }
}

/** [settled] is null while downloading (see [settledState]); [state] gives the live numbers then. */
@Composable
internal fun UpdateDialogBody(release: AppRelease, settled: UpdateDialogState?, state: () -> UpdateDialogState, actions: UpdateDialogActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val notes = remember(release.notes) { whatsNew(release.notes) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        // While the scout walks the bar (downloading, then arrived) he is not also drawn up here: one mascot at a time.
        poseFor(settled)?.let { BittoImage(it, 48.dp) }
        Column(Modifier.weight(1f)) {
            OneLineText("Update available", style = t.eyebrow, color = muted)
            // A sentence: it wraps at word breaks rather than shrinking to an ellipsis at 360 dp and 1.3×.
            Text("${AppIdentity.APP_NAME} ${release.versionName} is here", Modifier.semantics { heading() }, style = t.title)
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
    StateArea(release, settled, state, actions)
}

@Composable
private fun StateArea(release: AppRelease, settled: UpdateDialogState?, state: () -> UpdateDialogState, actions: UpdateDialogActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val wide = Modifier.fillMaxWidth()
    val gold = settled?.let(::goldAction)
    Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        when (settled) {
            null -> {
                DownloadProgress(state)
                Text("It keeps downloading if you close this.", style = t.caption, color = muted)
                ButtonPair("Cancel", "Cancel the download", actions.onCancel, "Hide", "Hide, keep downloading", actions.onHide)
            }
            UpdateDialogState.Offer -> {
                Text(sizeLine(release), style = t.body, color = muted)
                PixelButton(gold!!, actions.onUpdateNow, wide)
                LaterAndSkip(actions)
            }
            // Only reached through [settledState], which never lets a download through.
            is UpdateDialogState.Downloading -> Unit
            UpdateDialogState.NeedsPermission -> {
                Text(ALLOW_UPDATES_LINE, style = t.body)
                PixelButton(gold!!, actions.onAllow, wide, spokenText = "Allow updates in Android settings")
                PixelButton("Later", actions.onHide, wide, style = PixelButtonStyle.Secondary)
            }
            UpdateDialogState.Ready -> {
                ArrivedProgress()
                Text("Downloaded and checked. Your teams stay.", style = t.body)
                PixelButton(gold!!, actions.onInstall, wide)
                PixelButton("Later", actions.onHide, wide, style = PixelButtonStyle.Secondary)
            }
            UpdateDialogState.Installing -> {
                PixelProgressBar(null)
                Text(INSTALLING_LINE, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.body)
            }
            is UpdateDialogState.Failed -> {
                Text(settled.reason, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.body)
                if (settled.canRetry) {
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

/**
 * The scout walking over the bar, the bar, "67%" and "12.4 of 18.5 MB · 8s left". The only part that reads the moving numbers, so a
 * tick redraws just this. Both texts are sized once from a fixed widest sample, with tabular digits, so they neither re-shrink nor
 * jitter per tick; the walker's track has a fixed height, so the rows never jump.
 */
@Composable
private fun DownloadProgress(state: () -> UpdateDialogState) {
    val d = state() as? UpdateDialogState.Downloading ?: return
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        WalkerTrack { DownloadWalker(d.percent, d.line, it) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelProgressBar(d.percent?.let { it / 100f }, Modifier.weight(1f))
            // Fixed room for "100%", so the bar doesn't jump as the number grows.
            Box(Modifier.width(PERCENT_ROOM), contentAlignment = Alignment.CenterEnd) {
                if (d.percent != null) SampleFitText(d.percentText, PERCENT_SAMPLE, t.numberMid)
            }
        }
    }
    // Not a live region: it changes five times a second. The bar carries the value for TalkBack.
    SampleFitText(if (d.percent == null) "${d.percentText} ${d.line}" else d.line, PROGRESS_SAMPLE, t.body, color = muted)
}

/** Ready: the full bar with the scout at its end, holding up his lantern. */
@Composable
private fun ArrivedProgress() = Column {
    WalkerTrack { ArrivedWalker(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelProgressBar(1f, Modifier.weight(1f))
        Box(Modifier.width(PERCENT_ROOM), contentAlignment = Alignment.CenterEnd) {
            SampleFitText(PERCENT_SAMPLE, PERCENT_SAMPLE, MaterialTheme.pokiType.numberMid)
        }
    }
}

/** The walker's track over the bar: as wide as the bar, so 0% and 100% are its two ends. */
@Composable
private fun WalkerTrack(walker: @Composable (Modifier) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    walker(Modifier.weight(1f))
    Spacer(Modifier.width(PERCENT_ROOM))
}

/** Room beside the bar for "100%". */
private val PERCENT_ROOM = 64.dp

/** The widest the percentage gets. */
internal const val PERCENT_SAMPLE = "100%"

/** The widest progress line: the longest time-left form with the largest sizes. */
internal const val PROGRESS_SAMPLE = "888.8 of 888.8 MB · 88m 88s left"

/**
 * One line for text that changes often: the size is fitted once to [sample] (keyed on the style and width, not the text),
 * down to 80%, then an ellipsis. Digits are tabular, so the width holds still as they change.
 */
@Composable
private fun SampleFitText(text: String, sample: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val room = constraints.maxWidth
        val fitted = remember(sample, style, room, measurer) {
            val base = style.copy(fontFeatureSettings = "tnum")
            var scale = 1f
            while (scale > 0.8f && measurer.measure(sample, base.copy(fontSize = base.fontSize * scale), softWrap = false, maxLines = 1).size.width > room) {
                scale = (scale - 0.05f).coerceAtLeast(0.8f)
            }
            base.copy(fontSize = base.fontSize * scale)
        }
        Text(text, color = color, style = fitted, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }

/** Two secondary buttons side by side in one face (Inter when either label needs it). */
@Composable
private fun ButtonPair(
    first: String, firstSpoken: String, onFirst: () -> Unit,
    second: String, secondSpoken: String, onSecond: () -> Unit,
    secondShorter: List<String> = emptyList(),
) = LabelGroup(listOf(first, second) + secondShorter) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton(first, onFirst, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = firstSpoken)
        PixelButton(second, onSecond, Modifier.weight(1f), style = PixelButtonStyle.Secondary, shorter = secondShorter, spokenText = secondSpoken)
    }
}

/** "Skip this version" becomes "Skip" when half the row is too narrow (360 dp at 1.3×); the row keeps one face either way. */
@Composable
private fun LaterAndSkip(actions: UpdateDialogActions) = ButtonPair(
    "Later", "Later, ask again in 3 days", actions.onLater,
    "Skip this version", "Skip this version", actions.onSkip, secondShorter = listOf("Skip"),
)

/** the line under the update button, for example 18.5 MB then a restart. The size is left out when the release doesn't state it. */
internal fun sizeLine(release: AppRelease): String {
    if (release.apkSize <= 0) return "Downloads here, then restarts ${AppIdentity.APP_NAME}. Your teams stay."
    val tenths = (release.apkSize + 50_000) / 100_000
    return "${tenths / 10}.${tenths % 10} MB download, then ${AppIdentity.APP_NAME} restarts. Your teams stay."
}

/** Null (a download is running) shows the searching pose. */
internal fun poseFor(settled: UpdateDialogState?): BittoPose? = when (settled) {
    null, is UpdateDialogState.Downloading -> null // the walker below is the mascot
    UpdateDialogState.Offer -> BittoPose.Wave
    UpdateDialogState.NeedsPermission -> BittoPose.Thinking
    UpdateDialogState.Ready -> null // the walker below holds his lantern up
    UpdateDialogState.Installing -> BittoPose.Determined
    is UpdateDialogState.Failed -> BittoPose.Worried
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
