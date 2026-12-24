package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalProMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.BubbleLine
import app.pokihelp.core.designsystem.mascot.LocalMascotSetting
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotPlayer
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.pokiType

/**
 * Handoff EmptyState: mascot pose + card-title title + body + one button, with no card of its own (Q20). The mascot plays its pose and answers taps like a corner spot
 * (the tip shows under the art), then rests on its pose with the 2dp bob and blink (still under reduced motion). Under the Off setting it keeps the bob and blink but
 * takes no taps; pro mode hides it. A null body draws no body line.
 */
@Composable
fun EmptyState(pose: BittoPose, title: String, body: String?, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { if (!LocalProMode.current) BittoArt(pose) }, title, body, action)

/**
 * Bitto for a load that failed (spec item 21): Searching while a retry is running, Offline when the phone has no network,
 * Error when it has one and the load still failed.
 */
fun loadProblemPose(online: Boolean, checking: Boolean): BittoPose = when {
    checking -> BittoPose.Searching
    !online -> BittoPose.Offline
    else -> BittoPose.Error
}

/** Spec §5: a stepped 2dp bob (a whole-pixel translation, so the layout never moves) and a blink at random gaps. Still under reduced motion. */
@Composable
private fun BittoArt(pose: BittoPose) {
    // On a narrow phone or with large text, the keyboard leaves too little room for the full size and the text.
    @OptIn(ExperimentalLayoutApi::class) val tight = !isRoomyWindow() && WindowInsets.isImeVisible
    val setting = LocalMascotSetting.current
    val off = setting == MascotSetting.OFF
    val state = rememberMascotState(MascotScreen.EMPTY)
    // One child of the spaced column, so the closed bubble adds no gap.
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MascotPlayer(
            MascotCue(pose, null), state, if (tight) Dense.emptyArtTight else Dense.emptyArt,
            if (off) MascotSetting.QUIET else setting, rest = pose, taps = !off,
        )
        BubbleLine(state, alignEnd = false)
    }
}

@Composable
private fun EmptyStateLayout(modifier: Modifier, art: @Composable () -> Unit, title: String, body: String?, action: (@Composable () -> Unit)?) {
    Column(modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        art()
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle, textAlign = TextAlign.Center)
        if (body != null) Text(body, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
internal fun EmptyStateSamples() = Column {
    EmptyState(BittoPose.Thinking, "No Pokémon found", "Check the spelling or clear filters.")
    EmptyState(BittoPose.Offline, "You're offline", "Reconnect to load data.")
}

@Preview(showBackground = true) @Composable private fun EmptyLight() = PokiHelpTheme(darkTheme = false) { Surface { EmptyStateSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun EmptyDark() = PokiHelpTheme(darkTheme = true) { Surface { EmptyStateSamples() } }
