package app.pokihelp.core.domain

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizTest {
    private val data = RealData.data
    private val days = 20000L until 20030L

    @Test fun sameDaySameQuestion() {
        assertEquals(dailyQuiz(data, 20000), dailyQuiz(data, 20000))
    }

    @Test fun differentDaysDiffer() {
        val distinct = days.map { dailyQuiz(data, it) }.map { it.attackType to it.defender.id }.toSet()
        assertTrue("only ${distinct.size} distinct", distinct.size >= 25)
    }

    @Test fun answerMatchesTypeChart() {
        days.forEach {
            val q = dailyQuiz(data, it)
            assertEquals(defensiveMatchups(data.typeChart, q.defender.types).getValue(q.attackType), q.answer, 0.0)
            assertTrue(q.answer in q.options)
        }
    }

    @Test fun optionsFitTypeCount() {
        days.forEach {
            val q = dailyQuiz(data, it)
            val expected = if (q.defender.types.size == 1) listOf(0.0, 0.5, 1.0, 2.0) else listOf(0.0, 0.25, 0.5, 1.0, 2.0, 4.0)
            assertEquals(expected, q.options)
        }
    }

    @Test fun defenderIsLegalNonMega() {
        (0L until 200L).forEach {
            val d = dailyQuiz(data, it).defender
            assertFalse(d.isUpcoming); assertFalse(d.isMega); assertFalse(d.isBattleOnly)
        }
    }

    @Test fun explanationNamesTypesAndMultiplier() {
        days.forEach {
            val q = dailyQuiz(data, it)
            assertTrue(q.explanation, q.explanation.contains(q.attackType))
            q.defender.types.forEach { t -> assertTrue(q.explanation, q.explanation.contains(t)) }
            assertTrue(q.explanation, q.explanation.endsWith("total."))
        }
    }

    @Test fun mostDaysAreNotNeutral() {
        val nonNeutral = (0L until 90L).count { dailyQuiz(data, it).answer != 1.0 }
        assertTrue("non-neutral $nonNeutral", nonNeutral >= 50)
    }
}
