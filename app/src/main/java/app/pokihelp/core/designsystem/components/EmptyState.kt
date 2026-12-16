package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.blinkGapMs
import app.pokihelp.core.designsystem.isLifecycleStarted
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Handoff EmptyState: Bitto pose + label title + body + one button. Bitto bobs 2dp and blinks unless reduced motion; pro mode hides Bitto. */
@Composable
fun EmptyState(pose: BittoPose, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { if (!LocalProMode.current) BittoArt(pose) }, title, body, action)

/** Spec §5: a stepped 2dp bob (a whole-pixel translation, so the layout never moves) and a blink at random gaps. Still under reduced motion. */
@Composable
private fun BittoArt(pose: BittoPose) {
    val reduced = rememberReducedMotion()
    val up = rememberBobUp(!reduced)
    var blink by remember { mutableStateOf(false) }
    val run = !reduced && isLifecycleStarted()
    // On a narrow phone the keyboard leaves too little room for the full size and the text.
    @OptIn(ExperimentalLayoutApi::class) val tight = LocalWidthClass.current == WidthClass.Compact && WindowInsets.isImeVisible
    if (run && pose.blinks) LaunchedEffect(pose) {
        blink = false // a blink cut off by a pose change or a stop must not leave the eyes shut
        while (true) {
            delay(blinkGapMs(Random.Default))
            blink = true
            delay(PokiMotion.blinkMs.toLong())
            blink = false
        }
    }
    BittoImage(
        pose, if (tight) Dense.emptyArtTight else Dense.emptyArt, Modifier.graphicsLayer { translationY = if (up.value) -PokiMotion.bobDp.dp.snapPx(density) else 0f },
        shut = blink && run,
    )
}

@Composable
private fun EmptyStateLayout(modifier: Modifier, art: @Composable () -> Unit, title: String, body: String, action: (@Composable () -> Unit)?) {
    Column(modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        art()
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.label, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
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
