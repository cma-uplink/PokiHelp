package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType

internal const val GUESS_TAG_TEXT = "? Guess"

/** Marks a value the app guessed (Q14). The only dashed thing in the app: a 1dp border, 2dp dash and 2dp gap, in `onSurfaceVariant`. */
@Composable
fun GuessTag(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        // One node, spoken as the word, not "question mark Guess" (the box description would otherwise read with the child text).
        modifier.clearAndSetSemantics { contentDescription = "Guess" }.heightIn(min = 20.dp).drawBehind {
            val w = 1.dp.toPx()
            drawRect(
                ink, topLeft = Offset(w / 2, w / 2),
                size = Size(size.width - w, size.height - w),
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))),
            )
        }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(GUESS_TAG_TEXT, style = MaterialTheme.pokiType.label.forLabel(GUESS_TAG_TEXT), color = ink, maxLines = 1) }
}
