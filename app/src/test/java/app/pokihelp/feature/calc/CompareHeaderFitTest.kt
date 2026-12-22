package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.nameWords
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Compare header's defender name, measured with the phone's body font (Roboto): no word of any name in the data is split or shrunk. */
class CompareHeaderFitTest {
    private val inter = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/Roboto-Regular.ttf"))
    private val frc = FontRenderContext(null, true, true)
    private fun dp(text: String, sp: Float, scale: Float) = inter.deriveFont(sp * scale).getStringBounds(text, frc).width.toFloat()

    /** Card content width: the screen less its side padding and the card's (narrow windows: 10 + 8 each side, else 16 + 10). */
    private fun card(screen: Int) = screen - if (screen < 360) 36f else 52f
    private fun beside(name: String, screen: Int, scale: Float) =
        headerFitsBeside(dp("Compare", 15f, scale) + dp("· vs", 14f, scale) + dp(name, 14f, scale), card(screen))

    @Test fun onItsOwnLineEveryNameKeepsWholeWords() {
        val names = RealData.data.species.map { it.name }
        assertTrue("Tatsugiri-Stretchy-Mega" in names) // the longest
        val room = card(320) - dp("vs", 14f, 1.3f) - HEADER_SPRITE_DP - 8 // two 4dp gaps
        for (name in names) for (word in nameWords(name)) {
            val w = dp(word, 14f, 1.3f)
            assertTrue("$word is ${w}dp of ${room}dp", w <= room)
            assertEquals(1f, wordScale(w.toInt() + 1, room.toInt()))
        }
    }

    @Test fun theNameDropsBelowOnlyWhenItDoesNotFitBeside() {
        assertFalse(beside("Incineroar", 320, 1.3f)) // the phone check: "Inciner" / "oar"
        assertTrue(beside("Incineroar", 411, 1f))
        assertFalse(beside("Tatsugiri-Stretchy-Mega", 411, 1f))
    }

    @Test fun smallScreensGetTheShortColumnsAndStackedLabels() {
        assertEquals(CompareLayout(full = false, threeColumns = false), compareLayout(card(320), 1.3f))
        assertEquals(CompareLayout(full = true, threeColumns = false), compareLayout(card(360), 1f))
        assertEquals(CompareLayout(full = true, threeColumns = true), compareLayout(card(411), 1f))
    }

    /** In both table layouts every ability, item and move keeps its words whole at full size, on common widths. */
    @Test fun tableWordsKeepTheirSize() {
        val d = RealData.data
        val words = (d.abilities.filter { it.champions }.map { it.name } + d.items.map { it.name } + d.moves.map { it.name }).flatMap(::nameWords).distinct()
        for ((screen, scale) in listOf(360 to 1f, 382 to 1f, 391 to 1f, 411 to 1f)) {
            val card = card(screen)
            val cell = if (compareLayout(card, scale).threeColumns) (card - 24) / 2.8f else (card - 12) / 2
            for (w in words) assertTrue("$w at $screen: ${dp(w, 14f, scale)} of $cell", dp(w, 14f, scale) <= cell)
        }
    }
}
