package app.pokihelp.feature.tracker

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.domain.pro.ProFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TrackerCardsTest {
    private val data = ProFixtures.data

    private fun battle(turns: Int, bestOf3: Boolean = false, game: Int = 1) = TrackerSession(
        "t", 0, BattleFormat.DOUBLES, stage = TrackerStage.BATTLE, bestOf3 = bestOf3,
        games = List(game) { i -> GameLog(turns = if (i == game - 1) List(turns) { emptyList() } else listOf(emptyList())) },
    )

    private fun preview(bestOf3: Boolean = false, game: Int = 1, team: String = "", foes: List<String?> = emptyList()) = TrackerSession(
        "t", 0, BattleFormat.DOUBLES, teamName = team, stage = TrackerStage.PREVIEW, bestOf3 = bestOf3,
        oppPreview = foes + List(6 - foes.size) { null }, games = List(game) { GameLog() },
    )

    @Test fun theShortNoteIsTheStartOfTheFullOne() {
        assertEquals("Ideas, not a simulator: a one-turn guess with a fixed foe model.", ADVISOR_SHORT)
        assertTrue(ADVISOR_NOTE.startsWith(ADVISOR_SHORT))
    }

    @Test fun resumeHeadingNamesGameTurnOrPreview() {
        assertEquals("Turn 3", resumeHeading(battle(turns = 3)))
        assertEquals("Game 2 · Turn 3", resumeHeading(battle(turns = 3, bestOf3 = true, game = 2)))
        assertEquals("Team preview", resumeHeading(preview()))
        assertEquals("Game 2 · Team preview", resumeHeading(preview(bestOf3 = true, game = 2)))
    }

    // The fixtures hold Garchomp and Kingambit, not the Sneasler and Rillaboom of the brief.
    @Test fun resumeLineKeepsTeamAndFoes() =
        assertEquals("Rain Balance vs Garchomp, Kingambit", resumeLine(data, preview(team = "Rain Balance", foes = listOf("garchomp", null, "kingambit"))))

    /** JVM tests cannot see layout: PixelBottomSheet pads only its title, so the note must pad its own sides or it meets the screen edge. */
    @Test fun theHowToNoteKeepsItsSideMargins() {
        val src = File("src/main/java/app/pokihelp/feature/tracker/TrackerCards.kt").readText()
        val note = src.substringAfter("title = \"How turn ideas work\")").substringBefore("SectionCard(")
        assertTrue(note.contains("start = Spacing.lg, end = Spacing.lg"))
    }

    @Test fun ideasKeepTheirWords() {
        val src = File("src/main/java/app/pokihelp/feature/tracker/TrackerCards.kt").readText()
        for (p in listOf("How turn ideas work", "ADVISOR_NOTE", "ADVISOR_SHORT", "Show ideas", "Hide ideas", "One of yours faints first", "RiskTag(", "ReasonList(", "No ideas: none of yours is out.", "Turn ideas are unavailable right now.", "UPDATING"))
            assertTrue(p, p in src)
    }
}
