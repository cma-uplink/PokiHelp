package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * One solid 1dp outlineVariant line, full width. Dashes are kept for guesses only (GuessTag). [color] is for the few rules
 * that are deliberately stronger (the outline under a table's column heads).
 */
@Composable
fun PixelDivider(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.outlineVariant) {
    HorizontalDivider(modifier.fillMaxWidth(), thickness = 1.dp, color = color)
}

/** The same line standing up, between two panes. */
@Composable
fun PixelVerticalDivider(modifier: Modifier = Modifier) = VerticalDivider(modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
