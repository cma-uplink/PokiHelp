package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.NOTCH_ROWS
import app.pokihelp.core.designsystem.components.SWITCH_CHECK
import app.pokihelp.core.designsystem.components.closeGlyph
import app.pokihelp.core.designsystem.components.navBoldOffsetPx
import app.pokihelp.core.designsystem.components.notchCells
import app.pokihelp.core.designsystem.components.retryGlyphSize
import app.pokihelp.core.designsystem.components.spriteFailed
import app.pokihelp.core.designsystem.components.switchLook
import app.pokihelp.core.designsystem.components.tipPosition
import app.pokihelp.core.designsystem.components.typeTipLabel
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shared design-system parts of the 2026-12-25 UI audit (A1, A2, A3, A7, A9): colours, contrast and pure helpers. */
class UiAuditSharedTest {
    private val themes = listOf(
        Triple("light", PokiLightColors, PokiLightExtended),
        Triple("dark", PokiDarkColors, PokiDarkExtended),
    )

    /** A1: the selected look reads (4.5:1 words) and stands apart from the page and from an unselected chip (3:1). */
    @Test fun selectionLookReadsAndStandsOut() {
        for ((name, c, e) in themes) {
            val s = selectionLook(c)
            assertTrue("$name words ${contrastOver(s.content, s.fill)}", contrastOver(s.content, s.fill) >= 4.5)
            assertTrue("$name vs page", contrastOver(s.fill, c.background) >= 3.0)
            assertTrue("$name vs unselected chip", contrastOver(s.fill, e.raisedFill) >= 3.0)
            assertEquals(s.content, s.notch)
            assertTrue("$name selection is not gold", s.fill != c.primaryContainer)
        }
    }

    /** A1 by day: the ink fill with cream words. */
    @Test fun daySelectionIsInkWithCreamWords() {
        val s = selectionLook(PokiLightColors)
        assertEquals(Color(0xFF2A1F35), s.fill)
        assertEquals(Color(0xFFFBF6EA), s.content)
    }

    /** A2: unselected tab words, the ink at 70%, keep 4.5:1 on the page and stay dimmer than the selected ink. */
    @Test fun unselectedTabInkKeepsBodyContrast() {
        for ((name, c, _) in themes) {
            val dim = unselectedInk(c.onSurface, c.background)
            val r = contrastOver(dim, c.background)
            assertTrue("$name $r", r >= 4.5)
            assertTrue(name, r < contrastOver(c.onSurface, c.background))
        }
    }

    @Test fun bestContrastPicksTheReadableOne() {
        assertEquals(Color.Black, bestContrast(Color.White, Color(0xFFEEEEEE), Color.Black))
        assertEquals(Color.White, bestContrast(Color.Black, Color.White, Color(0xFF111111)))
    }

    /** A1: the notch is a stepped triangle of 3 + 2 + 1 cells, tucked into the corner (column 0 is the end edge). */
    @Test fun notchIsASteppedTriangle() {
        val cells = notchCells()
        assertEquals(NOTCH_ROWS.sum(), cells.size)
        assertEquals(listOf(3, 2, 1), NOTCH_ROWS)
        assertTrue((0 to 0) in cells && (2 to 0) in cells && (0 to 2) in cells)
        assertFalse((1 to 2) in cells)
    }

    /** A7: off is hollow (no fill anywhere), on is the teal track with a solid knob and a check. */
    @Test fun switchOffIsHollowAndOnIsFilled() {
        for ((name, c, e) in themes) {
            val off = switchLook(false, c.outline, e.value, Color(0xFFFFFDF7), c.background)
            assertNull(name, off.trackFill); assertNull(name, off.knobFill); assertNull(name, off.check)
            val on = switchLook(true, c.outline, e.value, Color(0xFFFFFDF7), c.background)
            assertEquals(e.value, on.trackFill)
            assertNotNull(on.knobFill); assertNotNull(on.check)
        }
    }

    /** A7: 3:1 non-text contrast for every state cue: the off outline and the on track on the page, the on knob on the track. */
    @Test fun switchStatesMeetNonTextContrast() {
        for ((name, c, e) in themes) {
            val cream = if (name == "light") e.cardFill else c.onSurface
            assertTrue("$name off outline", contrastOver(c.outline, c.background) >= 3.0)
            val on = switchLook(true, c.outline, e.value, cream, c.background)
            assertTrue("$name on track", contrastOver(on.trackFill!!, c.background) >= 3.0)
            assertTrue("$name knob ${contrastOver(on.knobFill!!, on.trackFill!!)}", contrastOver(on.knobFill!!, on.trackFill!!) >= 3.0)
            assertTrue("$name check", contrastOver(on.check!!, on.knobFill!!) >= 3.0)
        }
        // By day the knob is the cream.
        assertEquals(PokiLightExtended.cardFill, switchLook(true, PokiLightColors.outline, PokiLightExtended.value, PokiLightExtended.cardFill, PokiLightColors.background).knobFill)
    }

    @Test fun switchCheckIsAPixelTick() {
        assertEquals(4, SWITCH_CHECK.size)
        assertTrue(SWITCH_CHECK.all { it.length == 5 })
        assertEquals('#', SWITCH_CHECK[0][4]) // the long stroke ends top right
        assertEquals('#', SWITCH_CHECK[3][1]) // the strokes meet at the bottom
    }

    /** A7: a bare icon button's cross is the ink close glyph (tintable); every other icon is left alone. */
    @Test fun dismissCrossIsTheInkCloseGlyph() {
        assertSame(PixelIcons.close, closeGlyph(PixelIcons.cross))
        assertSame(PixelIcons.check, closeGlyph(PixelIcons.check))
        assertFalse(PixelIcons.isColoured(PixelIcons.close))
        assertTrue(PixelIcons.isColoured(PixelIcons.cross)) // the red cross stays for wrong answers and KO marks
    }

    /** A3: every type's tip is its name as the chips write it. */
    @Test fun typeTipLabels() {
        assertEquals("Fire", typeTipLabel("fire"))
        assertEquals("Electric", typeTipLabel("ELECTRIC"))
        assertEquals("Fairy", typeTipLabel(" fairy "))
        ALL_TYPES.forEach { assertEquals(it.lowercase().replaceFirstChar(Char::uppercase), typeTipLabel(it)) }
    }

    /** A3: the tip sits centred above its icon, drops below at the top of the window, and never leaves the window's sides. */
    @Test fun tipPlacement() {
        val window = IntSize(1080, 2400)
        val popup = IntSize(200, 60)
        assertEquals(IntOffset(450, 430), tipPosition(IntRect(500, 500, 600, 560), window, popup, 10))
        assertEquals(IntOffset(450, 80), tipPosition(IntRect(500, 10, 600, 70), window, popup, 10)) // no room above
        assertEquals(0, tipPosition(IntRect(0, 500, 40, 540), window, popup, 10).x) // left edge
        assertEquals(880, tipPosition(IntRect(1050, 500, 1080, 540), window, popup, 10).x) // right edge
    }

    /** A7: the active nav word's pixel bold is one font pixel (an em is 11), at least 1px. */
    @Test fun navBoldIsOneFontPixel() {
        assertEquals(3f, navBoldOffsetPx(34f), 0f) // 13sp at 2.625x
        assertEquals(1f, navBoldOffsetPx(5f), 0f)
    }

    /** A9: a slot is failed after a network error, or when both the pixel sprite and the HOME render failed. */
    @Test fun spriteFailedStates() {
        assertTrue(spriteFailed(passing = true, gen5Failed = false, homeFailed = false))
        assertTrue(spriteFailed(passing = false, gen5Failed = true, homeFailed = true))
        assertFalse(spriteFailed(passing = false, gen5Failed = true, homeFailed = false))
        assertFalse(spriteFailed(passing = false, gen5Failed = false, homeFailed = true))
    }

    @Test fun retryGlyphStaysSmall() {
        assertEquals(12.dp, retryGlyphSize(40.dp))
        assertEquals(14.dp, retryGlyphSize(56.dp))
        assertEquals(20.dp, retryGlyphSize(144.dp))
    }
}
