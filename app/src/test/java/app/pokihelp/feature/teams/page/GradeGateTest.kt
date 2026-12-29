package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.S_META_PROOF
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.fitPreview
import app.pokihelp.core.domain.brain.fitScoreLine
import app.pokihelp.core.domain.brain.gradeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * One grade everywhere: an 86-point team whose Top teams part is 0.80 (below [S_META_PROOF]) is A in the Summary and in every
 * engine that shows a grade. No screen derives a grade from the total alone, so none can show "S" while the Summary shows A.
 */
class GradeGateTest {
    private val real: TeamBrain = BrainFixtures.brain()
    private val team: List<TeamSlot> = BrainFixtures.sun
    private val proposed: List<TeamSlot> = team.mapIndexed { i, s -> if (i == 0) s.copy(nature = Nature.entries.first { it != s.nature }) else s }

    /** [total] points with the Top teams part at 8 of 10 (0.80); the rest in one other part. */
    private fun scoreOf(total: Double): TeamScore {
        val parts = listOf(
            PartScore(Part.META_TEAMS, 8.0, 10.0, emptyList()),
            PartScore(Part.entries.first { it != Part.META_TEAMS }, total - 8.0, 90.0, emptyList()),
        )
        return TeamScore(total, parts, gradeOf(total, 6, parts), 6)
    }

    /** The proposed team scores 86, the current one 80; both with Top teams 0.80. */
    private val brain: TeamBrain = object : TeamBrain by real {
        override fun score(slots: List<TeamSlot>): TeamScore = scoreOf(if (slots.firstOrNull()?.nature == proposed[0].nature) 86.0 else 80.0)
    }

    @Test fun theGateHoldsAnEightySixPointTeamAtA() {
        assertEquals(Grade.S, Grade.entries.first { 86.0 >= it.min }) // the bands alone would say S
        assertEquals(Grade.A, gradeOf(86.0, 6, 0.80))
        assertEquals(Grade.S, gradeOf(86.0, 6, S_META_PROOF))
        assertEquals(Grade.S, gradeOf(86.0, 6, null as Double?))
        assertEquals(null, gradeOf(86.0, 5, 0.80))
        assertEquals("the grade fits the number on the screen", Grade.A, gradeOf(74.6, 6, null as Double?))
        assertEquals(Grade.B, gradeOf(74.4, 6, null as Double?))
    }

    @Test fun summaryFitPreviewAndGapsAllShowA() {
        // Summary: the brain's own grade.
        val summary = SummaryPart(brain.score(proposed), emptyList(), emptyList())
        assertEquals(Grade.A, summary.score?.grade)

        // Fit preview: the grades come from the brain, not from the totals.
        val preview = fitPreview(brain, team, proposed)
        assertEquals(80.0, preview.before, 1e-9)
        assertEquals(86.0, preview.after, 1e-9)
        assertEquals(Grade.A, preview.beforeGrade)
        assertEquals(Grade.A, preview.afterGrade)
        val line = fitScoreLine(preview.before, preview.after, preview.filled, preview.beforeGrade, preview.afterGrade)
        assertEquals("Grade A · 80 → 86", line)
        assertFalse(line, line.contains("S"))

        // Check gaps: the fix carries the brain's grade after it.
        val fix = GapFix(FixKind.MOVE, "x", "", 6.0, Change(0, ChangeKind.SET, "A", "A", "B", "") { it }, grade = brain.score(proposed).grade)
        assertEquals(Grade.A, fix.grade) // never S by its total alone
    }
}
