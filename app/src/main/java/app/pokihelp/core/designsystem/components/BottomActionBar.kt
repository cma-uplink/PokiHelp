package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * A pinned bar for a screen's main actions: a full-width row with a 1 dp line along its top edge. The caller puts it at the bottom of a Box over its scrolling
 * content and pads that content by the bar's measured height. Children size with weight(1f) only: fillMaxHeight here would take the whole screen.
 */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().background(c.surfaceContainerLow)
            .drawBehind { drawLine(c.outline, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
            .heightIn(min = 88.dp).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top, content = content,
    )
}
