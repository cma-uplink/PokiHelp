package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab top bar through [TopBarGeometry] and [fitPillText], with text measured in the app's own fonts. */
class TopBarFitTest {
    private val tabs = listOf("Home", "Dex", "Calc", "Teams", "Meta")
    private fun chrome(scale: Float) = minOf(scale, ChromeMaxFontScale) // chrome text follows the font scale up to 1.15
    private fun title(t: String, scale: Float) = AppFonts.inter(t, 19f, chrome(scale))
    private fun label(t: String, scale: Float) = AppFonts.departure(t, 13f, chrome(scale))
    private fun pad(width: Int) = if (width < 360) 10f else 16f
    // Home has no search; only Dex and Calc have a "?" in the top bar.
    private fun search(t: String) = t != "Home"
    private fun help(t: String) = t == "Dex" || t == "Calc"
    private fun pill(width: Int, scale: Float, t: String = "Calc") = fitPillText(BattleFormat.DOUBLES, "M-D") { text ->
        TopBarGeometry.width(pad(width), title(t, scale), label(text, scale), search = search(t), help = help(t)) + TopBarGeometry.SPARE <= width
    }

    @Test fun pillAndSpeechNameBoth() {
        assertEquals("Doubles · M-D", fitPillText(BattleFormat.DOUBLES, "M-D") { true })
        assertEquals("Singles", fitPillText(BattleFormat.SINGLES, null) { false })
        assertEquals("Battle format and regulation: Doubles, M-D", battleSetupSpoken(BattleFormat.DOUBLES, "M-D"))
        assertEquals("Battle format and regulation: Singles", battleSetupSpoken(BattleFormat.SINGLES, null))
    }

    @Test fun thePillShortensWhenTheFullTextDoesNotFit() {
        assertEquals("Doubles", fitPillText(BattleFormat.DOUBLES, "M-D") { "·" !in it })
    }

    /** Whatever text the pill picks, every tab's bar (title, "?", search, pill, Settings) fits with 4dp to spare. */
    @Test fun noTabOverflowsAtAnyWidthOrFontScale() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) for (width in 320..700) for (t in tabs) {
            val text = pill(width, scale, t)
            // The title may step down to 16sp when room is short, so the bar is checked with that width.
            val full = TopBarGeometry.width(pad(width), AppFonts.inter(t, 16f, chrome(scale)), label(text, scale), search = search(t), help = help(t))
            val used = if (full + TopBarGeometry.SPARE <= width) full
                else TopBarGeometry.width(pad(width), AppFonts.inter(t, 16f, chrome(scale)), label(text, scale), search = search(t), help = help(t), chevron = false)
            assertTrue("$t at $width/$scale uses $used with \"$text\"", used + TopBarGeometry.SPARE <= width)
        }
    }

    @Test fun aRegularPhoneKeepsTheRegulation() {
        assertEquals("Doubles · M-D", pill(411, 1f))
    }

    @Test fun geometryPieces() {
        assertEquals(48f, TopBarGeometry.pill(10f))
        assertEquals(4f + 50 + 4 + 16 + 4, TopBarGeometry.pill(50f))
        assertEquals(4f + 48 + 2 + 4, TopBarGeometry.end(16f)) // gap, target, spacer 16 - 10 - 4, M3's 4
        assertEquals(4f + 48 + 0 + 4, TopBarGeometry.end(10f))
    }
}
