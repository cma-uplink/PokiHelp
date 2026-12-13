package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import kotlin.math.round

/**
 * M3 tab row restyled: Silkscreen 16 labels, a square 4dp gold block under the selected tab, a 2dp outlineVariant rule.
 * The block wipes in over [PokiMotion.tabWipeFrames] hard frames (snaps under reduced motion); no sliding indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, scrollable: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) }
    val content: @Composable () -> Unit = {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            val wipe by animateFloatAsState(
                if (on) 1f else 0f,
                if (reduced) snap() else tween(PokiMotion.tabWipeFrames * PokiMotion.tabWipeFrameMs, easing = PokiMotion.stepEasing(PokiMotion.tabWipeFrames)),
                label = "tabWipe",
            )
            Tab(
                selected = on, onClick = { onSelect(i) }, modifier = Modifier.height(48.dp),
                selectedContentColor = c.onSurface, unselectedContentColor = c.onSurfaceVariant,
            ) {
                // Underline is drawn, not a child: a fillMaxWidth child collapses in the scrollable row (unbounded width).
                Box(Modifier.height(48.dp).drawBehind {
                    val h = round(4.dp.toPx())
                    drawRect(c.primaryContainer, Offset(0f, size.height - h), Size(round(size.width * wipe), h))
                }) {
                    PixelText(t, Modifier.align(Alignment.Center).padding(vertical = 4.dp))
                }
            }
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple on pixel chrome
        if (scrollable) PrimaryScrollableTabRow(selected, modifier, containerColor = c.background, edgePadding = 16.dp, indicator = {}, divider = divider, tabs = content)
        else PrimaryTabRow(selected, modifier, containerColor = c.background, indicator = {}, divider = divider, tabs = content)
    }
}

@Composable
internal fun PixelTabRowSamples() = Column(Modifier.padding(vertical = 16.dp)) {
    PixelTabRow(listOf("Stats", "Usage", "Moves"), 0, {})
    PixelTabRow(listOf("Stats", "Usage", "Counters", "Matchups", "Moves", "Abilities"), 3, {}, scrollable = true)
}

@Preview(showBackground = true) @Composable private fun TabsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelTabRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TabsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelTabRowSamples() } }
