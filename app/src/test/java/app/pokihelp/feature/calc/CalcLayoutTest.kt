package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcLayoutTest {
    @Test fun theResultLinePinsWhenTheNumberHasLeftTheTop() {
        assertFalse(pinned(0, 110, pro = false))
        assertFalse(pinned(109, 110, pro = false))
        assertTrue(pinned(110, 110, pro = false))
    }

    @Test fun theLineStandsAtTheBottomWhileTheAnswerIsStillBelow() {
        assertTrue(pinnedBelow(0, 800, 900, pro = false))
        assertFalse(pinnedBelow(200, 800, 900, pro = false)) // in sight
        assertFalse(pinnedBelow(0, 800, Int.MAX_VALUE, pro = false)) // not placed yet
        assertFalse(pinnedBelow(0, 800, 900, pro = true))
    }

    @Test fun theQuestionsComeInTheOrderTheyAreAnswered() {
        assertEquals(listOf("Who attacks?", "With which move?", "Who gets hit?"), calcQuestions(null).map { it.second })
        assertEquals(listOf(Ask.DEFENDER, Ask.ATTACKER, Ask.MOVE), calcQuestions(ReverseGoal.SURVIVE).map { it.first })
        assertEquals("Who must go down?", calcQuestions(ReverseGoal.KO).last().second)
    }

    @Test fun proNeverPins() = assertFalse(pinned(5000, 110, pro = true))
}
