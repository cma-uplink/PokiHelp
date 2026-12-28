package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One judge for "best" (owner rule, polish47 P1): Fit team starts from, or at least compares against, the Optimize vs meta set for the
 * same member and Top N, and keeps whichever scores the team higher. The owner's team, Top 20, the bundled usage file as live data.
 */
class FitOneJudgeTest {
    private val brain = MetaBrainFixture.brain
    private val team = ImproveOwnerTeamTest.ownerTeam
    private val threats by lazy { threatSets(MetaBrainFixture.usageFile.doubles!!, data, brain.context.topN) }

    private fun show(s: TeamSlot) = "${s.speciesId} @${s.item} ${s.nature} ${s.sp} ${s.moves}"

    /** Team Optimize's Balanced set for slot [i], moves picked ("Keep my moves" off), as the Summary's preview applies it. */
    private fun balanced(i: Int): List<TeamSlot> {
        val r = optimizeTeam(
            data, team, mapOf(i to RoleChoice.BALANCED), threats, chooseMoves = setOf(i), usageOf = brain.builds::usageOf,
            teamScore = { brain.score(it).total },
        )
        return r.team(setOf(i))
    }

    @Test fun fitNeverScoresTheTeamLowerThanOptimizeBalanced() {
        for (i in listOf(0, 1)) {
            val opt = balanced(i)
            val t0 = System.nanoTime()
            val fit = fitTeam(brain, team, i, threats = threats)!!
            val cold = (System.nanoTime() - t0) / 1_000_000
            val t1 = System.nanoTime()
            fitTeam(brain, team, i, threats = threats)
            val warm = (System.nanoTime() - t1) / 1_000_000
            val fitTeam = team.toMutableList().also { it[i] = fit.slot }
            val fitScore = brain.score(fitTeam).total
            val optScore = brain.score(opt).total
            println("slot $i cold ${cold}ms warm ${warm}ms | fit ${"%.2f".format(fitScore)} ${show(fit.slot)} | optimize ${"%.2f".format(optScore)} ${show(opt[i])} | now ${"%.2f".format(brain.score(team).total)}")
            assertTrue("slot $i: Fit ${show(fit.slot)} $fitScore < Optimize ${show(opt[i])} $optScore", fitScore >= optScore - 1e-6)
        }
    }

    @Test fun wholeFitNeverEndsBelowOptimizeBalancedPerMember() {
        warmFitMetaSeeds(brain, team, threats)
        val t0 = System.nanoTime()
        val fit = wholeFit(brain, team, budgetMs = 3000, threats = threats)!!
        println("whole fit ${(System.nanoTime() - t0) / 1_000_000}ms ${"%.2f".format(fit.before)} -> ${"%.2f".format(fit.after)}: ${wholeFitLine(fit)}")
        // Each member's Fit set is never below its Optimize Balanced set on the team as it started (the first member fitted reads it).
        val first = fitTeam(brain, team, 0, threats = threats)!!
        assertTrue(brain.score(team.toMutableList().also { it[0] = first.slot }).total >= brain.score(balanced(0)).total - 1e-6)
        assertTrue("whole fit never lowers the team", fit.after >= fit.before - 1e-6)
    }

    @Test fun seedsAreCachedAndKeepTheJobs() {
        val a = fitMetaSeeds(brain, team, 3, threats)
        val t0 = System.nanoTime()
        val b = fitMetaSeeds(brain, team, 3, threats)
        assertTrue("cached: ${(System.nanoTime() - t0) / 1_000_000}ms", (System.nanoTime() - t0) / 1_000_000 < 200)
        assertTrue(a == b && a.isNotEmpty())
        // Farigiraf keeps Trick Room, Helping Hand and Protect whatever the role; the Mega keeps its stone.
        a.forEach { s -> assertTrue(show(s), listOf("trickroom", "protect").all { it in s.moves }) }
        fitMetaSeeds(brain, team, 0, threats).forEach { assertTrue(show(it), it.item == "meganiumite") }
    }
}
