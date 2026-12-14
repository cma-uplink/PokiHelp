package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightGlowTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun darkPageIsDeeperInk() {
        assertEquals(Color(0xFF0C0D26), PokiDarkColors.background)
        assertEquals(PokiDarkColors.background, PokiDarkColors.surface)
        assertEquals(Color(0xFF07081C), PokiDarkColors.surfaceContainerLowest)
    }

    @Test fun secondaryTextIsBrighter() = assertEquals(Color(0xFFCACDEB), PokiDarkColors.onSurfaceVariant)

    @Test fun darkTextPassesAaOnEverySurface() {
        val c = PokiDarkColors
        val surfaces = listOf(
            c.background, c.surfaceContainerLowest, c.surfaceContainerLow, c.surfaceContainer,
            c.surfaceContainerHigh, c.surfaceContainerHighest, PokiDarkExtended.slabFill,
        )
        for (fg in listOf(c.onSurface, c.onSurfaceVariant, c.primary)) for (bg in surfaces) {
            assertTrue("$fg on $bg is ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5f)
        }
    }

    @Test fun edgeAndGlowAreNightOnly() {
        assertTrue(PokiDarkExtended.cardEdge.isSpecified)
        assertTrue(PokiDarkExtended.selectedGlow.isSpecified)
        assertFalse(PokiLightExtended.cardEdge.isSpecified)
        assertFalse(PokiLightExtended.selectedGlow.isSpecified)
        assertTrue(contrast(PokiDarkExtended.selectedGlow, PokiDarkColors.background) >= 3f)
    }
}
