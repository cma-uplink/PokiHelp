package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.feature.dex.displayName
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The usage row's columns at the phone sizes the app supports, with names measured in the app's own Inter. */
class UsageRowFitTest {
    private val inter = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/inter.ttf"))
    private val frc = FontRenderContext(null, true, true)

    /** AWT can only draw this variable font's regular weight; its SemiBold instance is at most 5.2% wider on any name, so 6% is added. */
    private fun dp(text: String, scale: Float) = inter.deriveFont(14f * scale).getStringBounds(text, frc).width.toFloat() * 1.06f

    /** What the name gets: the row less the rank, sprite, gaps and the value column. */
    private fun nameRoom(content: Float, scale: Float) = when (usageRowStyle(content, scale)) {
        UsageRowStyle.FULL -> content - 84 - (17 + 67.2f) * scale
        UsageRowStyle.COMPACT -> content - 84 - (17 + 33.6f) * scale
        UsageRowStyle.STACKED -> content - 56 - 17 * scale
    }

    @Test fun stylePerScreen() {
        assertEquals(UsageRowStyle.COMPACT, usageRowStyle(300f, 1.3f)) // 320dp phone, large font
        assertEquals(UsageRowStyle.COMPACT, usageRowStyle(284f, 1.3f)) // in a card
        assertEquals(UsageRowStyle.FULL, usageRowStyle(328f, 1f)) // 360dp phone
        assertEquals(UsageRowStyle.FULL, usageRowStyle(379f, 1f)) // 411dp phone
        assertEquals(UsageRowStyle.STACKED, usageRowStyle(300f, 2f))
        assertTrue(usageRowSpark(379f, 1f))
        assertFalse(usageRowSpark(328f, 1f))
        assertFalse(usageRowSpark(379f, 1.3f))
    }

    @Test fun noNameBreaksAWord() {
        val words = RealData.data.species.flatMap { nameWords(glueShortTail(displayName(it))) }.distinct()
        for ((content, scale) in listOf(300f to 1.3f, 284f to 1.3f, 300f to 1f, 328f to 1f, 308f to 1f, 379f to 1f, 379f to 1.3f, 300f to 1.5f, 379f to 2f)) {
            val room = nameRoom(content, scale)
            for (w in words) assertTrue("$w is ${dp(w, scale)}dp of ${room}dp at $content x$scale", dp(w, scale) <= room)
        }
    }

    @Test fun theSourceLineTakesTheLongestThatFits() {
        val shorts = listOf("Smogon · M-C · Nov 2026", "Smogon · Nov 2026")
        assertEquals(shorts[0], pickSource(shorts, listOf(230, 160), 256))
        assertEquals(shorts[1], pickSource(shorts, listOf(230, 160), 200))
        assertEquals(shorts[1], pickSource(shorts, listOf(230, 160), 100)) // ends in an ellipsis
    }

    @Test fun shortTrendKeepsTheDirection() {
        assertEquals("+5.8", trendShort(Mover.RISING, 0.058))
        assertEquals("\u22120.6", trendShort(Mover.FALLING, -0.006))
        assertEquals("New", trendShort(Mover.NEW, 0.02))
    }
}
