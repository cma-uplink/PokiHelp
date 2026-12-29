package app.pokihelp.feature.teams.brainui

import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.ui.Routes
import app.pokihelp.ui.opensBeside
import app.pokihelp.ui.fillsWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words and small rules of Best 6 and Build around; the boards draw the pages themselves. */
class BestSixLayoutTest {
    private val data = RealData.data
    private fun setup(must: List<String> = emptyList(), out: List<String> = emptyList()) = BestSixSetupState(must, out, true, false, null, 20, null)

    /** "Not owned" only on a team that mixes owned and not owned picks: with none owned the info line says so once. */
    @Test fun notOwnedShowsOnlyOnAMixedTeam() {
        assertEquals(listOf(false, true, true, false), listOf(0, 1, 5, 6).map(::notOwnedTagShown))
        assertEquals("Checked 1,200 teams · none owned", bestSixInfoLine(1200, 6))
    }

    @Test fun theTitleFollowsTheAnchor() {
        assertEquals("Build around", bestSixTitle("garchomp"))
        assertEquals("Best 6", bestSixTitle(null))
    }

    @Test fun needsFoldIntoOneLine() {
        assertEquals("Trick Room, Fake Out, Covers Ice and Fairy", needsLine(listOf("Trick Room", "Fake Out", "Covers Ice", "Covers Fairy")))
        assertEquals("Tailwind, Covers Ground", needsLine(listOf("Tailwind", "Covers Ground")))
        assertEquals("Covers Ice, Fairy and Dragon", needsLine(listOf("Covers Ice", "Covers Fairy", "Covers Dragon")))
        assertEquals("Intimidate", needsLine(listOf("Intimidate")))
    }

    @Test fun buildAroundRoute() {
        assertEquals("bestsix", Routes.bestSix())
        assertEquals("bestsix?around=garchomp", Routes.bestSix("garchomp"))
        assertEquals("bestsix?around={around}", Routes.BEST_SIX)
        assertTrue("two columns of its own on a tablet", fillsWindow(Routes.BEST_SIX, WidthClass.Expanded, 800.dp))
        assertFalse(opensBeside(Routes.BEST_SIX))
        assertFalse(fillsWindow(Routes.GUIDED, WidthClass.Expanded, 800.dp))
    }

    @Test fun controlPickersOfferNoMegaAndNeverTheAnchor() {
        val roster = choiceRoster(data, anchor = "charizardmegay")
        assertTrue(roster.none { it.isMega })
        assertTrue(roster.none { it.id == "charizard" })
        assertTrue(roster.any { it.id == "garchomp" })
    }

    @Test fun aRowOfChoicesKeepsThePlusAndCountsTheRest() {
        assertEquals(3 to false, shownChoices(3, 5, open = true))
        assertEquals(4 to false, shownChoices(4, 5, open = true)) // the fifth cell is the plus
        assertEquals("two cells go to +N and the plus", 3 to true, shownChoices(7, 5, open = true))
        assertEquals("a full row has no plus", 5 to false, shownChoices(5, 5, open = false))
        assertEquals(0 to true, shownChoices(2, 1, open = true))
    }

    @Test fun moreChoicesSaysWhatIsChosen() {
        assertNull(choicesWord(setup()))
        assertEquals("2 in, 1 out", choicesWord(setup(listOf("a", "b"), listOf("c"))))
        assertEquals("1 out", choicesWord(setup(out = listOf("c"))))
    }

    @Test fun theSearchNamesWhoIsInForSure() {
        assertEquals("Checking teams", checkingLine(emptyList()))
        assertEquals("Checking teams with Pelipper", checkingLine(listOf("Pelipper")))
        assertEquals("Checking teams with your 3 picks", checkingLine(listOf("a", "b", "c")))
        val anchor = TeamSlot("charizard", item = "charizarditey")
        assertEquals(listOf(anchor, TeamSlot("pelipper")), fixedSlots("charizardmegay", anchor, listOf("pelipper", "gonemon"), data))
        assertEquals("the team species until its set is known", listOf(TeamSlot("charizard")), fixedSlots("charizardmegay", null, emptyList(), data))
    }

    @Test fun damageRangesReadAsOneNumberWhenTheyAreOne() {
        assertEquals("26–31%", rangeText(26.4, 31.9))
        assertEquals("28%", rangeText(28.1, 28.7))
    }

    @Test fun aSwapSaysWhoIsInForWhom() {
        assertEquals("Sylveon is in for Politoed", swapText("Sylveon", "Politoed") { it })
        assertEquals("Sylveon is in", swapText("Sylveon", null) { it })
    }
}
