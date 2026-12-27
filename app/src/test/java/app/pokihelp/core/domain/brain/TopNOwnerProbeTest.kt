package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's question (2026-12-27): "is the best 6 and targeted around a mon and expect of my team goes against the whole top 50 meta?"
 * The owner's Trick Room team (Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran with Air Balloon, Swampert) at Top 20 and Top
 * 50: score, Improve team's top suggestion, Build around Meganium, Check gaps and the game plan, each on a cold brain (its own duel cache)
 * with its desktop time printed. The asserts are the scope: every surface reads the same N.
 */
class TopNOwnerProbeTest {
    private val team = OptimizeFixtures.ownerTeam

    private inline fun <T> timed(label: String, block: () -> T): T {
        val t0 = System.nanoTime()
        val r = block()
        println("  [$label ${(System.nanoTime() - t0) / 1_000_000} ms]")
        return r
    }

    private fun probe(n: Int) {
        println("==== Top $n")
        val owned = team.map { OwnedEntry(it.speciesId!!) }
        val b = timed("brain + threats") { MetaBrainFixture.newBrain(owned, topN = n, cache = DuelCache()).also { it.threats.size } }
        assertTrue(b.threats.size == n)
        val s = timed("score") { b.score(team) }
        println("score ${"%.1f".format(s.total)} ${s.grade}; threats part ${s.parts.first { it.part == Part.THREATS }.let { "%.1f/%.1f".format(it.points, it.max) }}")
        val r = timed("improve") { improveTeam(b, team, emptySet(), null) {} }
        println("improve ${"%.1f".format(r.before)} -> ${"%.1f".format(r.after)} timedOut=${r.timedOut} duels=${b.duels.misses}")
        (r.changes + r.options).forEach { c -> println("  ${c.who}: ${c.from} -> ${c.to} (${"%+.1f".format(c.gain)}) ${c.source ?: ""}"); c.reason.lines().forEach { println("     $it") } }
        r.verdict?.let { println("  verdict: $it") }
        println("  ${heldBackLine(r.heldBack, r.changes.isEmpty())}")
        val c1 = DuelCache()
        val fresh = MetaBrainFixture.newBrain(topN = n, cache = c1)
        val best = timed("build around Meganium") { fresh.bestSix(BestSixOptions(ownedOnly = false, anchor = "meganiummega")) }
        println("build around Meganium: ${best.slots.map { it.speciesId }} ${"%.1f".format(best.score.total)} evaluated=${best.evaluated} timedOut=${best.timedOut} duels=${c1.misses}")
        best.members.forEach { p -> println("   ${p.candidate.slot.speciesId} ${p.candidate.slot.item}: ${(p.anchorReasons + p.reasons).joinToString(" | ") { it.text }}") }
        val c2 = DuelCache()
        val fresh2 = MetaBrainFixture.newBrain(topN = n, cache = c2)
        val six = timed("best 6") { fresh2.bestSix(BestSixOptions(ownedOnly = false)) }
        println("best 6: ${six.slots.map { it.speciesId }} ${"%.1f".format(six.score.total)} evaluated=${six.evaluated} timedOut=${six.timedOut} duels=${c2.misses}")
        // The same Best 6 again on the warm cache: a second run, or a run after switching N, reuses every duel already worked out.
        val warm = timed("best 6, warm duel cache") { MetaBrainFixture.newBrain(topN = n, cache = c2).bestSix(BestSixOptions(ownedOnly = false)) }
        println("best 6 warm: duels=${c2.misses} same=${warm.slots == six.slots}")
        val gaps = timed("check gaps") { checkGaps(b, team) }
        gaps.gaps.forEach { g -> println("  gap ${g.title} (${"%.1f".format(g.severity)}): ${g.fixes.take(2).joinToString(" | ") { it.line }}"); g.why?.let { println("     $it") } }
        val plan = timed("game plan") { gamePlan(b, team) }
        plan?.let { println("plan ${it.style}: ${it.winCondition}"); it.winDetail.forEach { d -> println("   $d") } }
    }

    @Test fun ownerTeamAtTop20AndTop50() {
        // JIT warm-up, not measured: the first Best 6 in a JVM pays class loading and compilation.
        MetaBrainFixture.newBrain(topN = 30, cache = DuelCache()).bestSix(BestSixOptions(ownedOnly = false))
        probe(20); probe(50)
    }
}
