package app.pokihelp.feature.typechart

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.weakness.timesText

/** Fill and ink for a damage multiplier, the same everywhere: hot for ×2 and up, cool for resists, inverse for ×0. */
@Composable
fun multiplierColors(m: Double): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    return when {
        m == 0.0 -> c.inverseSurface to c.inverseOnSurface
        m < 0.5 -> ext.success to ext.onSuccess
        m < 1.0 -> ext.successContainer to ext.onSuccessContainer
        m == 1.0 -> c.surfaceContainerLowest to c.onSurfaceVariant
        m <= 2.0 -> c.errorContainer to c.onErrorContainer
        else -> c.error to c.onError
    }
}

/** A raised badge with the multiplier in the hand-drawn pixel numerals ("×4", "×½"); TalkBack reads "4 times", "half". */
@Composable
fun MultiplierBadge(m: Double, modifier: Modifier = Modifier, small: Boolean = false) {
    val (bg, fg) = multiplierColors(m)
    Box(
        modifier.widthIn(min = if (small) 36.dp else 44.dp).heightIn(min = if (small) 24.dp else 28.dp)
            .pixelSurface(PixelShapes.c4, fill = bg, shadowOffset = 2.dp, depth = SlabDepth.Low)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelNumber(timesText(m), fg, capHeight = if (small) 9.sp else 12.sp, style = MaterialTheme.pokiType.label, contentDescription = multiplierSpoken(m))
    }
}
