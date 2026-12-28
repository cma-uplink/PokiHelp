package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Keeps the score honest (owner 2026-12-26): real top tournament teams from the bundled Reg M-D library and a 27-0 ladder team must
 * score clearly higher than plausible but weak teams (six random top-60 usage Pokémon with their usual sets, fixed seed), and most
 * top teams must grade A or better. The score measures team quality against the meta, not checklist boxes.
 */
class ScoreCalibrationTest {
    private fun stats(label: String, xs: List<Double>): Triple<Double, Double, Double> {
        val mean = xs.average()
        println("$label n=${xs.size} mean=${"%.1f".format(mean)} min=${"%.1f".format(xs.min())} max=${"%.1f".format(xs.max())}")
        return Triple(mean, xs.min(), xs.max())
    }

    /** Placings 1-4 of every tournament in the library, legal in this data. */
    private fun topTeams(): List<List<TeamSlot>> = MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.filter { it.placing <= 4 } }
        .map { it.slots }.filter { s -> s.count { it.speciesId != null } == 6 && s.all { it.speciesId == null || it.speciesId in data.speciesById } }

    private fun controlTeams(n: Int): List<List<TeamSlot>> {
        val rng = Random(20261226)
        val pool = MetaBrainFixture.usageFile.doubles!!.pokemon.sortedBy { it.rank }.map { it.base ?: it.id }.distinct()
            .filter { it in MetaBrainFixture.usualSets }.take(60)
        return List(n) {
            val picked = pool.shuffled(rng).distinctBy { data.speciesById.getValue(it).num }.take(6)
            MetaBrainFixture.usualTeam(*picked.toTypedArray())
        }
    }

    /**
     * The user's Top N (owner 2026-12-27): the score must separate top teams from random ones at every list size the app offers, and no
     * worse than it did [before] Pair play.
     */
    @Test fun topTeamsScoreClearlyHigherThanRandomUsageTeamsAtTop20() = calibrate(20, before = 12.2)

    @Test fun topTeamsScoreClearlyHigherThanRandomUsageTeamsAtTop10() = calibrate(10, before = 10.7)

    @Test fun topTeamsScoreClearlyHigherThanRandomUsageTeamsAtTop50() = calibrate(50, before = 12.1)

    private fun calibrate(n: Int, before: Double) {
        val brain = MetaBrainFixture.brainAt(n)
        assertTrue("Top $n has ${brain.threats.size} threats", brain.threats.size == n)
        val t0 = System.nanoTime()
        val top = topTeams()
        val ladder = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
            .let { s -> s.map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it } }
        val topAll = top.map { brain.score(it) }
        val ctlAll = controlTeams(40).map { brain.score(it) }
        val topScores = topAll.map { it.total }
        val ladderScore = brain.score(ladder)
        val control = ctlAll.map { it.total }
        // Per part, top teams' mean points against the control's: which parts separate them at this Top N.
        val parts = topAll.first().parts.map { it.part }
        println(parts.joinToString(" ") { p -> "$p ${"%.1f".format(topAll.map { s -> s.parts.first { it.part == p }.points }.average())}/${"%.1f".format(ctlAll.map { s -> s.parts.first { it.part == p }.points }.average())}" })
        println("== Top $n")
        val (topMean, _, _) = stats("top tournament teams", topScores)
        val (ctlMean, _, _) = stats("random usage teams", control)
        println("27-0 ladder team ${"%.1f".format(ladderScore.total)} ${ladderScore.grade}")
        ladderScore.parts.forEach { p -> println("  ${p.part} ${"%.1f".format(p.points)}/${"%.1f".format(p.max)} ${p.reasons.filter { it.points < 0 }.take(2).joinToString(" | ") { it.text }}") }
        val gradeA = topScores.count { it >= Grade.A.min }
        println("gap ${"%.1f".format(topMean - ctlMean)}; top teams at A or better: $gradeA of ${top.size}; control at A or better: ${control.count { it >= Grade.A.min }} of ${control.size}")
        println("ms ${(System.nanoTime() - t0) / 1_000_000}")
        // Switch loops (guided spec G2): nearly every team has two, so they are shown, not scored (SwitchScore.loopCount).
        val loopsTop = top.map { brain.switches.loopCount(brain.membersOf(it)) }
        val loopsCtl = controlTeams(40).map { brain.switches.loopCount(brain.membersOf(it)) }
        println("switch loops: top ${"%.2f".format(loopsTop.average())} ${loopsTop.groupingBy { it }.eachCount().toSortedMap()} vs control ${"%.2f".format(loopsCtl.average())} ${loopsCtl.groupingBy { it }.eachCount().toSortedMap()}")
        assertTrue("need at least 10 top teams, got ${top.size}", top.size >= 10)
        assertTrue("Top $n: top ${"%.1f".format(topMean)} vs control ${"%.1f".format(ctlMean)}", topMean - ctlMean >= CALIBRATION_MARGIN)
        assertTrue("Top $n: gap ${"%.2f".format(topMean - ctlMean)}, before Pair play $before", topMean - ctlMean >= before - GAP_SLACK)
        assertTrue("Top $n: most top teams grade A or better: $gradeA of ${top.size}", gradeA * 2 > top.size)
        assertTrue("Top $n: 27-0 team ${ladderScore.total} vs control ${"%.1f".format(ctlMean)}", ladderScore.total >= ctlMean + CALIBRATION_MARGIN / 2)
    }

    companion object {
        /** The top teams' mean must beat the control mean by this much: a whole grade band (B 65 to A 75 is 10 points). */
        const val CALIBRATION_MARGIN = 10.0
        /** How far the gap may fall under the one measured before Pair play: room for a new library of teams, not for a weaker score. */
        const val GAP_SLACK = 0.5
    }
}
