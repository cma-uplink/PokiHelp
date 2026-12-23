package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.art.IconMeaning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SummaryLayoutTest {
    @Test fun eachCheckHasItsOwnIcon() = assertEquals(
        listOf(IconMeaning.Counters, IconMeaning.TypeChart, IconMeaning.Meta),
        listOf(TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS).map(::headlineIcon),
    )

    @Test fun summaryNamesWhatItCheckedAgainst() {
        assertEquals("Top 20", foesShort(Foes.Top(List(20) { "garchomp" })))
        assertEquals("Rain Balance", foesShort(Foes.Team("Rain Balance", emptyList())))
    }

    /** Q39 and Q40, plus set builder 3: Left to do stays, the grade leads, the 2+ Megas line sits right before Left to do, Score details is last. */
    @Test fun theSummaryKeepsEveryCardInTheDesignOrder() {
        val src = File("src/main/java/app/pokihelp/feature/teams/page/SummaryTab.kt").readText()
        val at = listOf("GradeCard(", "headlines(analysis)", "FoesSource(", "JobsCard(", "megaInfo(", "TodoCard(", "ScoreDetailsCard(").map { src.indexOf(it) }
        assertTrue(at.toString(), at.all { it >= 0 } && at == at.sorted())
    }
}
