package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab top bar, measured with the app's own fonts. Chrome text follows the font scale up to [ChromeMaxFontScale]. */
class TopBarFitTest {
    private val tabs = listOf("Home", "Dex", "Calc", "Teams", "Meta")
    private fun title(t: String, scale: Float) = AppFonts.inter(t, 19f, minOf(scale, ChromeMaxFontScale))
    private fun label(t: String, scale: Float) = AppFonts.departure(t, 13f, minOf(scale, ChromeMaxFontScale))

    @Test fun setupLabelNamesBoth() {
        assertEquals("2v2 · M-D", battleSetupLabel(BattleFormat.DOUBLES, "M-D"))
        assertEquals("1v1", battleSetupLabel(BattleFormat.SINGLES, null))
    }

    /** Title, the battle control and Settings, with 8dp to spare, so the title is never cut or dropped. */
    @Test fun theNarrowBarAlwaysHasRoomForTheWholeTitle() {
        for ((width, scale) in listOf(320 to 1.3f, 320 to 2f, 360 to 1f, 360 to 1.3f)) for (t in tabs) {
            val pad = if (width < 360) 10f else 16f
            val control = label(battleSetupLabel(BattleFormat.DOUBLES, "M-D"), scale) + 2 * 8 + 6 + 16
            val used = pad + title(t, scale) + 16 + control + 4 + 48 + pad - 6
            assertTrue("$t at $width/$scale uses $used", used + 8 <= width)
        }
    }

    @Test fun everythingShowsOnARegularPhoneOnly() {
        fun all(width: Float, t: String, scale: Float): Boolean {
            val search = if (t == "Home") 0f else 52f
            return topBarShowsAll(width, 16 + title(t, scale) + 16, search + 116 + 4 + maxOf(48f, label("M-D", scale) + 20) + 4 + 48 + 10)
        }
        for (t in tabs) assertTrue(t, all(411f, t, 1f))
        for (t in tabs - "Home") { assertFalse(t, all(320f, t, 1.3f)); assertFalse(t, all(360f, t, 1f) && t == "Teams") }
    }
}
