package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PickerSortsTest {
    private val data = RealData.data
    private val roster = teamRoster(data)
    private val none = ParsedQuery("", emptyList())
    private val slots = teamOf(weavileSlot, snorlaxSlot).slots

    @Test fun speciesClauseLeavesOutEveryFormOnTheTeam() {
        val ids = pickable(roster, teamOf(TeamSlot("rotomwash"), weavileSlot).slots).map { it.id }
        assertFalse(ids.any { it.startsWith("rotom") })
        assertFalse("weavile" in ids)
        assertEquals(roster.size - roster.count { it.num == 479 } - 1, ids.size)
        assertEquals(roster, pickable(roster, teamOf().slots))
    }

    @Test fun anOrderNeverDropsAPokemon() {
        val rows = pickRows(roster, linkedMapOf("weavile" to PickNumber("2"), "garchomp" to PickNumber("1")), none, emptySet(), null)
        assertEquals(listOf("weavile", "garchomp"), rows.take(2).map { it.id })
        assertEquals(roster.filter { it.id !in setOf("weavile", "garchomp") }, rows.drop(2))
    }

    @Test fun filtersNarrowAndKeepTheOrder() {
        val order = linkedMapOf("whimsicott" to PickNumber("2"), "garchomp" to PickNumber("1"))
        fun ids(q: String = "", types: Set<String> = emptySet(), mine: Set<String>? = null) = pickRows(roster, order, parseQuery(q, data), types, mine).map { it.id }
        assertEquals(listOf("whimsicott", "garchomp"), ids(mine = setOf("garchomp", "whimsicott")))
        assertEquals("garchomp", ids(types = setOf("Dragon")).first())
        assertTrue(ids("move:fakeout").all { "fakeout" in data.speciesById.getValue(it).learnset })
        assertTrue("incineroar" in ids("ability:intimidate move:fakeout"))
        assertEquals(listOf("garchomp"), ids("garchmp")) // a typo still finds it
    }

    @Test fun fitsTeamRanksEveryoneItCanTakeWithAReason() {
        val brain = BrainFactory.create(BrainContext(data, true, listOf(OwnedEntry("incineroar")), emptyList()))
        val t0 = System.nanoTime()
        val fits = fitNumbers(brain, slots, 2) {}
        println("fitNumbers: ${(System.nanoTime() - t0) / 1_000_000} ms")
        val t1 = System.nanoTime(); fitNumbers(brain, slots, 2) {}; println("again: ${(System.nanoTime() - t1) / 1_000_000} ms")
        val full = teamOf(weavileSlot, snorlaxSlot, TeamSlot("incineroar", "intimidate", null, moves = listOf("fakeout", "flareblitz", "partingshot", "protect")), TeamSlot("garchomp", "roughskin", null, moves = listOf("earthquake", "dragonclaw", "protect", null))).slots
        for (n in listOf(5, 20, 60, 999, 5, 20, 60, 999)) { val t = System.nanoTime(); brain.fillGaps(full, limit = n); println("limit $n: ${(System.nanoTime() - t) / 1_000_000} ms") }
        fitNumbers(brain, full, 5) {}.entries.filterIndexed { i, _ -> i % 6 == 0 }.forEach { println(it) }
        assertEquals(pickable(roster, slots).map { it.id }.toSet(), fits.keys)
        assertTrue(fits.values.all { it.note != null })
        val gains = fits.values.map { it.value.replace('−', '-').toDouble() }
        assertEquals(gains.sortedDescending(), gains)
        // The quick answer is part of the full one.
        fitNumbers(brain, slots, 2, limit = 5) {}.forEach { (id, n) -> assertEquals(fits[id], n) }
        // A swap is judged by the other five, so a full team gets an order too.
        assertFalse("snorlax" in fitNumbers(brain, slots, 0) {})
        assertTrue("weavile" in fitNumbers(brain, slots, 0) {})
        assertThrows(CancellationException::class.java) { fitNumbers(brain, slots, 2) { throw CancellationException("closed") } }
    }

    @Test fun aMetNeedSaysWhatThePokemonBrings() {
        fun text(key: String, was: String, vararg moves: String) =
            needMet(Reason(key, was, 5.0), TeamSlot("pelipper", moves = moves.toList()), data).text
        assertEquals("Brings speed control: Tailwind", text("speed:none", "No speed control → fixed", "hurricane", "tailwind"))
        assertEquals("Brings Fake Out", text("fakeout:none", "No Fake Out → fixed", "fakeout"))
        assertEquals("Answers Kingambit", text("threat:kingambit:0", "No answer to Kingambit → fixed"))
        assertEquals("Hits Ghost super effectively", text("gap:Ghost", "Nothing hits Ghost super-effectively → fixed"))
        assertEquals("Solves: Only 1 of 3 can Protect", text("protect:1/3", "Only 1 of 3 can Protect → fixed"))
        assertEquals("Covers your Ground weakness", text("weak:Ground:1.0", "Ground: 1 weak → fixed"))
        assertEquals("Brings speed control: Icy Wind", text("speed:partial:75", "Only light speed control → Only light speed control", "icywind"))
        assertEquals("Ice: 3 weak → 2 weak", text("weak:Ice:1.0", "Ice: 3 weak → 2 weak"))
    }

    @Test fun mostUsedCountsAMegaWithItsPokemon() {
        val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
        val used = usedNumbers(usage.doubles)
        fun share(id: String) = usage.doubles!!.pokemon.first { it.id == id }.usage
        assertEquals(percent(share("garchomp") + share("garchompmega") + share("garchompmegaz")), used.getValue("garchomp").value)
        assertFalse("garchompmegaz" in used)
        assertTrue(used.keys.all { id -> roster.any { it.id == id } })
        assertTrue(usedNumbers(null).isEmpty())
    }
}
