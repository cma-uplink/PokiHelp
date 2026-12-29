package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.dex.StatRow
import app.pokihelp.feature.teams.spOfTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The compact Stat Points card's pure parts: the count by the title, the "+SP" tag, the grid, the help and the hint marks. */
class StatPointsCompactLogicTest {
    @Test fun theCountIsShort() = assertEquals("54/66 SP", spOfTotal(Stats(32, 22, 0, 0, 0, 0), 66))

    /** A new set shows "Choose a nature" and starts with Autofill; one Stat Point or a nature that does something ends that. */
    @Test fun aNatureIsOpenUntilItOrTheSpreadSaysSomething() {
        assertTrue(natureOpen(TeamSlot("garchomp")))
        assertFalse(natureOpen(TeamSlot("garchomp", nature = Nature.JOLLY)))
        assertFalse(natureOpen(TeamSlot("garchomp", sp = Stats(1, 0, 0, 0, 0, 0))))
    }

    @Test fun theHelpHoldsTheKeyAndTheLevel50Note() {
        val help = statPointsHelp(32, 66)
        assertEquals("Stat Points", help.title)
        val all = help.lines.joinToString(" ")
        for (part in listOf("66 SP", "up to 32", "level 50", "green", "red", "−", "+", "type a number")) assertTrue(part, part in all)
        assertTrue(help.example.isNotBlank())
    }

    @Test fun theSurviveLineUsesTheStatusMarks() {
        assertEquals(app.pokihelp.core.designsystem.components.StatusTone.WARN, surviveTone(SurviveHint.Plan("Rillaboom", "Wood Hammer", "+4 HP", app.pokihelp.core.data.Stats.ZERO)))
        assertEquals(app.pokihelp.core.designsystem.components.StatusTone.BAD, surviveTone(SurviveHint.Impossible("Rillaboom", "Wood Hammer")))
    }
}
