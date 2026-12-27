package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The switch-in model on the owner's team (Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran with Air Balloon, Swampert) against
 * the bundled usage file's top threats, as the app builds them; plus the run time a search would pay.
 */
class SwitchInsOwnerTest {
    private val b = MetaBrainFixture.brain

    @Test fun ownerTeamAgainstTheTop20ReadsAsAPlayerWould() {
        val r = switchIns(b, ownerSwampert)
        println("Owner team vs top 20: ${switchInsSummary(r)} · coverage ${"%.2f".format(r.coverage)} · beats ${"%.2f".format(r.beatShare)}")
        r.byThreat.forEach { g ->
            println("  ${threatSwitchHeader(g)} (weight ${"%.2f".format(g.threat.weight)}; attacks ${g.threat.attacks.joinToString { it.name }})")
            val lines = switchThreatLines(b.data, g)
            lines.forEach { println("    $it") }
            // One line per attack and outcome: no line twice, every threatened member named.
            assertTrue(lines.distinct().size == lines.size && lines.size <= g.cases.size)
            g.cases.forEach { c -> assertTrue(c.threatened.name, lines.any { it.contains(c.threatened.name) && it.contains(c.attack.name) }) }
        }
        r.synergies.forEach { println("  " + spreadSynergyLine(b.data, it)) }
        assertTrue(r.cases.isNotEmpty())
        assertTrue(r.coverage in 0.0..1.0)
        // Every attack named is one its players run.
        r.cases.forEach { c -> assertTrue("${c.attack.id} live for ${c.threat.member.id}", liveMove(b, c.threat.member, c.attack.id)) }
        // Air Balloon Heatran is read as immune once against any Ground attack that would 2HKO it with the balloon gone.
        r.cases.filter { it.threatened.id == "heatran" && it.attack.type == "Ground" }.forEach { assertTrue(it.selfBalloon) }
        // A slow pivot keeps the Trick Room plan; Meganium (base 80) is not slow.
        r.cases.flatMap { it.pivots }.forEach { p -> assertTrue(p.keepsSpeedPlan == p.member.slow) }
        // No pivot takes more than the safe share.
        r.cases.flatMap { it.pivots }.forEach { p -> assertTrue("${p.member.id} ${p.taken}", p.taken <= SAFE_SWITCH_TAKEN) }
    }

    @Test fun sixMembersAgainstFiftyThreatsIsFast() {
        val team = b.membersOf(ownerSwampert)
        // The brain's own threat list stops at its scored 20; the top 50 usual sets of the bundled usage file stand in for a top 50.
        val top = MetaBrainFixture.usualSets.values.take(50).mapNotNull(b::member)
        val threats = top.mapIndexed { k, m -> SwitchThreat(m, switchRankWeight(k, top.size), liveAttacks(b, m)) }
        assertTrue(threats.size >= 45)
        val model = SwitchInModel(b.data, b.doubles)
        // One warm-up on another model so class loading and the calc's JIT are not timed.
        SwitchInModel(b.data, b.doubles).report(team, threats)
        val t0 = System.nanoTime()
        val cold = model.report(team, threats)
        val coldMs = (System.nanoTime() - t0) / 1e6
        val t1 = System.nanoTime()
        model.report(team, threats)
        val warmMs = (System.nanoTime() - t1) / 1e6
        println("Switch-ins 6 vs ${threats.size} threats: fresh model ${"%.1f".format(coldMs)} ms, cached ${"%.1f".format(warmMs)} ms, ${cold.cases.size} cases")
        // Where the fresh time goes: every live attack into every member alone, and the duels alone.
        val t4 = System.nanoTime()
        val noDuels = SwitchInModel(b.data, b.doubles).coverage(team, threats)
        val coverageMs = (System.nanoTime() - t4) / 1e6
        println("  coverage only (no duels), fresh model ${"%.1f".format(coverageMs)} ms: ${"%.2f".format(noDuels)} (with duels ${"%.2f".format(cold.coverage)})")
        assertTrue("coverage only $coverageMs ms", coverageMs < 300) // 69 ms measured alone
        val hm = SwitchInModel(b.data, b.doubles)
        val t2 = System.nanoTime()
        threats.forEach { th -> th.attacks.forEach { mv -> team.forEach { hm.hit(th.member, it, mv) } } }
        val hitsMs = (System.nanoTime() - t2) / 1e6
        val t3 = System.nanoTime()
        threats.forEach { th -> team.forEach { duel(b.data, it, th.member, b.doubles) } }
        val duelsMs = (System.nanoTime() - t3) / 1e6
        println("  all hits ${"%.1f".format(hitsMs)} ms, all ${threats.size * team.size} duels ${"%.1f".format(duelsMs)} ms")
        assertTrue("fresh $coldMs ms", coldMs < 500) // 146 ms measured alone; the bounds leave room for a machine running other builds
        assertTrue("cached $warmMs ms", warmMs < 50)
    }

    companion object {
        /** The owner's six with Swampert in Primarina's place (the switch-in brief, 2026-12-27). */
        val ownerSwampert = ImproveOwnerTeamTest.ownerTeam.toMutableList().also {
            it[5] = BrainFixtures.mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", item = "sitrusberry", nature = Nature.ADAMANT, sp = Stats(32, 32, 2, 0, 0, 0), ability = "torrent")
        }.toList()
    }
}
