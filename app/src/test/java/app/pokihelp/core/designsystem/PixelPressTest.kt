package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelPressTest {
    @Test fun aQuickTapStillShowsForTheMinimumHold() {
        val s = pressReleaseSteps(downMs = 10, reduced = false)
        assertEquals(PressStep(PixelPress.PRESS_ALPHA, PixelPress.MIN_HOLD_MS - 10), s.first())
        assertEquals(0f, s.last().alpha)
    }

    @Test fun aLongPressStepsOffWithoutExtraHold() {
        val s = pressReleaseSteps(downMs = 500, reduced = false)
        assertEquals(listOf(PressStep(PixelPress.PRESS_ALPHA, 0), PressStep(PixelPress.PRESS_ALPHA / 2, PixelPress.STEP_MS), PressStep(0f, 0)), s)
    }

    @Test fun reducedMotionSnapsOffAfterTheHold() {
        val s = pressReleaseSteps(downMs = 0, reduced = true)
        assertEquals(listOf(PressStep(PixelPress.PRESS_ALPHA, PixelPress.MIN_HOLD_MS), PressStep(0f, 0)), s)
    }

    @Test fun everyStepIsALevelNotAFade() {
        // Two lit levels at most: full and half. Anything else would be a fade.
        val levels = listOf(false, true).flatMap { r -> listOf(0L, 50L, 400L).flatMap { pressReleaseSteps(it, r) } }.map { it.alpha }.toSet()
        assertEquals(setOf(PixelPress.PRESS_ALPHA, PixelPress.PRESS_ALPHA / 2, 0f), levels)
    }

    /** The highlight shows on the page and on cards in both themes, and the row's text still reads on top of it. */
    @Test fun theHighlightShowsAndTextStillReads() {
        val themes = listOf(
            Triple("light", PokiLightColors, PokiLightExtended),
            Triple("dark", PokiDarkColors, PokiDarkExtended),
        )
        for ((n, c, x) in themes) {
            for ((where, bg) in mapOf("page" to c.background, "card" to x.cardFill, "surface" to c.surface)) {
                val lit = c.onSurface.copy(alpha = PixelPress.PRESS_ALPHA).compositeOver(bg)
                assertTrue("$n $where: press tint too faint (${contrast(lit, bg)})", contrast(lit, bg) >= 1.15)
                assertTrue("$n $where: text on the press tint ${contrast(c.onSurface, lit)}", contrast(c.onSurface, lit) >= 4.5)
                assertTrue("$n $where: muted text on the press tint ${contrast(c.onSurfaceVariant, lit)}", contrast(c.onSurfaceVariant, lit) >= 3.0)
            }
        }
    }

    @Test fun focusIsQuieterThanAPress() = assertTrue(PixelPress.FOCUS_ALPHA < PixelPress.PRESS_ALPHA && PixelPress.FOCUS_ALPHA > 0f)

}
