package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T1: the one word at the end of a team's name is its worst open point. */
class ListWarningTest {
    private fun score(vararg reasons: Reason, grade: Grade? = Grade.B) = TeamScore(70.0, listOf(PartScore(Part.THREATS, 10.0, 20.0, reasons.toList())), grade, 6)
    private fun open(id: String, points: Double) = Reason("threat:$id:0", "No answer to ${id.replaceFirstChar(Char::uppercase)}", points)
    private fun warning(s: TeamScore, type: String? = null) = teamWarning(s, { it }) { type }

    @Test fun threeOrMoreThreatsAreCounted() =
        assertEquals(ListWarning("3 threats", StatusTone.BAD), warning(score(open("a", -1.0), open("b", -1.0), open("c", -2.0)), "Rock"))

    @Test fun fewerNameTheOneThatCostsMost() =
        assertEquals(ListWarning("Sneasler", StatusTone.WARN), warning(score(open("heatran", -1.0), open("sneasler", -3.0)), "Rock"))

    @Test fun oneAnswerIsNoOpenPointSoTheTypeIsNamed() {
        val s = score(Reason("threat:heatran:1", "One answer to Heatran: Garchomp", -1.0))
        assertEquals(ListWarning("Rock", StatusTone.WARN), warning(s, "Rock"))
        assertNull(warning(s))
    }

    @Test fun aTeamWithoutAGradeHasNone() = assertNull(warning(score(open("sneasler", -3.0), grade = null), "Rock"))
}
