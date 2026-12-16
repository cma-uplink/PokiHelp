package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.feature.teams.ThreatLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every offered fix is tried again here from scratch: it must solve what it claims and leave nothing worse (spec 3). */
class FixItTest {
    private val data = RealData.data
    private val owned = listOf("amoonguss", "indeedeef", "tyranitar", "talonflame", "dragonite").map { OwnedEntry(it) }
    private val brain = BrainFactory.create(BrainContext(data, true, owned, emptyList()))
    private val foes = Foes.Top(listOf("sneasler", "dragonite", "kingambit", "pelipper", "sinistcha"))

    private fun check(problem: Problem, slots: List<TeamSlot>, expectAny: Boolean = true): List<FixOption> {
        val input = pageInput(slots, brain = brain, foes = foes)
        val before = settledAnalysis(input)
        val options = fixOptions(problem, input, input.slots)
        if (expectAny) assertTrue("$problem: nothing offered", options.isNotEmpty())
        options.forEach { o ->
            val after = settledAnalysis(input.copy(slots = o.team.slots))
            assertTrue("${o.title} doesn't solve $problem", solves(problem, before, after))
            assertFalse("${o.title} makes the team worse", worse(before, after))
            assertTrue("${o.title} lowers the grade", after.summary!!.score!!.total >= before.summary!!.score!!.total - 1e-9)
            val unanswered = { a: TeamAnalysis -> a.threats!!.rows.count { it.level == ThreatLevel.DANGER } }
            assertTrue("${o.title} leaves more foes unanswered", unanswered(after) <= unanswered(before))
            assertEquals(compareAnalyses(before, after).filter { it.good }.take(2).toSet(), o.solves.toSet()) // what it says is what a fresh analysis says
            assertEquals(o.notOwned, o.fix is Fix.AddPokemon && !o.fix.suggestion.candidate.owned)
        }
        assertEquals(options.map { it.group }.sorted(), options.map { it.group }) // the team first, then owned, then not owned
        return options
    }

    @Test fun aMissingJobIsAddedAndSaysSoFirst() {
        val options = check(Problem.Job(JobKind.REDIRECTION), handTeam)
        assertTrue(options.all { it.solves.first().key == "job:REDIRECTION" })
        assertTrue(options.any { it.group == 1 }) // Amoonguss or Indeedee from My Pokémon
    }

    @Test fun aGapGetsAMoveOrAPokemonThatHitsIt() {
        val options = check(Problem.Gap("Normal"), handTeam)
        assertTrue(options.any { it.fix is Fix.AddMove })
    }

    @Test fun anOpenTypeIsCovered() { check(Problem.OpenType("Fighting"), handTeam) }

    @Test fun anEmptySlotTakesThePokemon() {
        val options = check(Problem.Job(JobKind.SPEED), handTeam.take(2).map { it } + listOf(TeamSlot("kingambit", "defiant", moves = listOf("suckerpunch", "ironhead", null, null))))
        assertTrue(options.filter { it.fix is Fix.AddPokemon }.all { (it.fix as Fix.AddPokemon).replaceSlot == null })
    }

    @Test fun foesWithoutTwoAnswersGetAnswers() {
        val input = pageInput(handTeam, brain = brain, foes = foes)
        val rows = settledAnalysis(input).threats!!.rows.filter { it.level != ThreatLevel.HANDLED }
        rows.take(2).forEach { check(threatProblem(it), handTeam, expectAny = false) }
    }

    @Test fun noBrainNoFixes() = assertTrue(fixOptions(Problem.Gap("Normal"), pageInput(), pageInput().slots).isEmpty())

    @Test fun buttonsSayWhatTheyFind() {
        assertEquals("Ways to add speed control", Problem.Job(JobKind.SPEED).button)
        assertEquals("Answers to Sneasler", Problem.Threat("sneasler", "Sneasler", 0).button)
        assertEquals("Ways to cover Fighting", Problem.OpenType("Fighting").button)
        assertEquals("Ways to hit Normal hard", Problem.Gap("Normal").button)
    }
}
