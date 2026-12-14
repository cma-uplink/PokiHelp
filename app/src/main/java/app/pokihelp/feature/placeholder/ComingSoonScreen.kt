package app.pokihelp.feature.placeholder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText

/** Coming-soon tab: a centred Bitto empty state with an icon + word status. Scrolls in landscape; centred when it fits. */
@Composable
fun ComingSoonScreen(title: String, body: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(BittoPose.Sleeping, title, body, action = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    PixelIcon(PixelIcons.clock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    PixelText("Arrives soon", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            })
        }
    }
}

@Preview(showBackground = true) @Composable private fun SoonLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ComingSoonScreen("Meta stats arrive soon", "Usage trends and top teammates.") } }
@Preview(showBackground = true, backgroundColor = 0xFF0C0D26) @Composable private fun SoonDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ComingSoonScreen("Meta stats arrive soon", "Usage trends and top teammates.") } }
