package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.meta.DEFAULT_THREATS
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.meta
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.validateTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BrainPropertyTest {
    private val roster = teamRoster(data).sortedBy { it.id }

    /** A legal random team: distinct species numbers and items, learnable moves, own abilities, legal SP. */
    private fun randomTeam(r: Random): List<TeamSlot> {
        val items = ADVISED_ITEMS.sorted().shuffled(r).toMutableList()
        val nums = HashSet<Int>()
        return roster.shuffled(r).filter { nums.add(it.num) }.take(6).map { sp ->
            val moves = sp.learnset.filter { it in data.movesById }.shuffled(r).take(4)
            val sp6 = Stats(r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33))
            TeamSlot(sp.id, abilityIds(sp).random(r), items.removeAt(0), Nature.entries.random(r), legalSp(data, sp6), moves + List(4 - moves.size) { null })
        }
    }

    @Test fun twoHundredRandomLegalTeams() {
        val b = brain()
        val r = Random(7)
        repeat(200) { n ->
            val slots = randomTeam(r)
            assertTrue(validateTeam(Team("t", "T", slots), data).filter { it.slot == null }.isEmpty())
            val s = b.score(slots)
            assertTrue("team $n total ${s.total}", s.total in 0.0..100.0)
            assertEquals(6, s.filled)
            assertEquals(Grade.entries.first { s.total >= it.min }, s.grade)
            s.parts.forEach { assertTrue("team $n ${it.part}", it.reasons.isNotEmpty()) }
            b.checklist(slots).forEach { c -> assertTrue(c.fixes.size <= 3); c.fixes.forEach { assertTrue(it.reason.text.isNotBlank()) } }
            if (n % 40 == 0) {
                val partial = slots.take(4) + List(2) { TeamSlot() }
                val g = b.fillGaps(partial, limit = 3)
                (g.owned + g.notOwned).forEach { assertTrue("team $n ${it.candidate.speciesId}", it.reasons.size in 1..3) }
                val a = b.buildFor(slots, n % 6)
                assertTrue(a.moves.all { it.reasons.isNotEmpty() })
                assertTrue(a.items.suggested.all { it.reasons.isNotEmpty() })
                val w = b.weakness(slots, "Ground")
                (w.fixes.resisters + w.fixes.swaps.map { it.incoming }).forEach { assertTrue(it.reasons.size in 1..3) }
            }
        }
    }

    /** Spec 5.13 JVM limits, measured after a warm-up call; the first-use precompute is measured cold. */
    @Test fun performanceTargets() = performance(DEFAULT_THREATS)
    @Test fun performanceTargetsAtThirtyThreats() = performance(30)

    private fun performance(threats: Int) {
        // CPU time of this thread, not wall clock: parallel builds and slow CI runners must not fail the limits.
        val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
        val owned = teamRoster(data).map { OwnedEntry(it.id) }
        val b = DefaultTeamBrain(BrainContext(data, true, owned, meta, threatCount = threats))
        val pre = ms { b.strongPicks(10); b.ownedPool.forEach { b.member(it.candidate.slot) } }
        println("precompute at $threats threats: $pre ms")
        // Cold (JIT not warm): generous; the warm limits below hold the spec.
        assertTrue("precompute at $threats threats $pre ms", pre <= 4000)
        val half = sun.take(4) + List(2) { TeamSlot() }
        fun warm(limit: Long, label: String, f: () -> Unit) { f(); val t = (1..3).minOf { ms(f) }; assertTrue("$label at $threats threats $t ms", t <= limit) } // best of 3: GC pauses
        warm(6, "score") { b.score(sun) }
        warm(60, "checklist") { b.checklist(half) }
        warm(60, "itemsFor") { b.itemsFor(sun, 2) }
        warm(60, "buildFor") { b.buildFor(sun, 2) }
        warm(450, "fillGaps") { b.fillGaps(half) }
        warm(360, "weakness") { b.weakness(sun, "Ground") }
        warm(150, "bringFour") { b.bringFour(sun, meta[1].slots) }
        warm(900, "metaCheck") { b.metaCheck(sun) }
    }
}
