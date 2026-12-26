package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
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
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors

enum class StatusTone { GOOD, WARN, BAD, NEUTRAL }

/**
 * The one status system (UI audit A5): Good is a check in green, Watch a "!" in amber, Problem a triangle in red. The shape always
 * comes with the colour, so the state never rests on colour alone; a neutral note ("Not yet", "Checking") gets the info glyph.
 */
fun statusIcon(tone: StatusTone): ImageVector = when (tone) {
    StatusTone.GOOD -> PixelIcons.check
    StatusTone.WARN -> StatusGlyphs.watch
    StatusTone.BAD -> PixelIcons.warn
    StatusTone.NEUTRAL -> PixelIcons.info
}

/** The status system's names for the three tones, as help text says them; neutral has none. */
fun statusName(tone: StatusTone): String? = when (tone) {
    StatusTone.GOOD -> "Good"
    StatusTone.WARN -> "Watch"
    StatusTone.BAD -> "Problem"
    StatusTone.NEUTRAL -> null
}

/** Glyphs the status system needs that the shared icon set lacks. */
object StatusGlyphs {
    /** Watch: a bold "!" (the bar, a gap, the dot), tinted by the badge. */
    val watch: ImageVector by lazy {
        PixelArt.icon(
            "status-watch",
            listOf("..####..", "..####..", "..####..", "..####..", "..####..", "..####..", "..####..", "...##...", "........", "........", "..####..", "..####.."),
        )
    }
}

/** The badge with its tone's own glyph ([statusIcon]): the form the team tabs and the grade use. */
@Composable
fun StatusBadge(text: String, tone: StatusTone, modifier: Modifier = Modifier) = StatusBadge(text, statusIcon(tone), tone, modifier)

/** Icon + word on a container colour (plan ruling 14): the shape of the "Weak spot" tag, for every verdict in the team tools. Flat c2, 1dp outline, 28dp at least. */
@Composable
fun StatusBadge(text: String, icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val (bg, fg) = when (tone) {
        StatusTone.GOOD -> x.successContainer to x.onSuccessContainer
        StatusTone.WARN -> x.warningContainer to x.onWarningContainer
        StatusTone.BAD -> c.errorContainer to c.onErrorContainer
        StatusTone.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
    }
    StatusBadgeBody(text, icon, bg, fg, modifier)
}

/** The same tag in a scale step's colours (faster / tie / slower). */
@Composable
fun StatusBadge(text: String, icon: ImageVector, step: ScaleStep, modifier: Modifier = Modifier) = StatusBadgeBody(text, icon, step.fill, step.ink, modifier)

@Composable
private fun StatusBadgeBody(text: String, icon: ImageVector, bg: Color, fg: Color, modifier: Modifier) {
    Row(
        modifier.heightIn(min = 28.dp).pixelSurface(shape = PixelShapes.c2, fill = bg).padding(horizontal = 8.dp, vertical = 2.dp), // a wrapped sentence keeps off the border
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(icon, 16.dp, null, tint = fg)
        PixelText(text, style = MaterialTheme.pokiType.label.forLabel(text), color = fg, maxLines = Int.MAX_VALUE)
    }
}
