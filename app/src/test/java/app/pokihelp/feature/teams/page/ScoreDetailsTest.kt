package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import org.junit.Assert.assertEquals
import org.junit.Test

/** The score details' rows (B13): what lost points first, most lost at the top; each leads to the tab where it can be put right. */
class ScoreDetailsTest {
    private fun part(p: Part, points: Double, max: Double, vararg reasons: Reason) = PartScore(p, points, max, reasons.toList())

    @Test fun mostLostComesFirst() {
        val s = TeamScore(
            80.0,
            listOf(
                part(Part.PROTECT, 3.0, 3.0), part(Part.SWITCH_INS, 1.0, 4.0), part(Part.THREATS, 20.0, 26.0, Reason("a", "Answers Garchomp", 1.0, Tone.GOOD), Reason("b", "No answer to Raichu", -2.0, Tone.BAD)),
                part(Part.MEGA, -3.0, 0.0), part(Part.POWER, 4.98, 5.0),
            ),
            null, 6,
        )
        val (lost, full) = partRows(s)
        assertEquals(listOf(Part.THREATS, Part.SWITCH_INS, Part.MEGA), lost.map { it.part.part })
        assertEquals(listOf(Part.PROTECT, Part.POWER), full.map { it.part.part })
        assertEquals("20/26", lost[0].points)
        assertEquals("No answer to Raichu", lost[0].reason)
        assertEquals(listOf(StatusTone.WARN, StatusTone.BAD, StatusTone.BAD), lost.map { it.tone })
        assertEquals(StatusTone.GOOD, full[0].tone)
        assertEquals(null, lost[2].share) // only takes points away: no bar
    }

    @Test fun aMegaPartWithoutAPenaltyIsNoRow() {
        val (lost, full) = partRows(TeamScore(80.0, listOf(part(Part.MEGA, 0.0, 0.0)), null, 6))
        assertEquals(0, lost.size + full.size)
    }

    @Test fun eachPartHasItsTab() {
        assertEquals(TeamTab.THREATS, tabOf(Part.THREATS))
        assertEquals(TeamTab.DEFENSE, tabOf(Part.TYPE_BALANCE))
        assertEquals(TeamTab.OFFENSE, tabOf(Part.COVERAGE))
        assertEquals(TeamTab.SPEED, tabOf(Part.SPEED_CONTROL))
        assertEquals(TeamTab.SUMMARY, tabOf(Part.PAIR_PLAY))
    }
}
