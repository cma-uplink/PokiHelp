package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PickerScoreCacheTest {
    private val shares = mapOf("incineroar" to 0.4, "sneasler" to 0.3)
    private val mates = mapOf("incineroar" to listOf("sneasler"))
    private fun team() = listOf(
        TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), listOf("fakeout", "partingshot", "flareblitz", "knockoff")),
        TeamSlot("sneasler", "unburden", "whiteherb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("closecombat", "direclaw", "fakeout", "protect")),
        TeamSlot(), TeamSlot(), TeamSlot(), TeamSlot(),
    )
    private val scores = mapOf("garchomp" to PickNumber("+7.4"))

    private fun key(slots: List<TeamSlot> = team(), index: Int = 2, doubles: Boolean = true) = pickerScoreKey(slots, index, doubles, shares, mates)

    @Test fun anUnchangedTeamHits() {
        val cache = PickerScoreCache()
        cache.put(key(), scores)
        // A new list with equal slots, as the editor gives after a recomposition or a reopen: still the same team.
        assertSame(scores, cache.get(key(team().map { it.copy() })))
        // The picked slot's own set and the cosmetic parts don't change the scores.
        val withPicked = team().toMutableList().also { it[2] = TeamSlot("garchomp") }
        assertSame(scores, cache.get(key(withPicked)))
        val shinyLocked = team().toMutableList().also { it[0] = it[0].copy(shiny = true, keep = setOf(1)) }
        assertSame(scores, cache.get(key(shinyLocked)))
    }

    @Test fun anySlotChangeMisses() {
        val cache = PickerScoreCache()
        cache.put(key(), scores)
        val base = team()
        val changes = listOf<(TeamSlot) -> TeamSlot>(
            { it.copy(speciesId = "kingambit") }, { it.copy(ability = "blaze") }, { it.copy(item = "leftovers") },
            { it.copy(nature = Nature.ADAMANT) }, { it.copy(sp = Stats(0, 32, 2, 0, 32, 0)) },
            { it.copy(moves = listOf("fakeout", "partingshot", "flareblitz", "protect")) },
        )
        for (change in changes) {
            val edited = base.toMutableList().also { it[0] = change(it[0]) }
            assertNull(cache.get(key(edited)))
        }
        assertNull(cache.get(key(base.toMutableList().also { it[3] = TeamSlot("garchomp") }))) // a new teammate
        assertNull(cache.get(key(index = 3))) // another slot picked
        assertNull(cache.get(key(doubles = false))) // the other format
        assertNull(cache.get(pickerScoreKey(base, 2, true, shares + ("garchomp" to 0.2), mates))) // new usage
    }

    @Test fun theLeastRecentlyUsedGoesFirst() {
        val cache = PickerScoreCache(capacity = PICKER_CACHE_SIZE)
        val keys = (0 until PICKER_CACHE_SIZE).map { i -> key(team().toMutableList().also { it[3] = TeamSlot("mon$i") }) }
        keys.forEach { cache.put(it, scores) }
        assertNotNull(cache.get(keys[0])) // used again: now the newest
        cache.put(key(), scores) // a ninth team
        assertEquals(PICKER_CACHE_SIZE, cache.size)
        assertNotNull(cache.get(keys[0]))
        assertNull(cache.get(keys[1])) // the oldest unused one went
    }

    @Test fun eachBrainKeepsItsOwnCache() {
        val data = RealData.data
        val a = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))
        val b = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList()))
        assertSame(PickerScores.cacheFor(a), PickerScores.cacheFor(a))
        assertNotSame(PickerScores.cacheFor(a), PickerScores.cacheFor(b))
    }
}
