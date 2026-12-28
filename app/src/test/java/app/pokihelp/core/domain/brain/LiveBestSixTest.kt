package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Best 6 and Build around on the bundled ladder, and on the real one where its local file is ([LiveBrainFixture.present]), with the normal budget and one that is over at once (a slow phone).
 * 0.48.0's release build answered with two Fake Out users, two Tailwind setters, a Choice Scarf on Fake Out and no Mega.
 */
class LiveBestSixTest {
    private val anchors = listOf(null, "cameruptmega", "regigigas", "kingambit", "dragapult", "pelipper")

    /** [shown]: a team the player sees; the pool search alone may take a second Tailwind setter for a clear gain ([RULE_MARGIN]). */
    private fun check(label: String, brain: DefaultTeamBrain, t: BestTeam, shown: Boolean = true) {
        println("== $label total=${"%.1f".format(t.score.total)} ${t.score.grade} evals=${t.evaluated} out=${t.timedOut}")
        t.slots.forEach { s -> println("==    ${s.speciesId} @${s.item} ${s.ability} ${s.nature} ${s.sp.hp}/${s.sp.atk}/${s.sp.def}/${s.sp.spa}/${s.sp.spd}/${s.sp.spe}: ${s.moves.joinToString(", ")}") }
        val ms = brain.membersOf(t.slots)
        assertEquals(label, 6, ms.size)
        assertTrue("$label: one Fake Out user", ms.count { Role.FAKE_OUT in it.roles } <= 1)
        assertTrue("$label: one Tailwind setter", ms.count { Role.TAILWIND in it.roles } <= if (shown) 1 else 2)
        assertEquals("$label: a job too many members do", 0, crowdedJobs(ms.map(::limitedJobs)) and if (shown) -1 else TAILWIND_JOB.inv())
        assertEquals("$label: one Mega", 1, ms.count { it.isMega })
        val plan = speedPlan(ms)
        for (s in t.slots) {
            assertEquals("$label: ${s.speciesId}", emptyList<String>(), setProblems(data, s, plan))
            assertEquals("$label: ${s.speciesId} runs a move out of place", emptyList<String?>(), s.moves.filterNotNull().filter { misplacedMove(it, brain.builds.usageOf(s).moveShares[it] ?: 0.0, rainOf(ms), s.item) })
        }
    }

    /** Cold brains by name: the bundled data always, the recorded live ladder where the file is. */
    private fun brains(): List<Pair<String, DefaultTeamBrain>> =
        listOf("bundled" to MetaBrainFixture.newBrain(cache = DuelCache())) + if (LiveBrainFixture.present) listOf("live" to LiveBrainFixture.newBrain()) else emptyList()

    private fun run(budgetMs: Long) = brains().forEach { (name, brain) -> run(name, brain, budgetMs) }

    private fun run(name: String, brain: DefaultTeamBrain, budgetMs: Long) {
        for (a in anchors) {
            val o = BestSixOptions(ownedOnly = false, anchor = a, budgetMs = budgetMs)
            val t = brain.bestSix(o)
            check("$name ${a ?: "best 6"} $budgetMs ms", brain, t)
            t.alternatives.forEachIndexed { i, x -> check("$name ${a ?: "best 6"} $budgetMs ms, other core $i", brain, x) }
            // TeamSearch often wins, so the pool search is read alone too: it answers when the other has no team.
            check("$name ${a ?: "best 6"} $budgetMs ms, pool search", brain, BestSix(brain).run(o, {}, {}), shown = false)
        }
    }

    /** The user's own two Fake Out users stay; no pick brings a third, and the other rules hold. */
    @Test fun lockedMembersMayShareAJobButNoPickJoinsThem() = brains().forEach { (name, brain) ->
        val locked = setOf("incineroar", "rillaboom")
        for (budget in listOf(0L, 1500L)) {
            val o = BestSixOptions(ownedOnly = false, mustInclude = locked, budgetMs = budget)
            for (t in listOf(brain.bestSix(o), BestSix(brain).run(o, {}, {}))) {
                val ms = brain.membersOf(t.slots)
                println("== $name locked $budget ${ms.map { it.name }}")
                assertTrue("both stay: ${ms.map { it.name }}", ms.map { it.slot.speciesId }.containsAll(locked))
                val picks = ms.filter { it.slot.speciesId !in locked }
                assertTrue("no third Fake Out: ${ms.map { it.name }}", picks.none { Role.FAKE_OUT in it.roles })
                assertTrue(ms.count { Role.TAILWIND in it.roles } <= 1)
                assertEquals(1, ms.count { it.isMega })
            }
        }
    }

    @Test fun crowdedJobsAllowsWhatTheUserLocked() {
        val fake = 1
        assertEquals(0, crowdedJobs(listOf(fake, 0, 0)))
        assertEquals(fake, crowdedJobs(listOf(fake, fake, 0)))
        assertEquals(0, crowdedJobs(listOf(fake, fake, 0), fixed = listOf(fake, fake)))
        assertEquals(fake, crowdedJobs(listOf(fake, fake, fake), fixed = listOf(fake, fake)))
        assertEquals("one locked, one picked", fake, crowdedJobs(listOf(fake, fake), fixed = listOf(fake)))
    }

    @Test fun teamsKeepThePlayersRules() = run(1500)
    @Test fun teamsKeepThePlayersRulesWhenTheTimeRunsOut() = run(0)
}
