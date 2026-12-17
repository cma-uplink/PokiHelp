package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatList
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.BrainFixtures
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The team page's analysis (the path AnalysisRunner takes, all six tabs) against the real ladder list at 20 and 30 threats.
 * CPU time of this thread. Limits are the plan's PC limits: a cold full run 1,500 ms, a one-member edit on a warm cache 100 ms per
 * tab part on average. A miss is fixed in the cost of the work, never by raising these.
 */
class ThreatCountSpeedTest {
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
    private fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }

    private fun check(count: Int) {
        val data = RealData.data
        val ids = threatList(ThreatSettings(count), true, data, usage, null, null) { emptyList() }.ids
        val brain = DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, threatCount = count))
        val foes = Foes.Top(ids, usage.label, usage.doubles)
        val input = pageInput(brain = brain, foes = foes)
        val edited = pageInput(handTeamWith(0) { it.copy(moves = listOf("earthquake", "dragonclaw", "rockslide", "icebeam")) }, brain = brain, foes = foes)
        fun all(i: AnalysisInput, cache: AnalysisCache) = TeamTab.entries.forEach { analysisPart(it, i, cache) {} }
        repeat(2) { all(input, AnalysisCache()) } // JIT warm-up, cold caches
        val cold = ms { all(input, AnalysisCache()) }
        val cache = AnalysisCache().also { all(input, it) }
        val edit = ms { all(edited, cache) }
        println("analysis at $count threats: cold $cold ms, one-member edit $edit ms")
        assertTrue("cold analysis at $count threats $cold ms", cold <= 1_500)
        assertTrue("edit analysis at $count threats $edit ms", edit <= 100 * TeamTab.entries.size)
    }

    @Test(timeout = 120_000) fun twentyThreats() = check(20)
    @Test(timeout = 120_000) fun thirtyThreats() = check(30)
}
