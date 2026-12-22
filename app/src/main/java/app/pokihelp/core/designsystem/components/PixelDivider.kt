package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One solid 1dp outlineVariant line, full width. Dashes are kept for guesses only (GuessTag). */
@Composable
fun PixelDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.fillMaxWidth(), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}
