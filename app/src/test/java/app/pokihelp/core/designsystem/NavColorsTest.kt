package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun navTokensMatchSpec() {
        with(PokiLightExtended) {
            assertEquals(Color(0xFFEFE6D0), navTop); assertEquals(Color(0xFFE8DCC2), navBottom)
            assertEquals(Color(0xFF2A1F35), navTrimDark); assertEquals(Color(0xFF5F516A), navLabel); assertEquals(Color(0xFFD9CBA8), navPedestal)
        }
        with(PokiDarkExtended) {
            assertEquals(Color(0xFF2E2560), navTop); assertEquals(Color(0xFF231C4C), navBottom)
            assertEquals(Color(0xFF6B4A00), navTrimDark); assertEquals(Color(0xFFB9B0E8), navLabel); assertEquals(Color(0xFF1A1440), navPedestal)
        }
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFC83D), e.navTrim)
        }
    }

    @Test fun activeLabelsMatchTheBar() {
        assertEquals(Color(0xFF2A1F35), PokiLightExtended.navLabelActive); assertEquals(Color(0xFFFFE38A), PokiDarkExtended.navLabelActive)
    }

    @Test fun navLabelsPassAaOnBothHalvesOfTheBar() {
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) for (bg in listOf(e.navTop, e.navBottom)) {
            assertTrue(contrast(e.navLabel, bg) >= 4.5f); assertTrue(contrast(e.navLabelActive, bg) >= 4.5f)
        }
    }

    @Test fun litIndicatorIsAmberOnParchmentGoldOnIndigoAndUnlitIsQuiet() {
        assertEquals(Color(0xFF8F4400), PokiLightExtended.navIndicator); assertEquals(Color(0xFFFFC83D), PokiDarkExtended.navIndicator)
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) assertTrue(contrast(e.navPedestal, e.navBottom) < 1.5f)
    }
}
