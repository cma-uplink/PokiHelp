package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.usualSlot
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.ThreatLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Threats, Offense and Speed fix a problem in place (owner 2027-01-01): what is offered really solves it, and nobody who must stay leaves. */
class ProblemFixerTest {
    private val brain = BrainFixtures.usageBrain()
    private val data = brain.data

    private fun team(vararg ids: String): List<TeamSlot> = ids.foldIndexed(List(6) { TeamSlot() }) { i, slots, id -> slots.toMutableList().also { it[i] = usualSlot(brain, id, slots, i)!! } }
    private val slots = team("staraptor", "garchomp", "rillaboom", "sneasler", "basculegion", "whimsicott")
    private val foes = Foes.Top(brain.threats.map { it.form.id })
    private fun input(s: List<TeamSlot>, f: Foes = foes) = AnalysisInput(data, emptySet(), s, true, brain, f)

    private fun check(what: String, m: Mends, solved: (List<TeamSlot>) -> Boolean) {
        (m.sets + m.swaps).forEach { println("$what  ${it.fix.line} ${it.fix.gain} ${it.was}>${it.now} " + fixLines(it).joinToString(" | ") { l -> l.second }) }
        if (m.swaps.isEmpty()) println("$what  ${noSwapWhy(m)}")
        val stay = mustStay(data, slots, "staraptor")
        (m.sets + m.swaps).forEach { f ->
            val after = applyChanges(slots, listOf(f.fix.change))
            assertTrue("$what ${f.fix.line}", solved(after))
            stay.forEach { assertEquals("$what ${f.fix.line}", slots[it].speciesId, after[it].speciesId) }
            assertTrue(f.solved!!.isNotBlank())
        }
        m.swaps.forEach { assertTrue(it.fix.line, it.worthIt) }
    }

    @Test fun aFoeFixWinsTheRowItWasOpenedOn() {
        val rows = threatsPart(input(slots)) {}.rows.filter { it.level != ThreatLevel.HANDLED }
        assertTrue(rows.isNotEmpty())
        var found = 0
        rows.take(4).forEach { r ->
            val t0 = System.nanoTime()
            val m = fixes(brain, slots, "staraptor", TeamProblem.Foe(r.species.id, displayName(r.species), foes.copy(ids = listOf(r.foe)))) {}!!
            println("${r.species.id} ${(System.nanoTime() - t0) / 1_000_000} ms")
            found += m.sets.size + m.swaps.size
            check(r.species.id, m) { after -> threatsPart(input(after)) {}.rows.single { it.foe == r.foe }.answers > r.answers }
        }
        assertTrue("no foe has a fix", found > 0)
        assertNull(fixes(brain, slots, null, TeamProblem.Foe("magikarp", "Magikarp", foes)) {})
    }

    @Test fun aCoverageFixClosesTheGap() {
        val (weak, gaps) = listOf(
            team("garchomp", "rillaboom", "incineroar", "kingambit", "farigiraf", "sneasler"), team("torkoal", "venusaur", "incineroar", "farigiraf", "whimsicott", "garchomp"),
            team("pelipper", "archaludon", "basculegion", "rillaboom", "farigiraf", "incineroar"), team("kingambit", "incineroar", "whimsicott", "dragonite", "primarina", "farigiraf"),
        ).map { s -> s to offensePart(input(s)).gaps.map { it.type } }.maxBy { it.second.size }
        println("gaps $gaps")
        assertTrue(gaps.isNotEmpty())
        gaps.take(3).forEach { type ->
            val m = fixes(brain, weak, null, TeamProblem.Hole(type)) {}!!
            (m.sets + m.swaps).forEach {
                println("$type  ${it.fix.line} ${it.fix.gain} " + fixLines(it).joinToString(" | ") { l -> l.second })
                assertTrue(offensePart(input(applyChanges(weak, listOf(it.fix.change)))).gaps.none { g -> g.type == type })
            }
            assertTrue(type, (m.sets + m.swaps).isNotEmpty() || noSwapWhy(m).startsWith("No swap is worth it"))
        }
    }

    @Test fun aSpeedFixMovesFirstMoreOften() {
        val slow = team("incineroar", "garchomp", "rillaboom", "kingambit", "primarina", "heatran")
        val was = bestMode(speedPart(input(slow)))
        val m = fixes(brain, slow, null, TeamProblem.Speed(foes)) {}!!
        (m.sets + m.swaps).forEach {
            println("speed  ${it.fix.line} ${it.fix.gain} " + fixLines(it).joinToString(" | ") { l -> l.second })
            assertTrue(bestMode(speedPart(input(applyChanges(slow, listOf(it.fix.change))))).wins > was.wins)
        }
        assertTrue((m.sets + m.swaps).isNotEmpty())
    }

    /** With a free place only the sets change; the builder adds the Pokémon. */
    @Test fun aFreePlaceGetsNoSwaps() {
        val five = slots.toMutableList().also { it[5] = TeamSlot() }
        assertTrue(fixes(brain, five, null, TeamProblem.Speed(foes)) {}!!.swaps.isEmpty())
    }

    @Test fun theMessageSaysWhatTheGradeDid() {
        val m = mends(brain, slots, "staraptor", "Ice") {}
        (m.swaps + listOfNotNull(m.rejected)).firstOrNull()?.let { s ->
            val c = s.fix.change
            assertEquals("${c.to} is in for ${c.from}. Grade A, 81 to 83", mendMessage(s.copy(fix = s.fix.copy(grade = Grade.A), was = 81, now = 83)))
            assertEquals("${c.to} is in for ${c.from}. Grade A, still 81", mendMessage(s.copy(fix = s.fix.copy(grade = Grade.A), was = 81, now = 81)))
            assertEquals("${c.to} is in for ${c.from}", mendMessage(s.copy(was = null)))
        } ?: error("nothing to word")
    }

    /** Choose Pokémon on a full team shows what the grade does, as every other swap in the app. */
    @Test fun aReplacementShowsTheRealGain() {
        val full = fitNumbers(brain, slots, 2) {}
        val now = brain.score(slots).total
        var near = 0
        val ids = listOf("tinkaton", "gholdengo", "heatran", "kingambit", "primarina", "incineroar").filter { it in full }
        ids.forEach { id ->
            val n = full.getValue(id)
            val grade = brain.score(slots.mapIndexed { i, old -> if (i == 2) usualSlot(brain, id, slots, 2)!! else old }).total - now
            println("pick $id ${n.value} grade $grade")
            assertEquals(id, n.parts.sumOf { it.points }, n.value.replace('−', '-').removePrefix("+").toDouble(), 0.06)
            if (kotlin.math.abs(n.parts.sumOf { it.points } - grade) < 2.0) near++
        }
        assertTrue("$near of ${ids.size}", near >= ids.size - 1)
    }
}
