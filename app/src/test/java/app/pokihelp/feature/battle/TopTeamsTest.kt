package app.pokihelp.feature.battle

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.meta.tourFoe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 2, item 2: the team against the top 20 tournament teams. */
class TopTeamsTest {
    private val data = BrainFixtures.data
    private val file by lazy { parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()) }

    @Test fun theTopTwentyAreNamedOrderedAndOpenInThePlanner() {
        val tops = topTournamentTeams(file, data)
        assertEquals(TOP_TEAMS, tops.size)
        tops.forEach { t ->
            assertTrue(t.team.name, Regex("^\\d+(st|nd|rd|th) · .+").matches(t.team.name))
            assertTrue(usableMetaTeam(t.team, data))
            // The key opens the same team in the planner.
            assertEquals(t.team.slots, tourFoe(file, t.foeKey)!!.slots)
        }
        assertEquals(tops.size, tops.map { it.foeKey }.distinct().size)
        // The brain's own pick (its usable teams) leads the list in the same order.
        val brain = brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }.map { it.name }
        assertEquals(brain, tops.take(brain.size).map { it.team.name })
    }

    @Test fun noFileOrASampleFileHasNoTopTeams() {
        assertTrue(topTournamentTeams(null, data).isEmpty())
        assertTrue(topTournamentTeams(file.copy(label = "Sample"), data).isEmpty())
        assertEquals(5, topTournamentTeams(file, data, n = 5).size)
        // Without them, the check runs on the brain's sample teams, opened by index.
        val sample = teamsToCheck(null, BrainFixtures.brain())
        assertEquals(BrainFixtures.meta.map { it.name }, sample.map { it.team.name })
        assertTrue(sample.all { it.foeKey == null })
        assertEquals(TOP_TEAMS, teamsToCheck(file, BrainFixtures.brain()).size)
    }

    @Test fun guessedFoeFillsABareSpecies() {
        val brain = BrainFixtures.brain()
        val given = BrainFixtures.mon("farigiraf", "trickroom", ability = "armortail")
        assertEquals(given, guessedFoe(brain, given))
        // In a sample team: its build there.
        val bare = TeamSlot(speciesId = "farigiraf", ability = "cudchew")
        val sampleBuild = BrainFixtures.meta.flatMap { it.slots }.first { it.speciesId == "farigiraf" }
        assertEquals(sampleBuild.moves, guessedFoe(brain, bare).moves)
        // Nowhere to read from: the picked default ability is dropped, so a possible blocker reads as possible.
        assertNull(guessedFoe(BrainFixtures.brain(withMeta = false), bare).ability)
        // Usage only: its most used ability and moves.
        val sylveon = guessedFoe(BrainFixtures.usageBrain(), TeamSlot(speciesId = "sylveon", ability = "cutecharm"))
        assertNotNull(sylveon.ability)
        assertTrue(sylveon.moves.any { it != null })
    }

    @Test fun aTopMatchupAgreesWithTheBrainsMetaCheck() {
        val brain = BrainFixtures.brain()
        val mine = BrainFixtures.reviewTeam1
        val engine = brain.metaCheck(mine)
        val ours = topMatchups(data, brain, mine, BrainFixtures.meta.map { TopTeam(it, null) })
        assertEquals(engine.size, ours.size)
        engine.zip(ours).forEach { (e, o) ->
            assertEquals(e.team.name, e.verdict, o.verdict)
            assertEquals(e.team.name, e.value, o.value, 1e-9)
            assertEquals(e.plan.bring, o.plan.bring)
            // Worst news first when the verdict is not Good.
            if (o.verdict != MatchVerdict.GOOD && o.reasons.isNotEmpty()) assertTrue(o.reasons.first().tone != Tone.GOOD || o.reasons.all { it.tone != Tone.BAD && it.tone != Tone.WARN })
            o.reasons.firstOrNull { it.key == "top:none" }?.let { assertTrue(it.text, it.text.startsWith("Nothing in your 4 beats ")) }
        }
    }

    @Test fun leadAndBackLines() {
        val mine = sixSlots(BrainFixtures.reviewTeam1)
        val plan = BringPlan(listOf(0, 1, 2, 3), listOf(0, 3), listOf(1, 2), 0.0, emptyList(), emptyList(), emptyList())
        assertEquals("Lead Incineroar and Talonflame" to "Back Garchomp and Kingambit", leadBackLines(data, plan, mine))
        assertEquals("Lead Incineroar" to null, leadBackLines(data, plan.copy(lead = listOf(0), back = emptyList()), mine))
    }

    @Test fun worstValueFirstWithinAVerdict() {
        val plan = BringPlan(emptyList(), emptyList(), emptyList(), 0.0, emptyList(), emptyList(), emptyList())
        fun m(i: Int, v: MatchVerdict, value: Double) = app.pokihelp.core.domain.brain.MetaMatchup(i, app.pokihelp.core.data.sample.MetaTeam("t$i", emptyList()), v, value, emptyList(), plan)
        val list = listOf(m(0, MatchVerdict.EVEN, 0.6), m(1, MatchVerdict.BAD, 0.4), m(2, MatchVerdict.EVEN, 0.5), m(3, MatchVerdict.BAD, 0.1))
        assertEquals(listOf(3, 1, 2, 0), sortedMatchups(list).map { it.index })
    }

    @Test fun theScreensPlaceTheNewParts() {
        fun code(name: String) = File("src/main/java/app/pokihelp/feature/battle/$name").readText()
        for (piece in listOf("BringLines(", "leadBackLines(", "topIntro(", "onPlanFoe(")) assertTrue("MetaCheckScreen lost $piece", piece in code("MetaCheckScreen.kt"))
        for (piece in listOf("Paste their team", "theirTeamFromText(", "Battle notes", "state.notes")) assertTrue("PlannerScreen lost $piece", piece in code("PlannerScreen.kt"))
        for (piece in listOf("gradeRows(", "gapRows(", "threatRows(", "speedRows(", "GradeSquare(", "Team A", "Team B")) assertTrue("CompareTeamsScreen lost $piece", piece in code("CompareTeamsScreen.kt"))
    }

    @Test fun theIntroSaysHowManyAndWhichFour() =
        assertEquals("How your team does against the top 20 tournament teams from Limitless, worst first. Each card says which 4 to bring.", topIntro(20, 4))
}
