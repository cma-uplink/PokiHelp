package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preview plan 0.51.0, Task 2: a Speed tie inside the team, only where the order matters, settled with the fewest points. */
class OwnOrderTest {
    private val brain get() = MetaBrainFixture.brain
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!

    /** [slot] with the Speed points that give it [speed], or null. */
    private fun at(slot: TeamSlot, speed: Int): TeamSlot? = (0..32).map { slot.copy(sp = slot.sp.copy(spe = it)) }.firstOrNull { m(it).speed == speed }

    private val farigiraf = mon("farigiraf", "beatup", "trickroom", "hypervoice", "protect", item = "sitrusberry", nature = Nature.QUIET, sp = Stats(32, 0, 2, 2, 0, 0), ability = "armortail")
    private val terrakion = mon("terrakion", "closecombat", "rockslide", "protect", item = "ironball", nature = Nature.SERIOUS, sp = Stats(2, 32, 0, 0, 0, 0), ability = "justified")
    private val torkoal = mon("torkoal", "eruption", "heatwave", "earthpower", "protect", item = "charcoal", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "drought")
    private val dondozo = mon("dondozo", "wavecrash", "bodypress", "protect", item = "leftovers", nature = Nature.BRAVE, sp = Stats(32, 32, 0, 0, 2, 0), ability = "unaware")
    private val whimsicott = mon("whimsicott", "tailwind", "moonblast", "protect", item = "focussash", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 0), ability = "infiltrator")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "protect", item = "lifeorb", nature = Nature.SERIOUS, sp = Stats(2, 32, 0, 0, 0, 0), ability = "roughskin")

    /** Farigiraf and Terrakion at the lowest Speed both can have. */
    private fun tied(a: TeamSlot, b: TeamSlot): Pair<TeamSlot, TeamSlot> =
        (1..400).firstNotNullOf { s -> at(a, s)?.let { x -> at(b, s)?.let { y -> x.takeIf { x.sp.spe > 0 }?.let { it to y } } } }

    @Test fun beatUpComesFirstUnderTrickRoom() {
        val (f, t) = tied(farigiraf, terrakion)
        val team = listOf(f, t, torkoal, dondozo)
        assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(brain.membersOf(team)))
        val o = ownOrder(brain, team).single()
        val speed = m(f).speed
        assertEquals("Farigiraf and Terrakion tie at $speed", o.tie)
        assertEquals("Beat Up has to come before Terrakion attacks", o.why)
        val fix = o.fix!!
        println("ORDER ${o.tie}. ${o.why}. ${fix.line}. ${fix.cost}")
        val next = team.toMutableList().also { it[fix.slot] = fix.next }
        // Slowest first: the giver ends up slower than the taker.
        assertTrue(fix.line, m(next[0]).speed < m(next[1]).speed)
        assertTrue(fix.line, fix.line.endsWith("move first under Trick Room"))
        assertTrue(ownOrder(brain, next).isEmpty())
        assertEquals("only Speed and what paid for it", team[fix.slot].copy(sp = fix.next.sp), fix.next)
        assertTrue(fix.next.sp.total <= data.rules.maxSpTotal)
    }

    @Test fun tailwindComesFirstWithoutTrickRoom() {
        val (w, g) = tied(whimsicott, garchomp)
        val team = listOf(w, g)
        val o = ownOrder(brain, team).single()
        assertEquals("Tailwind has to come before Garchomp attacks", o.why)
        val next = team.toMutableList().also { it[o.fix!!.slot] = o.fix!!.next }
        assertTrue(o.fix!!.line, m(next[0]).speed > m(next[1]).speed)
        assertTrue(o.fix!!.line, "Trick Room" !in o.fix!!.line)
        // Prankster has its order by priority already.
        assertTrue(ownOrder(brain, listOf(w.copy(ability = "prankster"), g)).isEmpty())
    }

    @Test fun aTieThatDoesNotMatterIsNotShown() {
        val (a, b) = tied(garchomp, terrakion.copy(item = null))
        assertTrue(ownOrder(brain, listOf(a, b, torkoal)).isEmpty())
        assertTrue(ownOrder(brain, emptyList()).isEmpty())
        assertTrue(ownOrder(brain, listOf(a)).isEmpty())
        assertTrue(ownOrder(brain, listOf(TeamSlot(), mon("garchomp"), mon("garchomp"))).isEmpty())
    }

    /** The fewest points, and every benchmark of the set kept; a change that must cost one says so. */
    @Test fun theFixKeepsEveryBenchmarkOrSaysWhatItCosts() {
        var free = 0
        var paid = 0
        for (s in 60..200) {
            val w = at(whimsicott, s) ?: continue
            val g = at(garchomp, s) ?: continue
            for (team in listOf(listOf(w, g), listOf(w, g.copy(keep = setOf(0))), listOf(w.copy(keep = setOf(0)), g))) {
                val o = ownOrder(brain, team).singleOrNull() ?: continue
                val f = o.fix ?: continue
                assertTrue("a kept set changed", team[f.slot].keep.isEmpty())
                val lost = benchmarks(brain, f.next, team[f.slot], false, limit = Int.MAX_VALUE)
                if (f.cost == null) { assertEquals(f.line, emptyList<String>(), lost); free++ }
                else { assertTrue(f.cost, lost.isNotEmpty() && f.cost!!.startsWith("It gives up: ${lost[0]}")); paid++ }
            }
        }
        println("ORDER free $free, with a cost $paid")
        assertTrue("$free", free > 0)
    }

    @Test fun twoKeptSetsAreLeftAlone() {
        val (w, g) = tied(whimsicott, garchomp)
        val o = ownOrder(brain, listOf(w.copy(keep = setOf(0)), g.copy(keep = setOf(1)))).single()
        assertNull(o.fix)
        assertNotNull(o.why)
    }

    @Test fun checkGapsShowsIt() {
        val (w, g) = tied(whimsicott, garchomp)
        val team = listOf(w, g, torkoal.copy(nature = Nature.MODEST), dondozo.copy(nature = Nature.ADAMANT))
        val gap = checkGaps(brain, team, budgetMs = 60_000).orders.single()
        val fix = gap.fixes.single()
        assertEquals(FixKind.POINTS, fix.kind)
        val after = applyChanges(team, listOf(fix.change))
        assertTrue(ownOrder(brain, after).isEmpty())
        assertEquals(brain.score(after).total - brain.score(team).total, fix.gain, 1e-6)
        println("ORDER ${gap.title} | ${fix.line} | ${fix.why} | ${fix.gain}")
    }
}
