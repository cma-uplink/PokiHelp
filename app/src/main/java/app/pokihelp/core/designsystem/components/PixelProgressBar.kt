package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.pokiColors

/** A share of something (A9-13): the one value bar, 8 dp high. Work under way has the [CodeProgressBar]. */
@Composable
fun PixelProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.pokiColors.value) {
    val track = MaterialTheme.pokiColors.track
    Canvas(
        modifier.fillMaxWidth().height(BarHeight).semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
    ) {
        drawValueBar(progress, color, track)
    }
}
