package app.pokihelp.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * UI audit A1 (2026-12-25): gold is the one primary action; a selected control is the ink fill with cream words and a small
 * corner notch (so the state never rests on colour alone), and an unselected one stays the cream raised fill with its border.
 * At night the inverse holds: a cream fill with ink words, which stands out on the navy page the same way.
 */
@Immutable
data class SelectionLook(val fill: Color, val content: Color, val notch: Color)

/** The selected look for [c]: the inverse surface (ink by day, cream by night) and its own ink for words and the notch. */
fun selectionLook(c: ColorScheme): SelectionLook = SelectionLook(c.inverseSurface, c.inverseOnSurface, c.inverseOnSurface)

/** [selectionLook] for the current theme. */
val MaterialTheme.selection: SelectionLook @Composable get() = selectionLook(colorScheme)

/** How much of the ink unselected tab words keep (UI audit A2: "ink at 70%", not a pale grey). */
const val UnselectedInkAlpha = 0.7f

/** Unselected tab words: the [ink] at 70% over [page], dimmer than the selected ink but still above 4.5:1 (UI audit A2). */
fun unselectedInk(ink: Color, page: Color): Color = ink.copy(alpha = UnselectedInkAlpha).compositeOver(page)

/** WCAG 2 contrast ratio of [a] on [b] (a translucent [a] is first laid over [b]), 1.0 to 21.0. */
fun contrastOver(a: Color, b: Color): Double = contrast(if (a.alpha < 1f) a.compositeOver(b) else a, b)

/** Of [first] and [second], the one that reads best on [background] (higher contrast; [first] on a tie). */
fun bestContrast(background: Color, first: Color, second: Color): Color =
    if (contrastOver(second, background) > contrastOver(first, background)) second else first
