package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.dex.StatRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The compact Stat Points card's pure parts: the count by the title, the "+SP" tag, the grid, the help and the hint marks. */
class StatPointsCompactLogicTest {
    @Test fun theCountIsShortAndSaysItAloudInFull() {
        assertEquals("54/66 SP", spCount(54, 66))
        assertEquals("54 of 66 Stat Points spent", spCountSpoken(54, 66))
    }

    @Test fun aStatShowsItsSpOnlyWhenItHasSome() {
        assertEquals("+32", spTag(32))
        assertEquals("", spTag(0))
    }

    @Test fun theGridPairsEachAttackWithItsSpecialTwinAndHoldsEveryStatOnce() {
        assertEquals(listOf(Stat.HP to Stat.SPA, Stat.ATK to Stat.SPD, Stat.DEF to Stat.SPE), STAT_GRID)
        assertEquals(Stat.entries.toSet(), STAT_GRID.flatMap { listOf(it.first, it.second) }.toSet())
    }

    @Test fun narrowTilesDropTheBaseFirst() {
        // 360 dp: 304 dp of card, two 146 dp tiles. Widths roughly as measured at 1x and 1.3x.
        assertTrue(statTileShowsBase(146.dp, 34.dp, 19.dp, 31.dp, 17.dp))
        assertFalse(statTileShowsBase(120.dp, 42.dp, 25.dp, 40.dp, 22.dp))
    }

    @Test fun aTileSaysItsStatPointsAfterItsNumbers() {
        val row = StatRow(Stat.SPE, 169, 122, 102, 154)
        assertEquals("Speed 169, base 102, raised from 122, nature raises it, 32 Stat Points", statTileSpoken(row, 32, active = true))
        assertEquals(statRowSpoken(row, false), statTileSpoken(row, 0, active = false))
    }

    @Test fun theHelpHoldsTheKeyAndTheLevel50Note() {
        val help = statPointsHelp(32, 66)
        assertEquals("Stat Points", help.title)
        val all = help.lines.joinToString(" ")
        for (part in listOf("66 SP", "up to 32", "level 50", "teal", "green", "amber", "red", "▲", "−", "type a number")) assertTrue(part, part in all)
        assertTrue(help.example.isNotBlank())
    }

    @Test fun theSurviveLineUsesTheStatusMarks() {
        assertEquals(app.pokihelp.core.designsystem.components.StatusTone.WARN, surviveTone(SurviveHint.Plan("Rillaboom", "Wood Hammer", 4, app.pokihelp.core.data.Stats.ZERO)))
        assertEquals(app.pokihelp.core.designsystem.components.StatusTone.BAD, surviveTone(SurviveHint.Impossible("Rillaboom", "Wood Hammer")))
    }
}
