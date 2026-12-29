package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.screenPadding

/**
 * A pinned bar for a screen's main actions: a full-width row under a 1dp line, 12dp above and below the buttons and the page's own margin at the sides. The
 * caller puts it at the bottom of a Box over its scrolling content and pads that content by the bar's measured height. Children size with
 * weight(1f) only: fillMaxHeight here would take the whole screen.
 */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, pad: Dp = screenPadding(), line: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Column(modifier.fillMaxWidth().bottomBarRoom().background(MaterialTheme.colorScheme.background)) {
        if (line) PixelDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = pad, vertical = 12.dp), Arrangement.spacedBy(8.dp), Alignment.Top, content)
    }
}
