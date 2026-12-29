package app.pokihelp.feature.drills

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrillScoreStoreTest {
    @Test fun bestOnlyRisesAndTheFirstDailyScoreIsKept() = runBlocking {
        val store = DrillScoreStore(MemoryPrefsStore())
        assertEquals(DrillScores(), store.scores(100).first())
        assertTrue(store.record(DrillMode.SPEED, 7, 100, daily = true))
        assertTrue(store.record(DrillMode.SPEED, 9, 100, daily = true))
        assertTrue(store.record(DrillMode.SPEED, 4, 100, daily = false))
        store.record(DrillMode.OHKO, 5, 100, daily = false)
        val s = store.scores(100).first()
        assertEquals(mapOf(DrillMode.SPEED to 9, DrillMode.OHKO to 5), s.best)
        assertEquals(mapOf(DrillMode.SPEED to 7), s.today)
        assertEquals(emptyMap<DrillMode, Int>(), store.scores(101).first().today)
    }

    @Test fun theScoreCountsRightPicksOnly() {
        val d = Drill(DrillMode.OHKO, "", listOf("Always", "Sometimes", "Never"), 2, "", emptyList())
        assertEquals(1, scoreOf(listOf(d, d.copy(answer = 0)), listOf(2, 1)))
        assertEquals(0, scoreOf(listOf(d), listOf(0, 2))) // a pick past the set never counts
        assertEquals("8 of 10", scoreText(8, 10))
    }

    @Test fun aFailedReadOrWriteIsQuiet() = runBlocking {
        assertEquals(DrillScores(), DrillScoreStore(FlakyStore(failReads = true)).scores(1).first())
        assertFalse(DrillScoreStore(FlakyStore(failWrites = 1)).record(DrillMode.LEAD, 3, 1, daily = false))
    }

    @Test fun dailyScoresOlderThan30DaysArePruned() = runBlocking {
        val ds = MemoryPrefsStore()
        val store = DrillScoreStore(ds)
        store.record(DrillMode.SPEED, 5, 100, daily = true)
        store.record(DrillMode.OHKO, 6, 120, daily = true)
        store.record(DrillMode.SPEED, 7, 131, daily = true)
        val keys = ds.data.first().asMap().keys.map { it.name }.toSet()
        assertEquals(setOf("best_SPEED", "best_OHKO", "daily_120_OHKO", "daily_131_SPEED"), keys)
    }

    @Test fun aRunPicksOncePerQuestionAndSurvivesASaveAsJson() {
        val d = Drill(DrillMode.SPEED, "p", listOf("a", "b", "Speed tie"), 1, "e", listOf("garchomp"))
        val r = DrillRun(DrillMode.SPEED, true, 20_000, listOf(d, d))
        val once = r.pick(1)
        assertEquals(listOf(1), once.picks)
        assertEquals(once, once.pick(0)) // already answered
        val done = once.copy(at = 1).pick(0).copy(at = 2)
        assertEquals(done, done.pick(2)) // past the end
        val json = GameJson.encodeToString(DrillRun.serializer(), done)
        assertEquals(done, GameJson.decodeFromString(DrillRun.serializer(), json))
    }

    @Test fun theDailyDayIsUtc() {
        assertEquals(0, utcDay(86_399_999))
        assertEquals(1, utcDay(86_400_000))
        assertEquals(-1, utcDay(-1))
    }

    @Test fun theQuizKeepsTodaysScoreAndItsStreak() = runBlocking {
        val ds = MemoryPrefsStore()
        assertNull(DrillScoreStore(ds).quiz.first())
        assertTrue(DrillScoreStore(ds).saveQuiz(100, 0)) // the first answer was wrong
        assertTrue(DrillScoreStore(ds).saveQuiz(100, 8))
        assertTrue(DrillScoreStore(ds).saveQuiz(100, 3)) // a day's score only rises
        assertEquals(QuizRecord(100, 8, 1), DrillScoreStore(ds).quiz.first()) // read by a fresh store, as after a restart
        DrillScoreStore(ds).saveQuiz(101, 2)
        DrillScoreStore(ds).saveQuiz(102, 0)
        val r = DrillScoreStore(ds).quiz.first()!!
        assertEquals(QuizRecord(102, 0, 3), r) // each day has its own score
        assertEquals(listOf(0, 0, null), listOf(101L, 102L, 103L).map(r::scoreOn)) // played today: no second try, with 0 too, nor with the clock set back
        assertEquals(listOf(3, 3, 0), listOf(102L, 103L, 104L).map(r::streakOn)) // a missed day ends it
        DrillScoreStore(ds).saveQuiz(104, 5)
        assertEquals(1, DrillScoreStore(ds).quiz.first()!!.streak)
    }

    @Test fun theOldOneQuestionQuizKeepsItsStreak() = runBlocking {
        // What a phone has from the quiz before: the day, the answer in quarters and the streak.
        val ds = MemoryPrefsStore()
        ds.edit { it[intPreferencesKey("quiz_day")] = 100; it[intPreferencesKey("quiz_answer")] = 4; it[intPreferencesKey("quiz_streak")] = 5 }
        val store = DrillScoreStore(ds)
        val old = store.quiz.first()!!
        assertEquals(QuizRecord(100, null, 5), old)
        assertNull("the ten questions can still be played that day", old.scoreOn(100))
        assertEquals(5, old.streakOn(101))
        store.saveQuiz(100, 7) // the same day: the day is not counted twice
        assertEquals(QuizRecord(100, 7, 5), store.quiz.first())
        store.saveQuiz(101, 9)
        assertEquals(QuizRecord(101, 9, 6), store.quiz.first())
        assertFalse("quiz_answer" in ds.data.first().asMap().keys.map { it.name })
    }

    @Test fun aQuizUnderWayGoesOnWhereItWas() = runBlocking {
        val ds = MemoryPrefsStore()
        val d = Drill(DrillMode.SPEED, "p", listOf("a", "b", "c"), 1, "", emptyList())
        val run = DrillRun(DrillMode.SPEED, true, 100, listOf(d, d, d), quiz = true)
        assertNull("nothing answered: the try has not begun", QuizState(null, run).unfinished(100))
        val two = run.pick(1).copy(at = 1).pick(0)
        DrillScoreStore(ds).saveQuiz(100, 1, two)
        val s = DrillScoreStore(ds).quizState.first() // read by a fresh store, as after the app was swiped away
        assertEquals(QuizRecord(100, 1, 1), s.record)
        assertEquals("the answers stay and the third question is next", two.copy(at = 2), s.unfinished(100))
        assertEquals(two.copy(at = 2), s.unfinished(98)) // the clock set back
        assertNull("the next day has its own quiz", s.unfinished(101))
        assertTrue("no backup takes it for a score", DrillScoreStore(ds).all()!!.isEmpty())
        DrillScoreStore(ds).saveQuiz(100, 2) // over
        assertNull(DrillScoreStore(ds).quizState.first().run)
        // An unreadable run is none; the day still counts as played.
        ds.edit { it[stringPreferencesKey("quiz_run")] = "{bad" }
        assertEquals(QuizState(QuizRecord(100, 2, 1), null), DrillScoreStore(ds).quizState.first())
    }

    @Test fun aClockSetBackKeepsTheStreak() = runBlocking {
        val store = DrillScoreStore(MemoryPrefsStore())
        (100L..104L).forEach { store.saveQuiz(it, 1) }
        store.saveQuiz(101, 2) // the clock is three days behind
        val r = store.quiz.first()!!
        assertEquals(QuizRecord(104, 1, 5), r)
        assertEquals(5, r.streakOn(101))
        store.saveQuiz(105, 1) // and right again
        assertEquals(6, store.quiz.first()!!.streak)
    }

    @Test fun drillsNeitherDropTheQuizNorBackItUpAsAScore() = runBlocking {
        val store = DrillScoreStore(MemoryPrefsStore())
        store.saveQuiz(100, 1)
        store.record(DrillMode.SPEED, 7, 200, daily = true)
        assertEquals(100L, store.quiz.first()!!.day)
        assertTrue(store.all()!!.keys.all { it.startsWith("best_") || it.startsWith("daily_") })
        assertNull(DrillScoreStore(FlakyStore(failReads = true)).quiz.first())
        assertFalse(DrillScoreStore(FlakyStore(failWrites = 1)).saveQuiz(1, 1))
    }
}
