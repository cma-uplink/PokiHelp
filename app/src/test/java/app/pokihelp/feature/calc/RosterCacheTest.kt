package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Test

class RosterCacheTest {
    private val data = RealData.data

    @Test fun sameGameDataGivesTheSameRosters() {
        val a = Rosters.of(data)
        assertSame(a, Rosters.of(data))
        assertSame(a.calc, Rosters.of(data).calc)
        assertSame(a.attackers, Rosters.of(data).attackers)
    }

    @Test fun rostersMatchTheUncachedOnes() {
        val r = Rosters.of(data)
        assertEquals(calcRoster(data), r.calc)
        assertEquals(attackerRoster(data, calcRoster(data)), r.attackers)
        assertEquals(r.attackers.map { it.id }.toSet(), r.attackerIds)
    }

    @Test fun aNewGameDataIsWorkedOutAgain() {
        val a = Rosters.of(data)
        // An equal copy is still another load (a data update), so it gets its own rosters.
        val other = data.copy(generatedAt = data.generatedAt + "x")
        val b = Rosters.of(other)
        assertNotSame(a, b)
        assertSame(b, Rosters.of(other))
        assertSame(a, Rosters.of(data)) // two loads are kept
    }

    @Test fun anOldLoadIsNotKeptAlive() {
        var old: app.pokihelp.core.data.GameData? = data.copy(generatedAt = "old")
        Rosters.of(old!!)
        val ref = java.lang.ref.WeakReference(old)
        old = null
        repeat(20) { if (ref.get() != null) { System.gc(); Thread.sleep(20) } }
        assertNull(ref.get()) // the cache alone doesn't hold it
        Rosters.of(data)
        assertTrue(Rosters.cachedCount() <= 2)
    }
}
