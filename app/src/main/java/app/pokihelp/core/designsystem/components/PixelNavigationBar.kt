package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

class PixelNavItem(val label: String, val icon: ImageVector)

/** M3 NavigationBar restyled (handoff §2): 88dp on surfaceContainer, 2dp outline top border + bevel, gold 56×36 c4 active tile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Column(
        modifier.background(c.surfaceContainer).drawBehind {
            val b = round(2.dp.toPx())
            drawRect(c.outline, Offset.Zero, Size(size.width, b))
            drawRect(ext.bevelHi, Offset(0f, b), Size(size.width, b))
        }.windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple or pill
            NavigationBar(Modifier.height(88.dp), containerColor = Color.Transparent, tonalElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    NavigationBarItem(
                        selected = on, onClick = { onSelect(i) }, alwaysShowLabel = true,
                        icon = {
                            Box(
                                Modifier.size(56.dp, 36.dp).then(
                                    if (on) Modifier.pixelSurface(
                                        shape = PixelShapes.c4, fill = c.primaryContainer, borderColor = c.outline, shadowColor = ext.shadow,
                                        shadowOffset = 2.dp, bevel = true, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
                                    ) else Modifier,
                                ),
                                contentAlignment = Alignment.Center,
                            ) { PixelIcon(item.icon, null, size = 32.dp) }
                        },
                        label = { PixelText(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = c.onPrimaryContainer, selectedTextColor = c.onSurface,
                            unselectedIconColor = c.onSurfaceVariant, unselectedTextColor = c.onSurfaceVariant,
                        ),
                    )
                }
            }
        }
    }
}

internal val previewNavItems = listOf(
    PixelNavItem("Home", PixelIcons.home), PixelNavItem("Dex", PixelIcons.dex), PixelNavItem("Calc", PixelIcons.calc),
    PixelNavItem("Teams", PixelIcons.teams), PixelNavItem("Meta", PixelIcons.meta),
)

@Composable
internal fun NavigationBarSamples() = Column {
    PixelNavigationBar(previewNavItems, 0, {})
    PixelNavigationBar(previewNavItems, 2, {})
}

@Preview(showBackground = true) @Composable private fun NavLight() = PokiHelpTheme(darkTheme = false) { Surface { NavigationBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavDark() = PokiHelpTheme(darkTheme = true) { Surface { NavigationBarSamples() } }
