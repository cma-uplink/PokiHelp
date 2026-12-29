package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.HdTwins
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType

/** Label text in the label role by default (the pixel face only when [style] is the tag or [PixelChrome] is on): shows [text] as written; [spokenText] is what TalkBack reads. */
@Composable
fun PixelText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.label, color: Color = Color.Unspecified, maxLines: Int = 1, spokenText: String = text) =
    Text(text, modifier.semantics { contentDescription = spokenText }, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/**
 * Pixel glyph at the nearest whole-number scale of its art, centred in a [size] box (spec §3.1). The layout size is
 * always [size]; the art may overhang by under half a step into its own transparent margin, never clipped. [fine] false keeps the
 * 16-grid drawing, as the design has it on buttons.
 */
@Composable
internal fun PixelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = Dense.glyph, tint: Color = LocalContentColor.current, fine: Boolean = true) {
    val density = LocalDensity.current
    val art = if (!fine) icon else HdTwins.pick(icon, size.value, density.density, nearest = true) // HD spec H2 ruling 1: the twin only where it is not smaller
    val artPx = art.viewportWidth.toInt()
    val side = with(density) { (PixelArt.nearestScale(artPx, size.value, density.density) * artPx).toDp() }
    Box(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image } else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        // Coloured action glyphs keep their own fill; only the tint's alpha (e.g. a disabled 38%) applies to them.
        val coloured = PixelIcons.isColoured(icon)
        Image(
            rememberVectorPainter(art), null,
            Modifier.requiredSize(side).then(if (coloured && tint.isSpecified && tint.alpha < 1f) Modifier.alpha(tint.alpha) else Modifier),
            // Shaded arrows keep their light and shade: the tint multiplies their greys instead of filling them flat.
            colorFilter = when {
                coloured || !tint.isSpecified -> null
                PixelIcons.isShaded(icon) -> ColorFilter.tint(tint, BlendMode.Modulate)
                else -> ColorFilter.tint(tint)
            },
        )
    }
}
