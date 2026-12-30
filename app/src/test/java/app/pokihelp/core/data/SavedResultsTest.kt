package app.pokihelp.core.data

import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.home.Attention
import app.pokihelp.feature.home.TeamGlance
import app.pokihelp.feature.teams.brainui.GradeView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SavedResultsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val slots = listOf(TeamSlot("garchomp", moves = listOf("earthquake", null, null, null)), TeamSlot("incineroar"))
    private val score = TeamScore(81.5, listOf(PartScore(Part.THREATS, 12.0, 20.0, listOf(Reason("threat:kingambit", "Kingambit", -2.0, Tone.BAD)))), Grade.A, 6)

    /** Runs [use] with a store on [file] and waits for its writes, as closing the app a moment later does. */
    private fun <T> session(file: File, use: (SavedResults<TeamScore>) -> T): T = runBlocking {
        val job = Job()
        use(SavedResults(file, TeamScore.serializer(), CoroutineScope(Dispatchers.IO + job), writeDelayMs = 1)).also { job.complete(); job.join() }
    }

    @Test fun theWholeScoreComesBackAfterARestart() {
        val f = File(tmp.root, "deep/scores.json")
        session(f) { it.put("a", slots, true, score) }
        assertEquals(score, session(f) { it.get("a", slots, true) })
    }

    @Test fun anotherSetFormatOrTeamHasNone() {
        val f = File(tmp.root, "scores.json")
        session(f) { it.put("a", slots, true, score) }
        session(f) {
            assertNull(it.get("a", listOf(slots[0].copy(item = "lifeorb"), slots[1]), true))
            assertNull(it.get("a", slots.reversed(), true))
            assertNull(it.get("a", slots, false))
            assertNull(it.get("b", slots, true))
        }
    }

    @Test fun theShinyMarkAndLocksKeepIt() {
        session(File(tmp.root, "s.json")) {
            it.put("a", slots, true, score)
            assertEquals(score, it.get("a", slots.map { s -> s.copy(shiny = true, keep = setOf(0), locks = SlotLocks(item = true)) }, true))
        }
    }

    @Test fun aTeamKeepsOnlyItsNewestAndTheOldestTeamsGo() {
        val f = File(tmp.root, "s.json")
        session(f) { s ->
            s.put("a", slots, true, score)
            s.put("a", slots.reversed(), true, score.copy(total = 70.0))
            assertNull(s.get("a", slots, true))
            repeat(SavedResults.MAX_TEAMS) { s.put("t$it", slots, true, score) }
            assertNull(s.get("a", slots.reversed(), true))
        }
        assertEquals(score, session(f) { it.get("t0", slots, true) })
    }

    @Test fun aBrokenFileIsEmptyAndIsReplaced() {
        val f = File(tmp.root, "s.json").apply { writeText("[{\"key\":") }
        session(f) { assertNull(it.get("a", slots, true)); it.put("a", slots, true, score) }
        assertEquals(score, session(f) { it.get("a", slots, true) })
    }

    @Test fun homesCardComesBackToo() = runBlocking {
        val g = TeamGlance(GradeView("A", "Grade A \u00b7 82 of 100", "Grade A, 82 of 100", StatusTone.GOOD), listOf(Attention("Weak to Rock: 3 of 6", "team/a")), source = "Top 6", top = 6, weakSlots = setOf(1, 2))
        val dir = tmp.newFolder(); val job = Job()
        SavedTeamResults(dir, CoroutineScope(Dispatchers.IO + job)).glances.put("a", slots, true, g)
        job.complete(); job.join()
        assertEquals(g, SavedTeamResults(dir, this).glances.get("a", slots, true))
    }
}
