package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.PokiNavAccents
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round

private val NAV_HEIGHT = 100.dp

class PixelNavItem(val label: String, val icon: ImageVector, val accent: Color)

/** Voxel bottom bar (spec §2.3): wood (light) / royal indigo (dark) with gold trim; voxel icons on pedestals; active tab lifts. */
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val inset = WindowInsets.navigationBars.getBottom(LocalDensity.current) // split the colours over the content area only
    Column(
        modifier.fillMaxWidth().drawBehind {
            val b = round(2.dp.toPx())
            drawRect(n.navBottom)
            drawRect(n.navTop, Offset.Zero, Size(size.width, ((size.height - inset) / 2f)))
            drawRect(n.navBorder, Offset.Zero, Size(size.width, b))
            drawRect(n.navTrim, Offset(0f, b), Size(size.width, b))
            drawRect(n.navTrimDark, Offset(0f, 2 * b), Size(size.width, b))
        }.windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            Modifier.fillMaxWidth().height(NAV_HEIGHT).padding(top = 8.dp, bottom = 6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.Bottom,
        ) {
            items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun NavKey(item: PixelNavItem, on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val n = MaterialTheme.pokiColors
    val reduced = rememberReducedMotion()
    val spec = if (reduced) snap() else tween<Dp>(PokiMotion.navHopMs, easing = PokiMotion.stepEasing(PokiMotion.navHopSteps))
    val lift by animateDpAsState(if (on) PokiMotion.navLiftDp.dp else 0.dp, spec, label = "navLift")
    val top = if (on) item.accent else n.navPedestal
    val pedestal = remember(top) {
        SpriteSlotArt.pedestal(
            PedestalSize.Medium, top = top, side = lerp(top, Color.Black, 0.45f),
            highlight = if (on) lerp(item.accent, Color.White, 0.4f) else top,
        )
    }
    Column(
        modifier.heightIn(min = 48.dp).selectable(selected = on, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 48dp icon (2x of 24px art) sits on a 40x8dp pedestal (1x) that stays visible below it; the lift has its own 6dp of headroom.
        Box(Modifier.size(64.dp, 48.dp + 8.dp + PokiMotion.navLiftDp.dp).alpha(if (on) 1f else 0.75f), contentAlignment = Alignment.BottomCenter) {
            PixelImage(pedestal, PedestalSize.Medium.width, 40.dp, null, Modifier.offset(y = 16.dp)) // art is 8dp tall, centred in its 40dp square: drop it to the box floor
            PixelImage(item.icon, 24, 48.dp, null, Modifier.padding(bottom = 8.dp).offset(y = -lift))
        }
        PixelText(item.label, color = if (on) n.navLabelActive else n.navLabel)
    }
}

internal val previewNavItems = listOf(
    PixelNavItem("Home", VoxelIcons.home, PokiNavAccents.home), PixelNavItem("Dex", VoxelIcons.dex, PokiNavAccents.dex),
    PixelNavItem("Calc", VoxelIcons.calc, PokiNavAccents.calc), PixelNavItem("Teams", VoxelIcons.teams, PokiNavAccents.teams),
    PixelNavItem("Meta", VoxelIcons.meta, PokiNavAccents.meta),
)

@Composable
internal fun NavigationBarSamples() = Column {
    PixelNavigationBar(previewNavItems, 0, {})
    PixelNavigationBar(previewNavItems, 2, {})
}

@Preview(showBackground = true) @Composable private fun NavLight() = PokiHelpTheme(darkTheme = false) { Surface { NavigationBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavDark() = PokiHelpTheme(darkTheme = true) { Surface { NavigationBarSamples() } }
