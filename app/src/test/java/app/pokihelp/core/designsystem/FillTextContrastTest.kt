package app.pokihelp.core.designsystem

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dark mode pass (wave 2): every text colour a screen uses for words or numbers reads at 4.5:1 on every fill it sits on, by day and
 * by night (the page, cards, raised inputs and icon tiles). The night red was 4.2:1 on the tile fill before this pass.
 */
class FillTextContrastTest {
    private fun check(dark: Boolean) {
        val c = if (dark) PokiDarkColors else PokiLightColors
        val x = if (dark) PokiDarkExtended else PokiLightExtended
        val inks = mapOf("onSurface" to c.onSurface, "onSurfaceVariant" to c.onSurfaceVariant, "value" to x.value, "warning" to x.warning, "error" to c.error, "success" to x.success)
        val fills = mapOf("page" to c.surface, "card" to x.cardFill, "raised" to x.raisedFill, "tile" to x.tileFill)
        for ((i, ink) in inks) for ((f, fill) in fills) {
            val ratio = contrast(ink, fill)
            assertTrue("$i on $f, dark=$dark: $ratio", ratio >= 4.5)
        }
    }

    @Test fun dayTextReadsOnEveryFill() = check(dark = false)
    @Test fun nightTextReadsOnEveryFill() = check(dark = true)
}
