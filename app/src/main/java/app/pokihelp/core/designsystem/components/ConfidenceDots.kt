package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Confidence
import app.pokihelp.core.designsystem.pokiType

/** "●●○" for how sure a guess is, with its word when [showWord]. Shape, not colour, says it; [word] lets a caller soften "unlikely". */
@Composable
fun ConfidenceDots(c: Confidence, modifier: Modifier = Modifier, showWord: Boolean = false, word: String = c.word) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = word },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(c.dots, style = MaterialTheme.pokiType.body, color = muted, maxLines = 1, softWrap = false)
        if (showWord) Text(word, style = MaterialTheme.pokiType.body, color = muted, maxLines = 1, softWrap = false)
    }
}
