package app.pokihelp.feature.drills

import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillFace
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.OHKO_OPTIONS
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
    // The start page is in DrillsScreen.kt, the questions and the end in DrillPages.kt.
    private val drills = code("DrillsScreen.kt") + "\n" + code("DrillPages.kt")

    @Test fun oneWordPairForEveryAnswer() {
        assertEquals("Right", answerWord(true)); assertEquals("Wrong", answerWord(false))
        assertFalse("Not quite" in drills); assertFalse("\"Correct\"" in drills)
    }

    @Test fun anAnsweredTileIsNotClickable() {
        assertEquals(listOf(TileLook.OPEN, TileLook.OPEN), listOf(0, 1).map { tileLook(it, null, 1) })
        assertEquals(listOf(TileLook.WRONG, TileLook.RIGHT, TileLook.REST), listOf(0, 1, 2).map { tileLook(it, 0, 1) })
        assertEquals(listOf(TileLook.REST, TileLook.RIGHT), listOf(0, 1).map { tileLook(it, 1, 1) })
        assertTrue("onClick = if (look == TileLook.OPEN) onClick else null" in drills)
    }

    @Test fun twoOfSixAreTappedForTheLead() {
        assertEquals(listOf(4), leadTap(emptyList(), 4))
        assertEquals(listOf(4, 0), leadTap(listOf(4), 0))
        assertEquals(listOf(0), leadTap(listOf(4, 0), 4)) // let go
        assertEquals(listOf(4, 2), leadTap(listOf(4, 0), 2)) // a third takes the second's place
        assertEquals("Pelipper and Basculegion-M", namesLine(listOf("Pelipper", "Basculegion-M")))
    }

    @Test fun titlesOfRunsAndQuestions() {
        fun run(quiz: Boolean, daily: Boolean) = DrillRun(DrillMode.LEAD, daily, 0, emptyList(), quiz = quiz).title
        assertEquals(listOf("Daily quiz", "Practice quiz", "Lead drill"), listOf(run(true, true), run(true, false), run(false, true)))
        val d = Drill(DrillMode.OHKO, "long", OHKO_OPTIONS, 0, "", emptyList(), faces = listOf(DrillFace("Garchomp", ""), DrillFace("Kingambit", "")), move = "Earthquake")
        assertEquals("Does Earthquake OHKO Kingambit?", questionTitle(d))
        assertEquals("Who moves first?", questionTitle(d.copy(mode = DrillMode.SPEED)))
        assertEquals("long", questionTitle(d.copy(attack = "Water")))
        assertEquals(listOf("1 day in a row", "5 days in a row"), listOf(1, 5).map(::streakText))
    }

    @Test fun drillsKeepEveryPart() {
        for (piece in listOf("Daily quiz", "streakText", "drill.result", "Drills", "Again tomorrow", "\"Daily\"", "\"Practice\"", "Practice as", "A tournament team",
            "No full teams yet", "SourceLine(", "LEAD_NOTE", "No usage data: default builds.", "Sturdy or a Focus Sash", "Lead drills need tournament teams of six.",
            "Not enough usage data for this drill yet.", "Right answer", "Your answer, wrong", "See score", "Again", "Open in Calc", "BackHandler", "HelpInTopBar(DRILL_HELP)")) assertTrue("DrillsScreen lost $piece", piece in drills)
    }
}
