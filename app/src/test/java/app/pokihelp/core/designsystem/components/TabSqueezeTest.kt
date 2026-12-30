package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.feature.teams.page.teamTabLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tab rows never scroll: every tab is on the row, and only large text puts the last ones behind "+N". */
class TabSqueezeTest {
    private fun plan(width: Float, words: List<Float>, selected: Int = 0) = tabPlan(width, words, selected, minPx = 48f, gapPx = 8f, edgePx = 8f, morePx = 36f)

    @Test fun fourTabsShareTheRowEqually() = assertEquals(TabPlan(listOf(0, 1, 2, 3), equal = true, hidden = 0), plan(360f, listOf(35f, 40f, 62f, 42f)))
    @Test fun aWordWiderThanItsShareGetsItsOwnWidth() = assertEquals(TabPlan(listOf(0, 1, 2, 3), equal = false, hidden = 0), plan(320f, listOf(35f, 40f, 90f, 42f)))
    @Test fun sixTabsTakeTheirWordsWidth() = assertEquals(TabPlan((0..5).toList(), equal = false, hidden = 0), plan(360f, listOf(58f, 50f, 50f, 45f, 41f, 50f)))

    @Test fun theOnesThatDoNotFitWaitBehindMore() = assertEquals(TabPlan(listOf(0, 1, 2, 3), equal = false, hidden = 2), plan(400f, listOf(74f, 66f, 65f, 60f, 54f, 67f)))
    @Test fun theChosenTabIsAlwaysShown() {
        val p = plan(400f, listOf(74f, 66f, 65f, 60f, 54f, 67f), selected = 5)
        assertEquals(listOf(0, 1, 2, 5), p.shown); assertEquals(2, p.hidden)
    }

    /** The team page's own six words, in the app's font: all on the row from 360 dp up at normal text size. */
    @Test fun theTeamPagesSixTabsAllShowAtNormalText() {
        val words = teamTabLabels().map { AppFonts.roboto(it, LabelSp, 1f) }
        for (width in 360..420) assertEquals("$width $words", 0, plan(width.toFloat(), words).hidden)
    }

    /** The Dex's five: all on the row from 360 dp up at normal text size. */
    @Test fun theDexTabsAllShowAtNormalText() {
        val words = app.pokihelp.feature.dex.DexTab.entries.map { AppFonts.roboto(it.label, LabelSp, 1f) }
        for (width in 360..420) assertEquals("$width $words", 0, plan(width.toFloat(), words).hidden)
    }

    @Test fun fourTabsAllShowOnASmallPhone() {
        for (tabs in listOf(listOf("Pokémon", "Moves", "Abilities", "Items"), listOf("Usage", "Movers", "Teams", "Watchlist"))) {
            val p = plan(320f, tabs.map { AppFonts.roboto(it, LabelSp, ChromeMaxFontScale) })
            assertTrue("$tabs $p", p.hidden == 0) // tabs are the body face (A2)
        }
    }
}
