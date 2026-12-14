package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** Index of the first (largest) style whose width fits [availablePx]; the last one when none fit. */
fun pickTitleStyleIndex(availablePx: Int, widthsPx: List<Int>): Int =
    widthsPx.indexOfFirst { it <= availablePx }.let { if (it < 0) widthsPx.lastIndex else it }

/** M3 TopAppBar restyled: 56dp, background, no elevation, optional voxel title icon, Silkscreen Bold title (24sp, stepping down to 16sp; upper-case on screen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, titleIcon: ImageVector? = null, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            if (title != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (titleIcon != null) VoxelIcon(titleIcon, null)
                val measurer = rememberTextMeasurer()
                val upper = title.uppercase()
                val styles = listOf(MaterialTheme.pokiType.pixel24Bold, MaterialTheme.pokiType.pixel16.copy(fontWeight = FontWeight.Bold))
                val widths = remember(upper, styles, measurer) { styles.map { measurer.measure(upper, it).size.width } }
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    Text(
                        upper, Modifier.semantics { heading(); contentDescription = title },
                        style = styles[pickTitleStyleIndex(constraints.maxWidth, widths)], maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        modifier = modifier,
        navigationIcon = { navigationIcon?.invoke() },
        actions = actions,
        expandedHeight = Dense.topBar,
        // Status bar plus side cutouts and side nav bars (the M3 default ignores cutouts).
        windowInsets = SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, scrolledContainerColor = c.background, titleContentColor = c.onSurface),
    )
}

@Composable
internal fun TopAppBarSamples() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PixelTopAppBar("Home", actions = {
        PixelIconButton(PixelIcons.search, "Search", {})
        Spacer(Modifier.width(10.dp))
        SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(116.dp), showCheck = false, contentDescriptions = listOf("Doubles", "Singles"))
    })
    PixelTopAppBar("Settings", navigationIcon = { PixelIconButton(PixelIcons.back, "Back", {}) })
}

@Preview(showBackground = true) @Composable private fun TopBarLight() = PokiHelpTheme(darkTheme = false) { Surface { TopAppBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TopBarDark() = PokiHelpTheme(darkTheme = true) { Surface { TopAppBarSamples() } }
