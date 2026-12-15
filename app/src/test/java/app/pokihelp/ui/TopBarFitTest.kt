package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab top bar through [TopBarGeometry] and [topBarFolds], with text measured in the app's own fonts. */
class TopBarFitTest {
    private val tabs = listOf("Home", "Dex", "Calc", "Teams", "Meta")
    private fun chrome(scale: Float) = minOf(scale, ChromeMaxFontScale) // chrome text follows the font scale up to 1.15
    private fun title(t: String, scale: Float) = AppFonts.inter(t, 19f, chrome(scale))
    private fun label(t: String, scale: Float) = AppFonts.departure(t, 13f, chrome(scale))
    private fun pad(width: Int) = if (width < 360) 10f else 16f
    private fun folds(width: Int, scale: Float) = topBarFolds(width.toFloat(), pad(width), tabs.maxOf { title(it, scale) }, label("M-D", scale))

    @Test fun setupLabelAndSpeechNameBoth() {
        assertEquals("2v2 · M-D", battleSetupLabel(BattleFormat.DOUBLES, "M-D"))
        assertEquals("1v1", battleSetupLabel(BattleFormat.SINGLES, null))
        assertEquals("Battle format and regulation: Doubles, M-D", battleSetupSpoken(BattleFormat.DOUBLES, "M-D"))
        assertEquals("Battle format and regulation: Singles", battleSetupSpoken(BattleFormat.SINGLES, null))
    }

    /** Title, the folded control and Settings, with 8dp to spare, so no title is cut or dropped. */
    @Test fun theFoldedBarAlwaysHasRoomForTheWholeTitle() {
        val setup = battleSetupLabel(BattleFormat.DOUBLES, "M-D")
        for ((width, scale) in listOf(320 to 1.3f, 320 to 2f, 360 to 1f, 360 to 1.3f)) for (t in tabs) {
            val used = TopBarGeometry.narrow(pad(width), title(t, scale), label(setup, scale))
            assertTrue("$t at $width/$scale uses $used", used + 8 <= width)
        }
    }

    @Test fun aRegularPhoneShowsEverythingAndSmallPhonesFold() {
        assertFalse(folds(411, 1f))
        assertTrue(folds(320, 1f))
        assertTrue(folds(320, 1.3f))
    }

    /** One answer per width: whenever the bar does not fold, every tab's own full bar (Home without search) fits. */
    @Test fun noTabOverflowsWhenTheBarDoesNotFold() {
        for (scale in listOf(1f, 1.15f, 1.3f)) for (width in 300..700) if (!folds(width, scale)) for (t in tabs) {
            val full = TopBarGeometry.full(pad(width), title(t, scale), label("M-D", scale), search = t != "Home")
            assertTrue("$t at $width/$scale needs $full", full <= width)
        }
    }

    @Test fun geometryPieces() {
        assertEquals(48f, TopBarGeometry.chip(10f))
        assertEquals(70f, TopBarGeometry.chip(50f))
        assertEquals(48f + 4 + 6 + 4, TopBarGeometry.end(16f)) // gap, target, spacer 16 - 6 - 4, M3's 4
        assertEquals(4f + 48 + 0 + 4, TopBarGeometry.end(10f))
    }
}
