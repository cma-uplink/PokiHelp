package app.pokihelp.core.designsystem.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelGlyphsTest {
    /** Every multiplier the app shows is drawn in the pixel numerals. */
    @Test fun coversEveryMultiplierText() {
        listOf("×4", "×2", "×1", "×½", "×¼", "×0", "×2*", "4×", "2×", "½", "¼", "0").forEach { assertTrue(it, PixelGlyphs.supports(it)) }
    }

    @Test fun otherTextFallsBack() {
        assertFalse(PixelGlyphs.supports("×1.5"))
        assertFalse(PixelGlyphs.supports(""))
        assertNull(PixelGlyphs.word("×3"))
    }

    /** Glyphs sit side by side 2px apart on one 13-row baseline. */
    @Test fun wordsAreOneRowOfGlyphs() {
        val rows = PixelGlyphs.rows("×4")
        assertEquals(PixelGlyphs.HEIGHT, rows.size)
        assertTrue(rows.all { it.length == 7 + 2 + 8 })
        val v = PixelGlyphs.word("×4")!!
        assertEquals(17f, v.viewportWidth, 0f)
        assertEquals(13f, v.viewportHeight, 0f)
    }
}
