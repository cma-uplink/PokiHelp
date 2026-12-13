package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.art.Bitto
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay

/** Bitto poses available to [EmptyState]. */
enum class BittoPose { Idle, Happy, Thinking, Sleeping, Error, Celebrating }

/** Existing callers (Material symbol icon). Screens move to the Bitto version in Steps 4-7. */
@Composable
fun EmptyState(icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { Icon(painterResource(icon), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }, title, body, action)

/** Handoff EmptyState: Bitto pose at 3x + Silkscreen title + body + one button. Idle bobs 2dp every 600ms unless reduced motion. */
@Composable
fun EmptyState(pose: BittoPose, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { BittoArt(pose) }, title, body, action)

@Composable
private fun BittoArt(pose: BittoPose) {
    var up by remember { mutableStateOf(false) }
    val bob = pose == BittoPose.Idle && !rememberReducedMotion()
    if (bob) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.bobFrameMs.toLong()); up = !up } }
    val art = when (pose) {
        BittoPose.Idle -> if (bob && up) Bitto.idleBob else Bitto.idle
        BittoPose.Happy -> Bitto.happy
        BittoPose.Thinking -> Bitto.thinking
        BittoPose.Sleeping -> Bitto.sleeping
        BittoPose.Error -> Bitto.error
        BittoPose.Celebrating -> Bitto.celebrating
    }
    PixelImage(art, artPx = 24, targetDp = 72.dp, contentDescription = null)
}

@Composable
private fun EmptyStateLayout(modifier: Modifier, art: @Composable () -> Unit, title: String, body: String, action: (@Composable () -> Unit)?) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        art()
        Text(title.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.pixel16, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
internal fun EmptyStateSamples() = Column {
    EmptyState(BittoPose.Thinking, "No Pokémon found", "Check the spelling or clear filters.")
    EmptyState(R.drawable.ic_wifi_off, "You're offline", "Reconnect to load data.")
}

@Preview(showBackground = true) @Composable private fun EmptyLight() = PokiHelpTheme(darkTheme = false) { Surface { EmptyStateSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun EmptyDark() = PokiHelpTheme(darkTheme = true) { Surface { EmptyStateSamples() } }
