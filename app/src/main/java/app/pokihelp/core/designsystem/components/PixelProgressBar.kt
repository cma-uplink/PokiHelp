package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.round

/** How often the indeterminate chunk steps: slower under reduced motion, never still. */
internal fun progressFrameMs(reduced: Boolean): Long = (if (reduced) PokiMotion.reducedProgressFrameMs else PokiMotion.progressFrameMs).toLong()

/** First block of the indeterminate [chunk] at [frame] on a bar of [blocks] blocks: one block per frame, wrapping. */
internal fun progressChunkStart(frame: Int, blocks: Int, chunk: Int = 3): Int = if (blocks <= chunk) 0 else frame % (blocks - chunk + 1)

/**
 * Progress bar, 12dp tall: the one value bar (1dp border, track, one continuous teal fill, no stripes). [progress] null = indeterminate:
 * a 3-block chunk of 6dp blocks steps across every PokiMotion.progressFrameMs. Under reduced motion it steps slower
 * ([PokiMotion.reducedProgressFrameMs]); parked in the middle it read as a frozen install.
 */
@Composable
fun PixelProgressBar(
    progress: Float?, modifier: Modifier = Modifier,
    color: Color = MaterialTheme.pokiColors.value, trackColor: Color = MaterialTheme.pokiColors.track,
) {
    val outline = MaterialTheme.colorScheme.outline
    val reduced = rememberReducedMotion()
    var frame by remember { mutableIntStateOf(0) }
    val frameMs = progressFrameMs(reduced)
    if (progress == null) LaunchedEffect(frameMs) { while (true) { delay(frameMs); frame++ } }
    Canvas(
        modifier.fillMaxWidth().height(12.dp).semantics {
            progressBarRangeInfo = if (progress == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
    ) {
        val p = progress ?: 0f
        drawValueBar(p, p, color, color, trackColor, outline)
        if (progress == null) {
            val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)
            val block = round(6.dp.toPx())
            val gap = round(2.dp.toPx())
            val blocks = ((size.width - 2 * b + gap) / (block + gap)).toInt()
            val start = progressChunkStart(frame, blocks)
            for (i in start until minOf(start + 3, blocks)) drawRect(color, Offset(b + i * (block + gap), b), Size(block, size.height - 2 * b))
        }
    }
}
