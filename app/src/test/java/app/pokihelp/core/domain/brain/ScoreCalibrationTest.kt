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
    private val brain = MetaBrainFixture.brain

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

    @Test fun topTeamsScoreClearlyHigherThanRandomUsageTeams() {
        val t0 = System.nanoTime()
        val top = topTeams()
        val ladder = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
            .let { s -> s.map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it } }
        val topScores = top.map { brain.score(it).total }
        val ladderScore = brain.score(ladder)
        val control = controlTeams(40).map { brain.score(it).total }
        val (topMean, _, _) = stats("top tournament teams", topScores)
        val (ctlMean, _, _) = stats("random usage teams", control)
        println("27-0 ladder team ${"%.1f".format(ladderScore.total)} ${ladderScore.grade}")
        ladderScore.parts.forEach { p -> println("  ${p.part} ${"%.1f".format(p.points)}/${"%.1f".format(p.max)} ${p.reasons.filter { it.points < 0 }.take(2).joinToString(" | ") { it.text }}") }
        val gradeA = topScores.count { it >= Grade.A.min }
        println("top teams at A or better: $gradeA of ${top.size}; control at A or better: ${control.count { it >= Grade.A.min }} of ${control.size}")
        println("ms ${(System.nanoTime() - t0) / 1_000_000}")
        assertTrue("need at least 10 top teams, got ${top.size}", top.size >= 10)
        assertTrue("top ${"%.1f".format(topMean)} vs control ${"%.1f".format(ctlMean)}", topMean - ctlMean >= CALIBRATION_MARGIN)
        assertTrue("most top teams grade A or better: $gradeA of ${top.size}", gradeA * 2 > top.size)
        assertTrue("27-0 team ${ladderScore.total} vs control ${"%.1f".format(ctlMean)}", ladderScore.total >= ctlMean + CALIBRATION_MARGIN / 2)
    }

    companion object {
        /** The top teams' mean must beat the control mean by this much: a whole grade band (B 65 to A 75 is 10 points). */
        const val CALIBRATION_MARGIN = 10.0
    }
}
