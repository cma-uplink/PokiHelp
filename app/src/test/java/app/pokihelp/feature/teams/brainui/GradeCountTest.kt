package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.components.StatusTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Item 12: the team score counts up; only the number in the headline moves, the spoken text keeps the real score.
class GradeCountTest {
    private val full = GradeView("B", "Grade B · 68 of 100", "Grade B, 68 of 100", StatusTone.WARN)
    private val partial = GradeView("4/6", "Add 2 more Pokémon for a grade · 41 so far", "Add 2 more Pokémon for a grade, 41 so far", StatusTone.NEUTRAL)
    private val empty = GradeView("0/6", "Add 6 Pokémon for a grade", "Add 6 Pokémon for a grade", StatusTone.NEUTRAL)

    @Test fun readsTheScore() {
        assertEquals(68, gradeScore(full))
        assertEquals(41, gradeScore(partial))
        assertNull(gradeScore(empty))
    }

    @Test fun swapsOnlyTheNumber() {
        assertEquals("Grade B · 12 of 100", gradeHeadlineAt(full, 12))
        assertEquals("Add 2 more Pokémon for a grade · 7 so far", gradeHeadlineAt(partial, 7))
        assertEquals("Add 6 Pokémon for a grade", gradeHeadlineAt(empty, 3))
    }

    @Test fun theHeroSplitStillWorksMidCount() = assertEquals("12 of 100" to "Grade B", gradeTitle(full.copy(headline = gradeHeadlineAt(full, 12))))
}
