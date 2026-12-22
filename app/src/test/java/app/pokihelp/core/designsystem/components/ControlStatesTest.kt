package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlStatesTest {
    private val themes = listOf("light" to (PokiLightColors to PokiLightExtended), "dark" to (PokiDarkColors to PokiDarkExtended))

    @Test fun disabledPrimaryIsNotGold() {
        for ((name, t) in themes) {
            val (c, x) = t
            val b = buttonColors(PixelButtonStyle.Primary, false, c, x)
            assertNotEquals("$name disabled primary is gold", c.primaryContainer, b.fill)
            assertEquals(c.surfaceContainerHigh, b.fill)
            assertTrue("$name disabled ink contrast", contrast(b.ink, b.fill) >= 3.0)
        }
    }

    @Test fun disabledSecondaryIsAlsoQuiet() {
        for ((name, t) in themes) {
            val (c, x) = t
            val b = buttonColors(PixelButtonStyle.Secondary, false, c, x)
            assertEquals(c.surfaceContainerHigh, b.fill)
            assertTrue("$name disabled ink contrast", contrast(b.ink, b.fill) >= 3.0)
        }
    }

    @Test fun secondaryIsRaisedInDark() {
        val b = buttonColors(PixelButtonStyle.Secondary, true, PokiDarkColors, PokiDarkExtended)
        assertEquals(PokiDarkExtended.raisedFill, b.fill)
    }

    @Test fun enabledPrimaryIsGold() {
        for ((_, t) in themes) {
            val (c, x) = t
            val b = buttonColors(PixelButtonStyle.Primary, true, c, x)
            assertEquals(c.primaryContainer, b.fill)
            assertEquals(c.onPrimaryContainer, b.ink)
        }
    }

    @Test fun disabledReasonIsSpoken() {
        assertEquals("Start battle. Pick your 4", buttonSpokenLabel("Start battle", false, "Pick your 4"))
        assertEquals("Start battle", buttonSpokenLabel("Start battle", true, "Pick your 4"))
        assertEquals("Start battle", buttonSpokenLabel("Start battle", false, null))
    }
}
