package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiType

/** inverseSurface bar: icon + text + optional action (Silkscreen, inversePrimary). */
@Composable
fun PixelSnackbar(message: String, modifier: Modifier = Modifier, icon: ImageVector = PixelIcons.info, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, shadowOffset = 2.dp, depth = depthForShadow(2.dp),
        ).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = c.inverseOnSurface)
        Text(message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.pokiType.body, color = c.inverseOnSurface)
        if (actionLabel != null) SnackbarAction(actionLabel, onAction)
    }
}

/** Square-cornered 48dp action: no pill ripple; pressed state underlines the label. inversePrimary on inverseSurface is >= 6:1 in both themes. */
@Composable
private fun SnackbarAction(label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(source, null, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(), style = MaterialTheme.pokiType.pixel16, color = MaterialTheme.colorScheme.inversePrimary,
            textDecoration = if (pressed) TextDecoration.Underline else TextDecoration.None,
        )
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
