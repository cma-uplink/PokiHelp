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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.ScaleStep
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

enum class StatusTone { GOOD, WARN, BAD, NEUTRAL }

/**
 * The one status system (UI audit A5): Good is a check in green, Watch a "!" in amber, Problem a triangle in red. The shape always
 * comes with the colour, so the state never rests on colour alone; a neutral note ("Not yet", "Checking") gets the info glyph.
 */
fun statusGlyph(tone: StatusTone): Glyph? = when (tone) {
    StatusTone.GOOD -> Glyphs.check
    StatusTone.WARN -> Glyphs.watch
    StatusTone.BAD -> Glyphs.problem
    StatusTone.NEUTRAL -> null
}

/** [statusGlyph] for the places that take an [ImageVector]; the neutral note has the info glyph there. */
fun statusIcon(tone: StatusTone): ImageVector = when (tone) {
    StatusTone.GOOD -> Glyphs.check.icon
    StatusTone.WARN -> Glyphs.watch.icon
    StatusTone.BAD -> Glyphs.problem.icon
    StatusTone.NEUTRAL -> PixelIcons.info
}

/** The status system's names for the three tones, as help text says them; neutral has none. */
fun statusName(tone: StatusTone): String? = when (tone) {
    StatusTone.GOOD -> "Good"
    StatusTone.WARN -> "Watch"
    StatusTone.BAD -> "Problem"
    StatusTone.NEUTRAL -> null
}

/** The badge with its tone's own glyph ([statusIcon]): the form the team tabs and the grade use. [pad]: its side padding, 6 in a column of badges. */
@Composable
fun StatusBadge(text: String, tone: StatusTone, modifier: Modifier = Modifier, pad: Dp = BADGE_PAD, align: Alignment.Horizontal = Alignment.CenterHorizontally) =
    StatusBadge(text, statusIcon(tone), tone, modifier, pad, align)

/** The fill, the ink and the 1dp edge of a tone (the design's `.bdg` and `.grd`): the badge and the grade tile share them. */
data class ToneColors(val fill: Color, val ink: Color, val edge: Color)

@Composable
fun toneColors(tone: StatusTone): ToneColors {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    return when (tone) {
        StatusTone.GOOD -> ToneColors(x.successContainer, x.onSuccessContainer, x.success)
        StatusTone.WARN -> ToneColors(x.warningContainer, x.onWarningContainer, x.warning)
        StatusTone.BAD -> ToneColors(c.errorContainer, c.onErrorContainer, c.error)
        StatusTone.NEUTRAL -> ToneColors(c.surfaceContainerHigh, c.onSurface, c.outline)
    }
}

/**
 * Icon + word on a tone's fill: flat c2, 1dp edge in the tone's colour, 24dp at least. A check, warning, cross or minus given as
 * [icon] draws as the tone's own mark, so a status never has two pictures; any other [icon] (a swap, a star) stays.
 */
@Composable
fun StatusBadge(
    text: String, icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier, pad: Dp = BADGE_PAD, align: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    val glyph = if (StatusPictures.any { it === icon }) statusGlyph(tone) else null
    val k = toneColors(tone)
    StatusBadgeBody(text, k.fill, k.ink, k.edge, modifier, pad, align) { BadgeIcon(glyph, icon, k.ink) }
}

/** The same tag in a scale step's colours (faster / tie / slower). */
@Composable
fun StatusBadge(text: String, icon: ImageVector, step: ScaleStep, modifier: Modifier = Modifier) =
    StatusBadgeBody(text, step.fill, step.ink, MaterialTheme.colorScheme.outline, modifier) { BadgeIcon(null, icon, step.ink) }

/** The mark and the word in the tone's ink with no fill, for a line of text. */
@Composable
fun StatusText(text: String, tone: StatusTone, modifier: Modifier = Modifier) =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        statusGlyph(tone)?.let { PixelGlyph(it, height = MARK_H, tint = statusInk(tone)) }
        PixelText(text, color = statusInk(tone), maxLines = Int.MAX_VALUE)
    }

/** The pictures that mean a status in older call sites; the badge draws the tone's flat mark for them. */
private val StatusPictures by lazy {
    listOf(PixelIcons.check, PixelIcons.warn, PixelIcons.cross, PixelIcons.minus, Glyphs.check.icon, Glyphs.watch.icon, Glyphs.problem.icon)
}

private val BADGE_PAD = 8.dp

/** The height of a mark in a badge. */
private val MARK_H = 10.dp

@Composable
private fun BadgeIcon(glyph: Glyph?, icon: ImageVector, ink: Color) =
    if (glyph != null) PixelGlyph(glyph, height = MARK_H, tint = ink) else PixelImage(icon, 16.dp, null, tint = ink)

@Composable
private fun StatusBadgeBody(text: String, bg: Color, fg: Color, edge: Color, modifier: Modifier, pad: Dp = BADGE_PAD, align: Alignment.Horizontal = Alignment.CenterHorizontally, mark: @Composable () -> Unit) {
    Row(
        modifier.heightIn(min = 24.dp).pixelSurface(shape = PixelShapes.c2, fill = bg, borderColor = edge).padding(horizontal = pad, vertical = 2.dp), // a wrapped sentence keeps off the border
        horizontalArrangement = Arrangement.spacedBy(6.dp, align), verticalAlignment = Alignment.CenterVertically, // centred in a badge that fills its column
    ) {
        mark()
        PixelText(text, style = MaterialTheme.pokiType.label.forLabel(text), color = fg, maxLines = Int.MAX_VALUE)
    }
}
