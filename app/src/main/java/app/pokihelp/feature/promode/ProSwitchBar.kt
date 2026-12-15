package app.pokihelp.feature.promode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.core.designsystem.components.segmentsFitSideBySide
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.Routes

/** Gates pro mode (P11): the Settings switch, dense tokens and the switch bar. PT10 sets it to true in its last commit. */
const val PRO_MODE_READY = false

/** One tool in the switch bar: [route] is where it navigates, [spoken] its TalkBack name. */
data class ProSwitchTool(val route: String, val label: String, val spoken: String)

/** The tools pros flip between mid-battle (spec 8.10): Calc, Stat tiers, and the tracker once it is ready. */
fun proSwitchTools(trackerReady: Boolean = TRACKER_READY): List<ProSwitchTool> = listOfNotNull(
    ProSwitchTool(Routes.CALC, "Calc", "Damage calc"),
    ProSwitchTool(Routes.SPEED, "Tiers", "Stat tiers"),
    ProSwitchTool(Routes.tracker(), "Tracker", "Battle tracker").takeIf { trackerReady },
)

/** Index of [current] in [tools]; a route pattern ("tracker?team={team}") or a filled route matches by its path. -1 if absent. */
fun proSwitchIndex(current: String, tools: List<ProSwitchTool>): Int =
    tools.indexOfFirst { it.route.substringBefore('?') == current.substringBefore('?') }

private fun iconOf(route: String): ImageVector = when (route) {
    Routes.CALC -> VoxelIcons.calc
    Routes.SPEED -> VoxelIcons.tiers
    else -> ProIcons.tracker
}

private val TARGET = 48.dp
private val TRACK = 36.dp
private val ICON = 20.dp
private val GAP = 4.dp
private val SLACK = 8.dp

/**
 * P11, at the top of Calc, Stat tiers and the tracker: a segmented bar of icon + word per tool, shown only in pro mode.
 * [current] is the route shown; [onGo] opens another tool (the shell keeps each tool's state). The selected segment is
 * filled and ink-outlined (never colour alone). Icons drop when they would crowd the words (320dp at font 1.3).
 */
@Composable
fun ProSwitchBar(current: String, onGo: (String) -> Unit) {
    if (!LocalProMode.current) return
    val tools = remember { proSwitchTools() }
    val selected = proSwitchIndex(current, tools)
    val c = MaterialTheme.colorScheme
    val style = MaterialTheme.pokiType.label
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widths = remember(tools, style, measurer) { tools.map { measurer.measure(it.label, style, maxLines = 1).size.width.toFloat() } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = screenPadding())) {
        val icons = with(density) {
            segmentsFitSideBySide(constraints.maxWidth.toFloat(), widths, (ICON + GAP + SLACK).toPx(), ((PixelLines.outline + 2.dp) * 2).toPx())
        }
        val inset = (TARGET - TRACK) / 2
        Box(Modifier.fillMaxWidth().height(TARGET).selectableGroup()) {
            Box(
                Modifier.matchParentSize().padding(vertical = inset).pixelSurface(
                    shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = Color.Transparent,
                    shadowOffset = 0.dp, bevel = false, bevelHi = Color.Transparent, bevelLo = Color.Transparent,
                ),
            )
            Row(Modifier.fillMaxSize().padding(horizontal = PixelLines.outline + 2.dp)) {
                tools.forEachIndexed { i, t ->
                    val on = i == selected
                    Box(
                        Modifier.weight(1f).fillMaxHeight().selectable(on, role = Role.RadioButton) { if (!on) onGo(t.route) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (on) Box(
                            Modifier.matchParentSize().padding(vertical = inset + PixelLines.outline + 2.dp)
                                .background(c.primaryContainer, PixelShapes.c2).pixelBorder(color = c.outline, shape = PixelShapes.c2),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                            if (icons) VoxelIcon(iconOf(t.route), null, size = ICON)
                            PixelText(t.label, style = style, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant, spokenText = t.spoken)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.fillMaxSize() = fillMaxWidth().fillMaxHeight()
