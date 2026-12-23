package app.pokihelp.feature.prep

import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.MAX_GOALS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OptimizerLayoutTest {
    private val optimizerSrc = File("src/main/java/app/pokihelp/feature/prep/OptimizerScreen.kt").readText()

    @Test fun theHeaderLineSaysNatureItemAndSource() = assertEquals("Adamant · Life Orb · From your calc", setHeaderLine("Adamant", "Life Orb", "From your calc"))

    @Test fun oneGoldActionAtATime() {
        assertEquals(OptimizerGold.ADD_GOAL, optimizerGold(0))
        assertEquals(OptimizerGold.FIND_SPREAD, optimizerGold(1))
        assertEquals(OptimizerGold.FIND_SPREAD, optimizerGold(MAX_GOALS))
    }

    @Test fun findSpreadSaysWhatIsMissing() {
        assertEquals("Add a goal first", findSpreadReason(0, running = false))
        assertNull(findSpreadReason(2, running = false)); assertNull(findSpreadReason(2, running = true))
    }

    @Test fun goalsCountUpToSix() { assertEquals("0 of 6", goalCountText(0)); assertEquals("6 of 6", goalCountText(6)) }

    @Test fun sixChipsShareARowUntilTheyDoNotFit() {
        assertEquals(6, leftoverColumns(355f, 52f)) // 411 dp card: 6 × 52 + 30 = 342
        assertEquals(3, leftoverColumns(304f, 52f)) // 360 dp card
    }

    @Test fun chosenStatsAreNumberedInOrder() {
        val order = listOf(Stat.HP, Stat.SPD, Stat.DEF)
        assertEquals(1, leftoverNumber(order, Stat.HP)); assertEquals(3, leftoverNumber(order, Stat.DEF)); assertNull(leftoverNumber(order, Stat.ATK))
    }

    @Test fun everythingTheOptimizerShowedIsStillPlaced() {
        for (piece in listOf("BestSourceLine(", "liveSetNote(", "goals: survive a hit, KO a Pokémon, or outspeed one.", "Remove a goal to add another.",
            "Leftover SP stay unspent.", "In this order: ", "HonestyNote(PREP_ERROR)", "No spread meets every Must goal.", "Use spread", "To calc",
            "Sent to the calc", "That team is gone", "holds a different Pokémon now", "Exact for these goals", "AddGoalSheet("))
            assertTrue("OptimizerScreen lost $piece", piece in optimizerSrc)
    }
}
