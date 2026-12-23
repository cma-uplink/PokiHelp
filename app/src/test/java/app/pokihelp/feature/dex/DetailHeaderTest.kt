package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailHeaderTest {
    // Widths in dp from html 12/107: room 163 dp at 411 (403 - 5 x 48 for back and four actions), 112 dp at 360.
    @Test fun heroTitleStepsDownBeforeItClips() {
        assertEquals(HeroTitleFit(TitleStyle.TITLE, true, false), heroTitleFit(163f, 72f, 58f, 44f))
        assertEquals(HeroTitleFit(TitleStyle.CARD_TITLE, false, false), heroTitleFit(163f, 150f, 121f, 44f))
        assertEquals(HeroTitleFit(TitleStyle.TITLE, false, true), heroTitleFit(112f, 190f, 154f, 44f)) // 360 dp, Tatsugiri-Stretchy-Mega
    }

    @Test fun formsTakeTheirOwnRowWhenShinyDoesNotFit() {
        assertTrue(formsBesideShiny(379f, 2 * (52f + 8f) + 8f, 96f)) // Base / Mega at 411
        assertTrue(formsBesideShiny(379f, 3 * (60f + 8f) + 8f, 96f)) // Base / Mega X / Mega Y
        assertFalse(formsBesideShiny(328f, 4 * (64f + 8f) + 8f, 96f)) // Tatsugiri's four at 360
    }

    /** JVM tests cannot see layout: the legal line must stay a flow so a narrow column wraps whole items, never letters. */
    @Test fun theLegalLineFlowsInANarrowColumn() {
        val src = java.io.File("src/main/java/app/pokihelp/feature/dex/DetailHeader.kt").readText()
        val legal = src.substringAfter("private fun LegalLine(").substringBefore("@Composable")
        assertTrue(legal.contains("FlowRow("))
    }

    @Test fun headerCollapsesOnceTheHeroLeaves() {
        assertFalse(headerCollapsed(0, 0, heroHeightPx = 600, collapsedHeightPx = 200))
        assertFalse(headerCollapsed(0, 399, 600, 200))
        assertTrue(headerCollapsed(0, 400, 600, 200))
        assertTrue(headerCollapsed(3, 0, 600, 200))
    }
}
