package app.pokihelp.core.designsystem

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Window width buckets (Material breakpoints, no adaptive dependency): bottom bar when Compact, side rail otherwise. */
enum class WidthClass { Compact, Medium, Expanded }

fun widthClassFor(width: Dp): WidthClass = when {
    width < 600.dp -> WidthClass.Compact
    width < 840.dp -> WidthClass.Medium
    else -> WidthClass.Expanded
}

/** Under 360dp wide (320dp phones, large display size) padding takes one step less; touch targets stay 48dp. */
fun isNarrowWindow(width: Dp): Boolean = width < 360.dp

/** Provided by the app shell from the window width; see [isNarrowWindow]. */
val LocalNarrowWindow = staticCompositionLocalOf { false }

/** Room for decoration beside body text: not a narrow window, and text at most slightly enlarged. */
@Composable
fun isRoomyWindow(): Boolean = !LocalNarrowWindow.current && LocalDensity.current.fontScale <= LargeTextFrom

/** [normal] padding, or [narrow] (one step less) in a narrow window. */
@Composable
fun narrowPad(normal: Dp, narrow: Dp): Dp = if (LocalNarrowWindow.current) narrow else normal

/** Provided by the app shell from the window width. */
val LocalWidthClass = staticCompositionLocalOf { WidthClass.Compact }

/** Medium and Expanded content is centred and capped at this width. */
val MaxContentWidth = 840.dp

/** One column on a page that owns the whole width: as wide as a page of its own ([MaxContentWidth] at most), in the middle. */
fun Modifier.onePane(): Modifier = fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = MaxContentWidth).fillMaxSize()

/** System bars plus cutouts, without the IME: chrome stays put when the keyboard opens; screens add imePadding. */
val SafeBarsInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** Screen side padding: [Spacing.screen], one step less ([Spacing.md]) in a narrow window. */
@Composable
fun screenPadding(): Dp = narrowPad(Spacing.screen, Spacing.md)
