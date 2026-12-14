package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlin.math.round

/** 2dp dashes in outlineVariant between list rows; dash and gap 4dp (the 4dp base grid). */
@Composable
fun DashedDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(2.dp)) {
        val dash = round(4.dp.toPx())
        var x = 0f
        while (x < size.width) { drawRect(color, Offset(x, 0f), Size(minOf(dash, size.width - x), size.height)); x += 2 * dash }
    }
}
