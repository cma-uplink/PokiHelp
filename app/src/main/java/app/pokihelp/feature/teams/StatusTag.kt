package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.ScaleStep
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors

enum class StatusTone { GOOD, WARN, BAD, NEUTRAL }

/** Icon + word on a container colour (plan ruling 14): the shape of the "Weak spot" tag, for every verdict in the team tools. */
@Composable
fun StatusTag(text: String, icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val (bg, fg) = when (tone) {
        StatusTone.GOOD -> x.successContainer to x.onSuccessContainer
        StatusTone.WARN -> x.warningContainer to x.onWarningContainer
        StatusTone.BAD -> c.errorContainer to c.onErrorContainer
        StatusTone.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
    }
    StatusTagBody(text, icon, bg, fg, modifier)
}

/** The same tag in a scale step's colours (faster / tie / slower). */
@Composable
fun StatusTag(text: String, icon: ImageVector, step: ScaleStep, modifier: Modifier = Modifier) = StatusTagBody(text, icon, step.fill, step.ink, modifier)

@Composable
private fun StatusTagBody(text: String, icon: ImageVector, bg: Color, fg: Color, modifier: Modifier) {
    Row(
        modifier.pixelSurface(shape = PixelShapes.c2, fill = bg, shadowOffset = 2.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(icon, null, tint = fg)
        PixelText(text, style = MaterialTheme.pokiType.label.forLabel(text), color = fg, maxLines = Int.MAX_VALUE)
    }
}
