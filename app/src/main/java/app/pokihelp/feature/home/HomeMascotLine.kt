package app.pokihelp.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.LocalMascotSetting
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.mascot.MascotSpot
import app.pokihelp.core.designsystem.mascot.MascotSpotSize
import app.pokihelp.core.designsystem.mascot.MascotState
import app.pokihelp.core.designsystem.mascot.mascotSpoken
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType

/** The line is at least the spot's own 48dp: it grows when the bubble wraps (Q51), never shrinks. */
internal val MASCOT_LINE_MIN: Dp = MascotSpotSize

/** Drawn under Lively and Quiet, outside Pro mode; under Off or in Pro the team card moves up (Q51). */
internal fun mascotLineShown(setting: MascotSetting, pro: Boolean): Boolean = setting != MascotSetting.OFF && !pro

private val TAIL_WIDTH = 8.dp
private val TAIL_HEIGHT = 10.dp

/**
 * Home's top line: the mascot, and while it has something to say, its bubble beside it with a tail pointing back at it.
 * No bubble: the mascot alone, same height. A tap on the bubble closes it. [onSpotShown] hears each cue the spot showed.
 */
@Composable
fun MascotLine(cue: MascotCue, state: MascotState, modifier: Modifier = Modifier, onSpotShown: ((MascotCue) -> Unit)? = null) {
    if (!mascotLineShown(LocalMascotSetting.current, LocalProMode.current)) return
    val spoken = mascotSpoken(state.bubble)
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().heightIn(min = MASCOT_LINE_MIN), verticalAlignment = Alignment.CenterVertically) {
        MascotSpot(cue, state)
        onSpotShown?.let { heard -> LaunchedEffect(cue) { heard(cue) } }
        // Always composed, so a new line changes in place and the polite live region announces it; the spot stays decorative.
        Box(
            Modifier.weight(1f).padding(start = 6.dp).semantics { liveRegion = LiveRegionMode.Polite; spoken?.let { contentDescription = it } },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (spoken != null) Row(
                Modifier.clearAndSetSemantics { }.pointerInput(state) { detectTapGestures { state.close() } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tail(c.outlineVariant)
                Box(
                    Modifier.weight(1f, fill = false).heightIn(min = 36.dp).pixelSurface(PixelShapes.c4, c.surfaceContainer, borderColor = c.outline)
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    contentAlignment = Alignment.CenterStart,
                ) { Text(spoken, style = MaterialTheme.pokiType.body, color = c.onSurface) }
            }
        }
    }
}

/** A stepped pixel triangle, 8 by 10dp, pointing at the mascot (the leading edge, so RTL mirrors it). */
@Composable
private fun Tail(color: androidx.compose.ui.graphics.Color) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(TAIL_WIDTH, TAIL_HEIGHT)) {
        val px = size.width / 8f
        val rows = 10
        val draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            for (r in 0 until rows) {
                val dist = kotlin.math.abs(r - 4.5f)
                val start = kotlin.math.round(dist * 1.6f).toInt() // the tip row is nearest the mascot
                if (start < 8) drawRect(color, Offset(start * px, r * px), Size((8 - start) * px, px))
            }
        }
        if (rtl) scale(-1f, 1f) { draw() } else draw()
    }
}

// Previews: a tap makes the mascot say one of its tips, which is how the bubble opens.
@Composable
private fun PreviewLine(dark: Boolean, speak: Boolean, setting: MascotSetting = MascotSetting.LIVELY) = PokiHelpTheme(darkTheme = dark) {
    val state = rememberMascotState(MascotScreen.HOME)
    if (speak) LaunchedEffect(state) { state.tap(0L, true) }
    androidx.compose.runtime.CompositionLocalProvider(LocalMascotSetting provides setting) {
        Surface { MascotLine(MascotCue(BittoPose.Idle, null), state, Modifier.padding(horizontal = 16.dp)) }
    }
}

@Preview(showBackground = true, widthDp = 411) @Composable private fun MascotLineIdle() = PreviewLine(false, false)
@Preview(showBackground = true, widthDp = 411) @Composable private fun MascotLineTip() = PreviewLine(false, true)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun MascotLineLarge() = PreviewLine(false, true)
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun MascotLineDark() = PreviewLine(true, true)
@Preview(showBackground = true, widthDp = 411) @Composable private fun MascotLineQuiet() = PreviewLine(false, false, MascotSetting.QUIET)
