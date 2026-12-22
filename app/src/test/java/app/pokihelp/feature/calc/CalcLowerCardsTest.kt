package app.pokihelp.feature.calc

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.buttonColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lower cards (task 4): item swaps caption, one gold action, the teal Compare tile. */
class CalcLowerCardsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun itemSwapsSayWhoseItemWhenDefenderIsOpen() {
        assertNull(itemSwapsCaption(CalcSide.ATTACKER, "Garchomp", "Earthquake"))
        assertEquals("For Garchomp's Earthquake", itemSwapsCaption(CalcSide.DEFENDER, "Garchomp", "Earthquake"))
    }

    @Test fun onlySaveIsEverGold() {
        for (comparing in listOf(true, false)) for (saved in listOf(true, false)) {
            val gold = goldActions(comparing, saved)
            assertFalse("Compare" in gold); assertTrue(gold.size <= 1)
        }
        assertEquals(setOf("Save"), goldActions(comparing = true, saved = false))
    }

    @Test fun compareOnIsTealNotGold() {
        val on = compareLook(true, PokiLightColors, PokiLightExtended)
        assertEquals(PokiLightExtended.value, on.fill); assertEquals(PokiLightExtended.cardFill, on.ink)
        assertNotEquals(PokiLightColors.primaryContainer, on.fill)
        assertEquals(buttonColors(PixelButtonStyle.Secondary, true, PokiLightColors, PokiLightExtended), compareLook(false, PokiLightColors, PokiLightExtended))
        assertTrue(contrast(PokiDarkExtended.cardFill, PokiDarkExtended.value) >= 4.5)
    }
}
