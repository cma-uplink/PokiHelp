package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Spec 9.5, an engine check only (the app never argues from popularity): real top tournament teams must score clearly above
 * random legal teams on the blueprint of their own plan. The random teams get the engine's own builds, so sets alone can't
 * explain the gap.
 */
class ChecklistBenchmarkTest {
    private val file = GameJson.decodeFromString(TournamentFile.serializer(), File("src/main/assets/meta/tournaments.json").readText())
    private val brain = DefaultTeamBrain(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }))
    private val real = file.tournaments.flatMap { it.teams }.map { t -> t.slots.mapNotNull { memberFacts(data, it) } }.filter { it.size == 6 }

    /** The plan a team plays, read from what it holds: its weather setter, then Trick Room, then Tailwind. */
    private fun planOf(team: List<Member>): TeamPlan = team.firstNotNullOfOrNull { m -> FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it.weather } }?.let { w -> TeamPlan.entries.first { it.weather == w } }
        ?: if (team.any { Role.TRICK_ROOM in it.roles }) TeamPlan.TRICK_ROOM else if (team.any { Role.TAILWIND in it.roles }) TeamPlan.TAILWIND else TeamPlan.OVERALL

    private fun randomTeam(r: Random): List<Member> {
        val nums = HashSet<Int>()
        return teamRoster(data).shuffled(r).filter { nums.add(it.num) }.take(6).mapNotNull { brain.member(brain.proposed(it)) }
    }

    @Test fun realTopTeamsBeatRandomTeamsOnTheChecklist() {
        val r = Random(42)
        var wins = 0
        val gaps = ArrayList<Double>()
        val scores = ArrayList<Double>()
        for (team in real) {
            val judge = brain.judge(planOf(team))
            val mine = judge.fit(team)
            val other = (1..3).map { judge.fit(randomTeam(r)) }.average()
            scores += mine
            gaps += mine - other
            if (mine > other) wins++
        }
        val share = wins.toDouble() / real.size
        println("CHECKLIST real teams ${real.size}: mean fit %.1f, %.0f%% beat random teams, mean gap %.1f".format(scores.average(), share * 100, gaps.average()))
        assertTrue("only ${share * 100}% of real teams beat random ones", share >= 0.8)
        assertTrue("gap ${gaps.average()}", gaps.average() >= 15)
    }
}
