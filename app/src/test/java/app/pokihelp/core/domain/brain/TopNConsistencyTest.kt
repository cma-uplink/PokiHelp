package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.feature.teams.brainui.brainThreatsLabel
import app.pokihelp.feature.teams.brainui.gradedAgainst
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

/**
 * One Top N everywhere (owner 2026-12-27: "is the best 6 … against the whole top 50?"): the app's wiring, one stored count feeding both
 * the Threats tab's list (MetaRepository.topThreats) and the BrainHub. Changing it moves every surface together: the Summary's Threats
 * row list, the team score's threat lines, Improve's verdict and held-back lines, Check gaps, the game plan and the source labels all
 * read the same N from the same source (the bundled Smogon file here, offline).
 */
class TopNConsistencyTest {
    private val team = OptimizeFixtures.ownerTeam

    /** Every "top X" / "top-X" a line says; each X must be [n]. */
    private fun tops(text: String): List<Int> = Regex("""top[ -](\d+)""").findAll(text).map { it.groupValues[1].toInt() }.toList()

    @Test fun changingTopNMovesEverySurfaceTogether() = runBlocking {
        val dir = kotlin.io.path.createTempDirectory("topn").toFile()
        try {
            val meta = MetaRepository(
                bundled = { n -> if (n == "usage.json" || n == "tournaments.json") File("src/main/assets/meta/$n").readText() else throw FileNotFoundException(n) },
                dir = dir, fetcher = { null }, baseUrl = "https://example.test/data",
            ).apply { load() }
            val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }
            val count = MutableStateFlow(20) // Preferences.teamFoeCount
            val hub = BrainHub(
                flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), meta.brainMetaTeams(samples),
                threats = { d, doubles, n -> meta.brainThreats(d, doubles, samples, n) }, foeCount = count,
            )
            for (n in listOf(20, 50, 10)) {
                count.value = n
                val brain = hub.brains(data).first { it.context.topN == n } as DefaultTeamBrain
                // The Summary's Threats row and the Threats tab: the same list, the same source.
                val tab = meta.topThreats(true, data, samples, n)
                assertEquals("Threats tab size at $n", n, tab.ids.size)
                assertEquals("brain threats at $n", n, brain.threats.size)
                val src = brain.threatSource
                assertEquals("Smogon", tab.label)
                assertEquals("Threats, Smogon top $n", brainThreatsLabel(src))
                assertTrue(gradedAgainst(src).startsWith("Graded against Smogon"))
                // The team score: one Meta threats line per threat of the N.
                val score = brain.score(team)
                assertEquals(n, score.parts.first { it.part == Part.THREATS }.reasons.count { it.key.startsWith("threat:") })
                // Improve: every "top X" in its verdict, held-back line, reasons and options is N.
                val r = improveTeam(brain, team, emptySet(), null) {}
                val words = listOfNotNull(r.verdict, heldBackLine(r.heldBack, r.changes.isEmpty())) + (r.changes + r.options).map { it.reason }
                words.flatMap(::tops).forEach { assertEquals("Improve at $n: $words", n, it) }
                // Check gaps: a threat gap names one of the N.
                val names = brain.threats.map { it.name }.toSet()
                checkGaps(brain, team).gaps.filter { it.key.startsWith("threat") }.forEach { g -> assertTrue("${g.title} at $n", names.any { it in g.title }) }
                // The game plan counts the N.
                val plan = gamePlan(brain, team)!!
                assertEquals(n, plan.threats)
                (listOf(plan.winCondition) + plan.winDetail).flatMap(::tops).forEach { assertEquals("game plan at $n", n, it) }
                println("Top $n: score ${"%.1f".format(score.total)} · ${plan.winCondition} · ${r.verdict ?: r.changes.firstOrNull()?.to}")
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
