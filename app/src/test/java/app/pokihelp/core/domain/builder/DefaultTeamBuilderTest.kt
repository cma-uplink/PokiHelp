package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.feature.builder.BuilderSamples
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The builder over the brain: every engine is asked as it is, and no answer gets past the request's rules. */
class DefaultTeamBuilderTest {
    private val brain: DefaultTeamBrain = BrainFixtures.usageBrain()
    private val s = BuilderSamples
    private val request = BuilderRequest(BuilderTask.BETTER, s.team)
    private fun species(slots: List<TeamSlot>) = slots.map { it.speciesId }

    /** A guard that keeps [id] on the team. */
    private fun keeps(id: String): (DefaultTeamBrain, BuilderRequest, List<TeamSlot>) -> Boolean = { _, r, next -> r.slots.none { it.speciesId == id } || id in species(next) }

    @Test fun `each question goes to its own engine with this brain`() {
        val asked = ArrayList<String>()
        fun note(b: DefaultTeamBrain, what: String) { assertTrue(b === brain); asked += what }
        val b = DefaultTeamBuilder(
            brain,
            checks = { x, _ -> note(x, "check"); s.conflict },
            improves = { x, r, _, _ -> note(x, "improve"); s.result.copy(request = r) },
            chooses = { x, _, place, _ -> note(x, "choose $place"); s.choice },
            owns = { x, _, id, place, _ -> note(x, "own $id $place"); s.risky },
            steps = { x, r, step, _ -> note(x, "step $step"); StepView(step, r.slots) },
            finishes = { x, _, _, _ -> note(x, "finish"); s.teams },
            fits = { _, _, _ -> true }, // the made-up answers are not about this team
        )
        assertEquals(s.conflict, b.check(request))
        assertEquals(s.result.changes, b.improve(request).changes)
        assertEquals(s.choice, b.choose(request, 3))
        assertEquals(s.risky, b.ownChoice(request, "sylveon", 5))
        assertEquals(BuildStep.SPEED, b.step(request, BuildStep.SPEED).step)
        assertEquals(2, b.finish(request).teams.size)
        assertEquals(listOf("check", "improve", "choose 3", "own sylveon 5", "step SPEED", "finish"), asked)
    }

    @Test fun `the score of ticked changes is the brain's own`() {
        val changes = listOf(s.item, s.points)
        assertEquals(brain.score(applyChanges(s.team, changes)).total, DefaultTeamBuilder(brain).scoreOf(s.team, changes).total, 0.0)
    }

    @Test fun `a change that breaks the request goes and the rest is scored again`() {
        val b = DefaultTeamBuilder(brain, improves = { _, r, _, _ -> s.result.copy(request = r, choice = s.choice) }, fits = keeps("rillaboom"))
        val r = b.improve(request)
        assertEquals(listOf(s.item, s.points), r.changes)
        assertEquals(brain.score(applyChanges(s.team, r.changes)).total, r.after.total, 0.0)
        assertTrue("lines about all of them together go too", r.gains.isEmpty() && r.costs.isEmpty())
        assertEquals("only the pick that keeps it is left", listOf("rillaboom"), (listOfNotNull(r.choice!!.best) + r.choice!!.alsoGood).map { it.speciesId })
        assertEquals("changes that fit stay", listOf<Change>(s.more), r.more)
    }

    @Test fun `with nothing left the score is the old one`() {
        val r = DefaultTeamBuilder(brain, improves = { _, r, _, _ -> s.result.copy(request = r) }, fits = { _, r, next -> next == r.slots }).improve(request)
        assertTrue(r.changes.isEmpty() && r.more.isEmpty())
        assertEquals(r.before.total, r.after.total, 0.0)
    }

    @Test fun `picks and teams that break the request are not offered`() {
        val b = DefaultTeamBuilder(brain, chooses = { _, _, _, _ -> s.choice }, finishes = { _, _, _, _ -> s.teams }, fits = { _, _, next -> "swampert" !in species(next) })
        val c = b.choose(request)
        assertEquals("the next one is the best now", "corviknight", c.best!!.speciesId)
        assertNull(c.best!!.betterWhen)
        assertEquals(s.others.size - 1, c.alsoGood.size)
        assertEquals("Bulky balance", b.finish(request).teams.single().plays)
    }

    @Test fun `my own Pokémon is only stopped by a lock`() {
        val asked = ArrayList<BuilderRequest>()
        val limited = request.copy(limit = ChangeLimit.SETS, ownedOnly = true, exclude = setOf("sylveon"))
        val free = DefaultTeamBuilder(brain, owns = { _, _, _, _, _ -> s.risky }, fits = { _, r, _ -> asked += r; true })
        assertNotNull(free.ownChoice(limited, "sylveon").slots)
        assertEquals("picked by hand: no limit counts", request.copy(limit = ChangeLimit.ANY, release = (0..5).toSet()), asked.single())
        val v = DefaultTeamBuilder(brain, owns = { _, _, _, _, _ -> s.risky }, fits = { _, _, _ -> false }).ownChoice(request, "sylveon")
        assertNull(v.slots)
        assertEquals(DefaultTeamBuilder.PLACE_LOCKED, v.impossible)
    }

    @Test fun `a new brain gives a new builder and the styles for it`() = runTest {
        val brains = MutableStateFlow(brain)
        val teams = ArrayList<String?>()
        val hub = BuilderHub({ _, id -> teams += id; brains }, styles = { _, main -> if (main == null) BuilderStyle.entries else listOf(BuilderStyle.ANY) })
        assertNotNull(hub.builders(brain.context.data, "a").first())
        assertEquals(listOf("a"), teams)
        assertEquals(BuilderStyle.entries, hub.styles(brain.context.data).first())
        assertEquals(listOf(BuilderStyle.ANY), hub.styles(brain.context.data, main = "pinsir").first())
    }
}
