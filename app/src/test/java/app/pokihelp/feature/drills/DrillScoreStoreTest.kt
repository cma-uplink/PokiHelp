package app.pokihelp.feature.drills

import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrillScoreStoreTest {
    @Test fun bestOnlyRisesAndTheFirstDailyScoreIsKept() = runBlocking {
        val store = DrillScoreStore(MemoryPrefsStore())
        assertEquals(DrillScores(), store.scores(100).first())
        assertTrue(store.record(DrillMode.SPEED, 7, dailyEpochDay = 100))
        assertTrue(store.record(DrillMode.SPEED, 9, dailyEpochDay = 100))
        assertTrue(store.record(DrillMode.SPEED, 4))
        store.record(DrillMode.OHKO, 5)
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
        assertFalse(DrillScoreStore(FlakyStore(failWrites = 1)).record(DrillMode.LEAD, 3))
    }
}
