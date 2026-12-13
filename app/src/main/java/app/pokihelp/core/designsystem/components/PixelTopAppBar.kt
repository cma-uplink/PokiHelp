package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** M3 TopAppBar restyled: background, no elevation, Silkscreen Bold 24 title (upper-case on screen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            if (title != null) Text(
                title.uppercase(), Modifier.semantics { heading(); contentDescription = title },
                style = MaterialTheme.pokiType.pixel24Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        navigationIcon = { navigationIcon?.invoke() },
        actions = actions,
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
