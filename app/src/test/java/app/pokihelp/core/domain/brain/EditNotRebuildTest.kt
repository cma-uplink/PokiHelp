package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.reviewTeam1
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 2 Task 10 (spec B 11, B 14): tips edit the set with at most 2 swaps, each with its gain; top 3 per place; rebuild apart. */
class EditNotRebuildTest {
    private fun moveName(id: String) = data.movesById.getValue(id).name

    @Test fun aGoodSetGetsAtMostTwoSwaps() = reviewTeam1.indices.forEach { i ->
        val a = usageBrain().buildFor(reviewTeam1, i)
        assertTrue("$i", a.changes.count { c -> reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) != null } <= 2)
    }

    @Test fun swapsShowTheirGain() = reviewTeam1.indices.flatMap { usageBrain().buildFor(reviewTeam1, it).changes }.filter { it.gain != null }.forEach {
        assertTrue(it.gain!! >= SWAP_MIN_GAIN)
        assertTrue(it.reasons.first { r -> r.text.startsWith("+") }.text, Regex("""^\+\d+: .+""").matches(it.reasons.first { r -> r.text.startsWith("+") }.text))
    }

    @Test fun keptPlacesAreNeverTargets() = reviewTeam1.indices.forEach { i ->
        assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(0, 1, 2, 3)).changes.isEmpty())
        assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(1)).changes.none { it.replaceIndex == 1 })
    }

    @Test fun nearEmptyGetsAFullProposal() {
        val a = brain().buildFor(six(mon("garchomp", "earthquake")), 0)
        assertTrue(a.fullProposal)
        assertEquals(4, a.moves.size)
    }

    @Test fun rebuildPlacesTheWholeProposal() {
        val t = six(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect"))
        val a = usageBrain().rebuildFor(t, 0)
        assertEquals(4, a.moves.size)
        assertEquals(brain().rebuildFor(t, 0).moves, a.moves) // fixed scorer: usage changes nothing
        assertEquals(a.moves.map { it.moveId }.filter { it !in t[0].moves }.toSet(), a.changes.map { it.moveId }.toSet()) // no gain filter, no cap
    }

    @Test fun optionsAreTopThreePerPlace() {
        val a = usageBrain().buildFor(reviewTeam1, 1)
        assertEquals(listOf(0, 1, 2, 3), a.options.map { it.place })
        a.options.forEach { p ->
            assertTrue(p.options.size <= 3)
            assertEquals(p.options.map { it.moveId }.distinct(), p.options.map { it.moveId })
            val others = reviewTeam1[1].moves.filterIndexed { j, _ -> j != p.place }
            assertTrue(p.options.none { it.moveId in others || it.moveId == p.current })
            assertTrue(p.options.all { it.parts.isNotEmpty() })
        }
    }

    @Test fun popularMovesNeedAReasonToGo() = reviewTeam1.indices.forEach { i ->
        val u = usageBrain().context.usageFor(reviewTeam1[i].speciesId!!) ?: return@forEach
        usageBrain().buildFor(reviewTeam1, i).changes.forEach { c ->
            val out = reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) ?: return@forEach
            val share = u.moves.firstOrNull { it.first.id == out }?.second ?: 0.0
            if (share >= POPULAR_SHARE) {
                assertTrue(c.gain!! >= 2 * SWAP_MIN_GAIN)
                assertTrue(c.reasons.any { "% of sets" in it.text && moveName(out) in it.text })
            }
        }
    }

    @Test fun unknownMoveIsReplaceableNotACrash() {
        val a = brain().buildFor(six(mon("garchomp", "earthquake", "nosuchmove", "protect", "dragonclaw")), 0)
        assertTrue(a.changes.any { it.replaceIndex == 1 })
    }

    @Test fun usageAndSwapGainAgreeOnUsage() { // M-4: the place replaceIndices picks and the gain shown read the same usage
        val b = usageBrain(); val slot = reviewTeam1[4]; val needs = b.builds.needs(b.membersOf(reviewTeam1.filterIndexed { i, _ -> i != 4 }))
        val u = b.context.usageFor("pelipper")!!
        val move = u.moves.first { it.first.id !in slot.moves }.first
        val withUsage = b.builds.swapGain(slot, move, 3, needs)
        val fixed = brain().builds.swapGain(slot, move, 3, needs)
        assertTrue("$withUsage vs $fixed", withUsage != fixed)
    }

    @Test fun usageTipsForAFullTeamStayFast() { // M-5: a usage brain on the review team, every slot, within buildFor's 60 ms (BrainPropertyTest)
        val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
        val b = usageBrain()
        reviewTeam1.indices.forEach { i ->
            b.buildFor(reviewTeam1, i)
            val t = (1..3).minOf { ms { b.buildFor(reviewTeam1, i) } } // best of 3: GC pauses
            assertTrue("slot $i: $t ms", t <= 60)
        }
    }
}
