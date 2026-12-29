package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import app.pokihelp.core.designsystem.LargeTextFrom
import app.pokihelp.core.designsystem.TitleSp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab top bar through [TopBarGeometry] and [pillFor], with text measured in the app's own fonts. */
class TopBarFitTest {
    private val tabs = listOf("Home", "Dex", "Calc", "Teams", "Meta") // Home first, as in the shell
    private fun chrome(scale: Float) = minOf(scale, ChromeMaxFontScale) // chrome text follows the font scale up to 1.3
    private fun title(t: String, scale: Float, sp: Float = TitleSp) = AppFonts.roboto(t, sp, chrome(scale))
    private fun label(t: String, scale: Float) = AppFonts.label(t, chrome(scale))
    private fun pad(width: Int) = if (width < 360) 10f else 16f
    // The same builder MainTopBar uses, so a change to its bar list shows here.
    private fun bars(scale: Float) = topBarSpecs(tabs) { title(it, scale) }
    private fun pill(width: Int, scale: Float) = pillFor(BattleFormat.DOUBLES, "M-D", pad(width), width.toFloat(), bars(scale), scale > LargeTextFrom) { label(it, scale) }

    @Test fun pillAndSpeechNameBoth() {
        assertEquals("Doubles · M-D", fitPillText(BattleFormat.DOUBLES, "M-D") { true })
        assertEquals("Singles", fitPillText(BattleFormat.SINGLES, null) { false })
        assertEquals("Battle format and regulation: Doubles, M-D", battleSetupSpoken(BattleFormat.DOUBLES, "M-D"))
        assertEquals("Battle format and regulation: Singles", battleSetupSpoken(BattleFormat.SINGLES, null))
    }

    @Test fun thePillShortensWhenTheFullTextDoesNotFit() {
        assertEquals("Doubles", fitPillText(BattleFormat.DOUBLES, "M-D") { "·" !in it })
    }

    @Test fun noBarHasMoreThanTwoActionsPlusMoreAndSettingsIsOnlyOnHome() {
        assertEquals(listOf("search", "whatsNew", "settings"), barActions(BarTab.Home))
        assertEquals(listOf("search", "more"), barActions(BarTab.Teams))
        assertEquals(listOf("help", "search"), barActions(BarTab.Calc))
        assertEquals(listOf("help"), barActions(BarTab.Dex)) // A3: the Dex has its own search field
        for (t in BarTab.entries) for (help in listOf(true, false)) {
            val a = barActions(t, help)
            // Home's third is the what's-new bell; every other bar keeps two besides More.
            assertTrue(a.filter { it != "more" && it != "whatsNew" }.size <= 2)
            assertEquals(t == BarTab.Home, "settings" in a)
            assertEquals(t == BarTab.Home, "whatsNew" in a)
            assertFalse("whatsNew" in barActions(t, help, pushed = true)) // a pushed copy has the back arrow instead
        }
    }

    /** One answer for every tab, and whatever it is, every tab's bar fits with the spare left. */
    @Test fun noTabOverflowsAtAnyWidthOrFontScale() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) for (width in 320..700) {
            val (text, chevron) = pill(width, scale)
            for ((i, t) in tabs.withIndex()) {
                // The title may step down to 16sp when room is short, so the bar is checked with that width.
                val used = TopBarGeometry.width(pad(width), title(t, scale, 16f), label(text, scale), barActions(BarTab.entries[i]).size, chevron, scale > LargeTextFrom)
                assertTrue("$t at $width/$scale uses $used with \"$text\" chevron=$chevron", used + TopBarGeometry.spare(scale > LargeTextFrom) <= width)
            }
        }
    }

    /** Home is measured with three actions (search, the bell, Settings), every other tab with two: what the bar draws is what the width model counts. */
    @Test fun theBarListCountsWhatEachTabDraws() {
        assertEquals(listOf(3, 1, 2, 2, 2), bars(1f).map { it.actions })
        for ((i, spec) in bars(1f).withIndex()) assertEquals(barActions(BarTab.entries[i]).size, spec.actions)
    }

    /** A tab pushed on top by a handoff (Open in calc...) draws a back arrow: one more 48dp target, counted for that tab only. */
    @Test fun aPushedTabCountsItsBackArrowAndStillFits() {
        for (back in BarTab.entries) {
            val specs = topBarSpecs(tabs, back) { title(it, 1f) }
            for ((i, spec) in specs.withIndex()) assertEquals(barActions(BarTab.entries[i], pushed = i == back.ordinal).size + (if (i == back.ordinal) 1 else 0), spec.actions)
        }
        for (back in BarTab.entries) for (scale in listOf(1f, 1.15f, 1.3f, 2f)) for (width in 320..700) {
            val (text, chevron) = pillFor(BattleFormat.DOUBLES, "M-D", pad(width), width.toFloat(), topBarSpecs(tabs, back) { title(it, scale) }, scale > LargeTextFrom) { label(it, scale) }
            val t = tabs[back.ordinal]
            val used = TopBarGeometry.width(pad(width), title(t, scale, 16f), label(text, scale), barActions(back, pushed = true).size + 1, chevron, scale > LargeTextFrom)
            assertTrue("pushed $t at $width/$scale uses $used with \"$text\" chevron=$chevron", used + TopBarGeometry.spare(scale > LargeTextFrom) <= width)
        }
    }

    @Test fun aRegularPhoneKeepsTheRegulationAndChevron() {
        assertEquals("Doubles · M-D" to true, pill(411, 1f))
    }

    /** The header's More (Teams only): a 48dp action counted in the width model, read aloud as the screen says. */
    @Test fun moreInTheTopBarIsTeamsOnlyAndCounted() {
        for (t in BarTab.entries) assertEquals(t == BarTab.Teams, "more" in barActions(t))
        assertEquals("more", barActions(BarTab.Teams).last()) // the last action keeps its place
        assertEquals(2, bars(1f)[BarTab.Teams.ordinal].actions) // search + More: counted like any two actions
        val bar = app.pokihelp.core.designsystem.components.TopBarMore()
        assertEquals(null, bar.current)
        var opened = 0
        val action = app.pokihelp.core.designsystem.components.MoreAction("More: Sort") { opened++ }
        bar.current = action
        bar.current!!.onOpen()
        assertEquals(1, opened)
        assertEquals("More: Sort", bar.current!!.spoken)
    }

    @Test fun geometryPieces() {
        assertEquals(48f, TopBarGeometry.pill(10f))
        assertEquals(10f + 50 + 6 + 10 + 10, TopBarGeometry.pill(50f))
        assertEquals(10f + 50 + 10, TopBarGeometry.pill(50f, chevron = false))
        assertEquals(5f + 50 + 6 + 10 + 5, TopBarGeometry.pill(50f, large = true)) // 5dp of padding with large text
        assertEquals(0f, TopBarGeometry.spacer(16f)) // 16 - 12 - M3's 4
    }
}
