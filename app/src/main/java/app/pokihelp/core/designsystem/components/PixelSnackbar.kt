package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.resultFeedback
import androidx.compose.runtime.getValue
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay

/** inverseSurface bar: icon + text + optional action (label style, inversePrimary). */
@Composable
fun PixelSnackbar(message: String, modifier: Modifier = Modifier, icon: ImageVector = PixelIcons.info, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, depth = depthForShadow(2.dp),
        ).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PixelIcon(icon, null, tint = c.inverseOnSurface)
        Text(message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.pokiType.body, color = c.inverseOnSurface)
        if (actionLabel != null) SnackbarAction(actionLabel, onAction)
    }
}

/** Square-cornered 48dp action: no pill ripple; pressed state underlines the label. inversePrimary on inverseSurface is >= 6:1 in both themes. */
@Composable
private fun SnackbarAction(label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(source, null, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.inversePrimary,
            textDecoration = if (pressed) TextDecoration.Underline else TextDecoration.None,
        )
    }
}

/** For SnackbarHost: `SnackbarHost(state) { PixelSnackbar(it) }`. */
@Composable
fun PixelSnackbar(data: SnackbarData, modifier: Modifier = Modifier) =
    PixelSnackbar(data.visuals.message, modifier, actionLabel = data.visuals.actionLabel, onAction = data::performAction)

/**
 * The app's snackbar host: M3's SnackbarHost with [PixelSnackbar]. M3 always fades and scales each bar in and out and
 * offers no way to change that, so under reduced motion this host shows the bar itself with the 100ms cross-fade,
 * keeping M3's timing (4 s, 10 s or until dismissed, lengthened by the accessibility settings) and its announcement.
 */
@Composable
fun PixelSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    // Every result message passes through here, including the view models' ones, so the Success/Reject blip is fired once per
    // bar as it shows (resultFeedback reads its wording; neutral news stays silent), through rememberFeedback like any tap.
    val fire = rememberFeedback()
    val showing = state.currentSnackbarData
    LaunchedEffect(showing) { showing?.let { resultFeedback(it.visuals.message)?.let(fire) } }
    if (!rememberReducedMotion()) {
        SnackbarHost(state, modifier) { PixelSnackbar(it) }
        return
    }
    val current = state.currentSnackbarData
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        val v = current.visuals
        val ms = when (v.duration) {
            SnackbarDuration.Short -> 4_000L
            SnackbarDuration.Long -> 10_000L
            SnackbarDuration.Indefinite -> Long.MAX_VALUE
        }
        delay(a11y?.calculateRecommendedTimeoutMillis(ms, containsIcons = true, containsText = true, containsControls = v.actionLabel != null) ?: ms)
        current.dismiss()
    }
    Crossfade(current, modifier, animationSpec = tween(PokiMotion.reducedCrossfadeMs), label = "snackbar") { data ->
        if (data != null) PixelSnackbar(data, Modifier.semantics { liveRegion = LiveRegionMode.Polite; dismiss { data.dismiss(); true } })
    }
}

@Composable
internal fun SnackbarSamples() = Column {
    PixelSnackbar("Data updated to Reg M-D", icon = PixelIcons.check, actionLabel = "Details")
    PixelSnackbar("Couldn't check — try again later", icon = PixelIcons.warn)
}

@Preview(showBackground = true) @Composable private fun SnackLight() = PokiHelpTheme(darkTheme = false) { Surface { SnackbarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SnackDark() = PokiHelpTheme(darkTheme = true) { Surface { SnackbarSamples() } }
