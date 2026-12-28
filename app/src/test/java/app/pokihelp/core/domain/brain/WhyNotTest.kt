package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

/** "Why not this one?": the best team with the Pokémon the user asked about, and the rule it breaks. */
class WhyNotTest {
    private val brain by lazy { MetaBrainFixture.newBrain() }
    private val best by lazy { brain.bestSix(BestSixOptions(ownedOnly = false)).slots }

    private fun show(name: String, w: WhyNot) {
        println("== $name: ${"%.1f".format(w.before)} -> ${w.after?.let { "%.1f".format(it) }} place ${w.replaced} rule ${w.rule}")
        w.replaced?.let { println("==   ${w.slots!![it]}") }
        (w.wins + w.loses).forEach { println("==   ${it.tone} ${it.text}") }
    }

    private fun legal(w: WhyNot, id: String) {
        val slots = w.slots!!
        val new = slots[w.replaced!!]
        assertEquals(id, new.speciesId)
        assertNotNull("it holds an item", new.item)
        val items = slots.mapNotNull { it.item }
        assertEquals("Item Clause", items.size, items.toSet().size)
        assertTrue("one Mega", brain.membersOf(slots).count { it.isMega } <= 1)
        assertEquals(emptyList<String>(), setProblems(data, new, speedPlan(brain.membersOf(slots))))
        assertEquals("the shown score is the full one", brain.score(slots).total, w.after!!, 1e-9)
        assertEquals("the others stay", 5, slots.zip(best).count { (a, b) -> a == b })
        assertTrue("two lines a side at most", w.wins.size <= 2 && w.loses.size <= 2)
        assertTrue("it says something", w.wins.isNotEmpty() || w.loses.isNotEmpty() || w.rule != null)
    }

    @Test fun anyPokemonGetsItsBestTeam() {
        for (id in listOf("garchomp", "incineroar", "sylveon", "kingambit", "torkoal", "whimsicott").filter { id -> best.none { it.speciesId == id } }) {
            val w = whyNot(brain, best, id, null, emptySet())
            show(id, w)
            legal(w, id)
            assertEquals(brain.score(best).total, w.before, 1e-9)
        }
    }

    @Test fun onTheTeamAlready() {
        val id = best.first { !it.speciesId!!.contains("-") }.speciesId!!
        val w = whyNot(brain, best, id, null, setOf(0))
        assertEquals(WHY_ON_TEAM, w.rule)
        assertNull(w.slots)
        assertNull(w.after)
        // Its Mega form is the same Pokémon.
        val mega = data.species.firstOrNull { it.isMega && it.megaItem != null && best.any { s -> data.speciesById[s.speciesId]?.num == it.num } }
        if (mega != null) assertEquals(WHY_ON_TEAM, whyNot(brain, best, mega.id, null, emptySet()).rule)
    }

    @Test fun aSecondMegaPlaysWithoutItsStoneWhileTheFirstStays() {
        val at = best.indices.first { brain.member(best[it])!!.isMega }
        val nums = best.map { data.speciesById.getValue(it.speciesId!!).num }
        val mega = listOf("cameruptmega", "scizormega", "gengarmega", "meganiummega").first { data.speciesById[it]?.num.let { n -> n != null && n !in nums } }
        val kept = whyNot(brain, best, mega, null, setOf(at))
        show("$mega, first Mega kept", kept)
        assertEquals(WHY_SECOND_MEGA, kept.rule)
        legal(kept, anchorTarget(data, mega)!!.speciesId)
        val swap = whyNot(brain, best, mega, at, emptySet())
        show("$mega for the Mega", swap)
        assertEquals(at, swap.replaced)
        assertTrue(brain.member(swap.slots!![at])!!.isMega)
    }

    @Test fun keptPlacesStayAndAllKeptSaysSo() {
        val w = whyNot(brain, best, "sylveon", null, setOf(0, 1, 2, 3))
        assertTrue(w.replaced in 4..5)
        val none = whyNot(brain, best, "sylveon", null, best.indices.toSet())
        assertNull(none.slots)
        assertEquals(WHY_ALL_KEPT, none.rule)
        assertEquals(2, whyNot(brain, best, "sylveon", 2, emptySet()).replaced)
    }

    @Test fun namesTheRuleItBreaks() {
        val tr = MetaBrainFixture.usualTeam("farigiraf", "torkoal", "incineroar", "camerupt", "kingambit", "sylveon")
        val fast = whyNot(brain, tr, "dragapult", 5, emptySet())
        show("dragapult on Trick Room", fast)
        assertEquals("Too fast for your Trick Room", fast.rule)
        val tailwind = MetaBrainFixture.usualTeam("whimsicott", "incineroar", "garchomp", "gholdengo", "basculegion", "sylveon")
        val fake = whyNot(brain, tailwind, "rillaboom", 5, emptySet())
        show("rillaboom beside incineroar", fake)
        assertTrue(fake.rule!!, fake.rule!!.startsWith("Second Fake Out user"))
    }

    @Test fun anEmptyPlaceIsFilledFirst() {
        val five = best.toMutableList().also { it[3] = TeamSlot() }
        assertEquals(3, whyNot(brain, five, "sylveon", null, emptySet()).replaced)
    }

    @Test fun cancelStopsIt() {
        var n = 0
        assertThrows(CancellationException::class.java) { whyNot(brain, best, "sylveon", null, emptySet()) { if (++n > 3) throw CancellationException() } }
    }
}
