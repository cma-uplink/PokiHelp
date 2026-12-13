package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType

/** inverseSurface bar: icon + text + optional action (Silkscreen, inversePrimary). */
@Composable
fun PixelSnackbar(message: String, modifier: Modifier = Modifier, icon: ImageVector = PixelIcons.info, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, shadowOffset = 2.dp,
        ).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = c.inverseOnSurface)
        Text(message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.pokiType.body, color = c.inverseOnSurface)
        if (actionLabel != null) TextButton(onAction) { Text(actionLabel.uppercase(), style = MaterialTheme.pokiType.pixel16, color = c.inversePrimary) }
    }
}

/** For SnackbarHost: `SnackbarHost(state) { PixelSnackbar(it) }`. */
@Composable
fun PixelSnackbar(data: SnackbarData, modifier: Modifier = Modifier) =
    PixelSnackbar(data.visuals.message, modifier, actionLabel = data.visuals.actionLabel, onAction = data::performAction)

@Composable
internal fun SnackbarSamples() = Column {
    PixelSnackbar("Data updated to Reg M-D", icon = PixelIcons.check, actionLabel = "Details")
    PixelSnackbar("Couldn't check — try again later", icon = PixelIcons.warn)
}

@Preview(showBackground = true) @Composable private fun SnackLight() = PokiHelpTheme(darkTheme = false) { Surface { SnackbarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SnackDark() = PokiHelpTheme(darkTheme = true) { Surface { SnackbarSamples() } }
