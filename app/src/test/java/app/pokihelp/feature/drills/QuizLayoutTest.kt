package app.pokihelp.feature.drills

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizLayoutTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/drills/$name").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")
    private val quiz = code("QuizCard.kt")
    // The quiz card (its heading, streak and explanation) lives in QuizCard.kt; the drills in DrillsScreen.kt.
    private val drills = code("DrillsScreen.kt") + "\n" + quiz

    @Test fun oneWordPairAndTwoColumns() {
        assertEquals("Right", answerWord(true)); assertEquals("Wrong", answerWord(false))
        assertEquals(2, quizColumns(4, compact = true)); assertEquals(2, quizColumns(6, compact = true)); assertEquals(6, quizColumns(6, compact = false))
    }

    @Test fun anAnsweredTileIsNotClickable() {
        assertTrue(answerTileClickable(null)); assertFalse(answerTileClickable(2.0)); assertFalse(answerTileClickable(0.0))
    }

    @Test fun theOldWordsAreGone() {
        assertFalse("Not quite" in quiz || "Not quite" in drills); assertFalse("\"Correct\"" in quiz)
    }

    @Test fun drillsKeepEveryPart() {
        for (piece in listOf("Daily quiz", "-day streak", "quiz.explanation", "Drills", "DAILY_NOTE", "Daily drill", "Practice", "Practice as", "A tournament team",
            "No full teams yet", "SourceLine(", "LEAD_NOTE", "No usage data: default builds.", "Sturdy or a Focus Sash", "Lead drills need tournament teams of six.",
            "Not enough usage data for this drill yet.", "Answer: ", "Your pick: ", "See score", "Again", "HelpInTopBar(DRILL_HELP)")) assertTrue("DrillsScreen lost $piece", piece in drills)
    }
}
