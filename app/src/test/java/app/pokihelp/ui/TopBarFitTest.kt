package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab top bar through [TopBarGeometry] and [pillFor], with text measured in the app's own fonts. */
class TopBarFitTest {
    private val tabs = listOf("Home", "Dex", "Calc", "Teams", "Meta") // Home first, as in the shell
    private fun chrome(scale: Float) = minOf(scale, ChromeMaxFontScale) // chrome text follows the font scale up to 1.15
    private fun title(t: String, scale: Float, sp: Float = 19f) = AppFonts.inter(t, sp, chrome(scale))
    private fun label(t: String, scale: Float) = AppFonts.departure(t, 13f, chrome(scale))
    private fun pad(width: Int) = if (width < 360) 10f else 16f
    // The same builder MainTopBar uses, so a change to its bar list shows here.
    private fun bars(scale: Float) = topBarSpecs(tabs) { title(it, scale) }
    private fun pill(width: Int, scale: Float) = pillFor(BattleFormat.DOUBLES, "M-D", pad(width), width.toFloat(), bars(scale)) { label(it, scale) }

    @Test fun pillAndSpeechNameBoth() {
        assertEquals("Doubles · M-D", fitPillText(BattleFormat.DOUBLES, "M-D") { true })
        assertEquals("Singles", fitPillText(BattleFormat.SINGLES, null) { false })
        assertEquals("Battle format and regulation: Doubles, M-D", battleSetupSpoken(BattleFormat.DOUBLES, "M-D"))
        assertEquals("Battle format and regulation: Singles", battleSetupSpoken(BattleFormat.SINGLES, null))
    }

    @Test fun thePillShortensWhenTheFullTextDoesNotFit() {
        assertEquals("Doubles", fitPillText(BattleFormat.DOUBLES, "M-D") { "·" !in it })
    }

    @Test fun noBarHasMoreThanTwoActionsAndTheGearIsOnlyOnHome() {
        for (help in listOf(true, false)) {
            assertEquals(listOf("settings"), barActions(home = true, help = help))
            for (a in listOf(barActions(home = false, help = help))) {
                assertTrue(a.size <= 2)
                assertFalse("settings" in a)
            }
        }
        assertEquals(listOf("help", "search"), barActions(home = false))
        assertEquals(tabs.drop(1).map { 2 }, bars(1f).drop(1).map { it.actions })
        assertEquals(1, bars(1f)[0].actions)
    }

    /** One answer for every tab, and whatever it is, every tab's bar fits with the spare left. */
    @Test fun noTabOverflowsAtAnyWidthOrFontScale() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) for (width in 320..700) {
            val (text, chevron) = pill(width, scale)
            for ((i, t) in tabs.withIndex()) {
                // The title may step down to 16sp when room is short, so the bar is checked with that width.
                val used = TopBarGeometry.width(pad(width), title(t, scale, 16f), label(text, scale), barActions(home = i == 0).size, chevron)
                assertTrue("$t at $width/$scale uses $used with \"$text\" chevron=$chevron", used + TopBarGeometry.SPARE <= width)
            }
        }
    }

    /** Each tab's own bar asks for the pill with the same tab list, so all five get one answer, at 320dp and at every font scale. */
    @Test fun everyTabGetsTheSamePillAt320dp() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) {
            val answers = tabs.map { _ -> pill(320, scale) }.toSet()
            assertEquals("$scale", 1, answers.size)
            assertTrue(answers.single().first.startsWith("Doubles"))
        }
    }

    /** Two-action tabs are measured with two actions, Home with one: what the bar draws is what the width model counts. */
    @Test fun theBarListCountsWhatEachTabDraws() {
        val specs = bars(1f)
        assertEquals(listOf(1, 2, 2, 2, 2), specs.map { it.actions })
        for ((i, spec) in specs.withIndex()) assertEquals(barActions(home = i == 0).size, spec.actions)
    }

    @Test fun aRegularPhoneKeepsTheRegulationAndChevron() {
        assertEquals("Doubles · M-D" to true, pill(411, 1f))
    }

    @Test fun geometryPieces() {
        assertEquals(48f, TopBarGeometry.pill(10f))
        assertEquals(4f + 50 + 4 + 16 + 4, TopBarGeometry.pill(50f))
        assertEquals(4f + 50 + 4, TopBarGeometry.pill(50f, chevron = false))
        assertEquals(6f, TopBarGeometry.spacer(16f)) // 16 - the search tile's 6 - M3's 4
        assertEquals(0f, TopBarGeometry.spacer(10f, TopBarGeometry.GLYPH_INSET))
    }
}
