package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.brain.BrainFixtures.data
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeping hits by what the calc looks at gives exactly the hits worked out fresh, whatever part of a set changed before. */
class HitCacheTest {
    @Test fun keptHitsAreTheFreshOnes() {
        val rnd = Random(7)
        val sets = MetaBrainFixture.usualSets.values.toList()
        val items = listOf("sitrusberry", "focussash", "lifeorb", "leftovers", "choicescarf", "choiceband", "assaultvest", "occaberry", "ironball", "airballoon", "whiteherb", null)
        val attacks = listOf("bodypress", "foulplay", "gyroball", "electroball", "suckerpunch", "fakeout", "knockoff", "weatherball", "heavyslam", "eruption", "tripleaxel", "earthquake", "heatwave", "dracometeor")
        fun variant(): Member {
            while (true) {
                val s = sets[rnd.nextInt(sets.size)]
                val sp = List(6) { rnd.nextInt(12) }.let { Stats(it[0], it[1], it[2], it[3], it[4], it[5]) }
                val species = data.speciesById.getValue(s.speciesId!!)
                val abilities = listOfNotNull(species.abilities.slot0, species.abilities.slot1, species.abilities.hidden)
                val x = s.copy(
                    sp = if (rnd.nextBoolean()) sp else s.sp, nature = if (rnd.nextBoolean()) Nature.entries[rnd.nextInt(Nature.entries.size)] else s.nature,
                    item = if (rnd.nextInt(3) == 0) items[rnd.nextInt(items.size)] else s.item, ability = abilities[rnd.nextInt(abilities.size)],
                    moves = s.moves.map { if (rnd.nextInt(4) == 0) attacks[rnd.nextInt(attacks.size)] else it }.distinct().let { it + List(4 - it.size) { null } },
                )
                memberFacts(data, x)?.let { return it }
            }
        }
        // Few builds against each other, many times over, so that most hits come from the cache.
        val pool = List(260) { variant() }
        var some = 0
        repeat(60_000) {
            val a = pool[rnd.nextInt(pool.size)]
            val b = pool[rnd.nextInt(pool.size)]
            val doubles = rnd.nextInt(5) != 0
            val weather = if (rnd.nextInt(3) == 0) Weather.entries[rnd.nextInt(Weather.entries.size)] else null
            val hampered = rnd.nextInt(6) == 0
            val fresh = bestDuelHit(data, a, b, doubles, hampered, weather, kept = false)
            assertEquals("${a.slot} into ${b.slot}, $weather", fresh, bestDuelHit(data, a, b, doubles, hampered, weather))
            if (fresh != null) some++
        }
        assertTrue(some > 30_000)
    }
}
