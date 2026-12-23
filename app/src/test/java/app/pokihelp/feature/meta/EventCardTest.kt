package app.pokihelp.feature.meta

import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q98: the event card's six sprites shrink, then wrap, before they overflow a 360dp phone. */
class EventCardTest {
    @Test fun eventSpritesShrinkThenWrap() {
        assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(355f, 1f)))  // 411dp: card inner 355
        assertEquals(TourSprites(28, 3, false), tourSprites(tourSpriteRoom(304f, 1f)))  // 360dp: inner 304
        assertEquals(TourSprites(28, 3, true), tourSprites(tourSpriteRoom(304f, 1.3f)))
    }

    @Test fun sixSpritesFillTheirRoomExactly() {
        assertEquals(229f, 6 * 34f + 5 * 5f, 0f); assertTrue(tourSprites(228f).size == 28)
        assertEquals(183f, 6 * 28f + 5 * 3f, 0f); assertTrue(tourSprites(182f).wrap)
    }

    private val roboto = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/Roboto-Medium.ttf"))
    private val frc = FontRenderContext(null, true, true)
    private fun px(text: String, scale: Float) = (roboto.deriveFont(14f * scale).getStringBounds(text, frc).width * 2.75).toInt() // dp to px at xxhdpi

    @Test fun buttonLabelIsLongWhenItFitsShortWhenItDoesNot() {
        // 360dp phone: card inner 304 less the gap, halved, less 28 side padding = 120dp per button
        val room = (120 * 2.75).toInt()
        assertEquals("Show all 8", eventButtonLabel("Show all 8", "All 8", room) { px(it, 1.3f) })
        assertEquals("All 8", eventButtonLabel("Show all 8", "All 8", room) { px(it, 2f) })
        assertEquals("All 8", eventButtonLabel("Show all 8", "All 8", 10) { px(it, 1.3f) })
    }
}
