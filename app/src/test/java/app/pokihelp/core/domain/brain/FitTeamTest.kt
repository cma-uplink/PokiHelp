package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.feature.teams.page.autofillFor
import app.pokihelp.feature.teams.page.mostUsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Fit team (owner 2026-12-25): a whole set that raises the team score, inside the rules of a sensible set. Real data, real usage. */
class FitTeamTest {
    private val brain = BrainFixtures.usageBrain()
    private val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!.pokemon

    private val farigiraf = mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", item = "sitrusberry", nature = Nature.RELAXED, ability = "armortail")
    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", item = "sitrusberry", nature = Nature.ADAMANT, ability = "intimidate")

    private fun moves(s: TeamSlot): List<Move> = s.moves.map { data.movesById.getValue(it!!) }
    private fun attacks(s: TeamSlot) = moves(s).filter { it.category != "Status" }
    private fun show(s: TeamSlot) = "${s.speciesId} ${s.ability} @${s.item} ${s.nature} ${s.sp} " + moves(s).joinToString(" / ") { it.name }

    /** What the Autofill button makes of slot [i]: the most used set, Item Clause held. */
    private fun autofill(team: List<TeamSlot>, i: Int): TeamSlot {
        val s = team[i]
        val used = mostUsed(usage.first { it.id == s.speciesId }, data, data.speciesById.getValue(s.speciesId!!))
        return autofillFor(s, used, team.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }) ?: s
    }

    /** Every set Fit team makes: four different moves it can learn, a legal ability, an item no teammate holds, Stat Points spent. */
    private fun assertSensible(team: List<TeamSlot>, i: Int, s: TeamSlot) {
        val species = data.speciesById.getValue(s.speciesId!!)
        assertEquals(show(s), 4, s.moves.filterNotNull().distinct().size)
        assertTrue(show(s), s.moves.all { it in species.learnset })
        assertTrue(show(s), s.item != null && team.filterIndexed { j, _ -> j != i }.none { it.item == s.item })
        assertTrue(show(s), s.sp.total > 0)
    }

    @Test fun `a - Clawitzer beside Farigiraf gets pulses, special moves only, Quiet with 0 Speed, an item and Protect`() {
        val team = six(farigiraf, TeamSlot("clawitzer", ability = "megalauncher"))
        val r = fitTeam(brain, team, 1)!!
        val s = r.slot
        assertSensible(team, 1, s)
        assertTrue(show(s), attacks(s).all { it.category == "Special" })
        assertTrue("a Mega Launcher pulse: ${show(s)}", attacks(s).any { "pulse" in it.flags })
        assertTrue("Water STAB: ${show(s)}", attacks(s).any { it.type == "Water" })
        assertEquals(show(s), Stat.SPE, s.nature.minus)
        assertEquals(show(s), 0, s.sp.spe)
        assertTrue(show(s), "protect" in s.moves)
        assertTrue(r.after > r.before)
    }

    @Test fun `b - a physical Pokemon gets no special moves the set does not need`() {
        for ((team, i) in listOf(six(incineroar, TeamSlot("garchomp")) to 1, six(farigiraf, incineroar, TeamSlot("kingambit")) to 2)) {
            val s = fitTeam(brain, team, i)!!.slot
            assertSensible(team, i, s)
            assertTrue(show(s), attacks(s).all { it.category == "Physical" })
        }
    }

    @Test fun `c - the Fit team set closes a team gap the most used set leaves open`() {
        // Garchomp beside Incineroar: the most used set brings no speed control; Fit team's Bulldoze does, and the team score says so.
        val team = six(incineroar, TeamSlot("garchomp"))
        val auto = autofill(team, 1)
        val fit = fitTeam(brain, team, 1)!!
        val autoScore = brain.score(team.toMutableList().also { it[1] = auto })
        val fitScore = brain.score(team.toMutableList().also { it[1] = fit.slot })
        fun speed(s: TeamScore) = s.parts.first { it.part == Part.SPEED_CONTROL }.points
        println("autofill: ${show(auto)} = ${"%.1f".format(autoScore.total)}; fit: ${show(fit.slot)} = ${"%.1f".format(fitScore.total)}")
        assertTrue(speed(fitScore) > speed(autoScore))
        assertTrue(fitScore.total > autoScore.total)
        assertTrue(fit.reasons.toString(), "adds speed control" in fit.reasons)
        assertEquals(fitScore.total, fit.after, 1e-6)
    }

    @Test fun `kept moves, a held Mega Stone and teammates' items stay put`() {
        val kept = TeamSlot("garchomp", moves = listOf("dragonclaw", null, null, null), keep = setOf(0))
        val team = six(incineroar.copy(item = "lifeorb"), kept)
        val s = fitTeam(brain, team, 1)!!.slot
        assertEquals("dragonclaw", s.moves[0])
        assertNotEquals("lifeorb", s.item)
        val mega = fitTeam(brain, six(farigiraf, TeamSlot("meganium", item = "meganiumite")), 1)!!.slot
        assertEquals("meganiumite", mega.item)
    }

    @Test fun `no teammates, no Fit team`() {
        assertNull(fitTeam(brain, six(TeamSlot("garchomp")), 0))
        assertNull(fitTeam(brain, six(farigiraf), 1))
    }

    @Test fun `the result line names at most two reasons`() {
        val was = TeamSlot("garchomp")
        assertEquals("Fit team: covers Fairy, brings Fake Out", fitLine(FitResult(TeamSlot("garchomp", item = "lifeorb"), 40.0, 45.0, listOf("covers Fairy", "brings Fake Out")), was))
        assertEquals("Fit team: this set already fits your team", fitLine(FitResult(was, 40.0, 40.0, emptyList()), was))
        assertEquals("Fit team: set built for your team", fitLine(FitResult(TeamSlot("garchomp", item = "lifeorb"), 40.0, 41.0, emptyList()), was))
    }

    @Test fun `f - Fit team on a five-member team runs inside its budget`() {
        val team = BrainFixtures.reviewTeam1.toMutableList().also { it[1] = TeamSlot("garchomp") }
        val t0 = System.nanoTime()
        val r = fitTeam(brain, team, 1)!!
        val cold = (System.nanoTime() - t0) / 1_000_000
        val t1 = System.nanoTime()
        fitTeam(brain, team.toMutableList().also { it[1] = TeamSlot("salamence") }, 1)
        val warm = (System.nanoTime() - t1) / 1_000_000
        println("Fit team, 5 teammates: ${cold}ms (first), ${warm}ms (next), timedOut=${r.timedOut}: ${show(r.slot)}")
        assertSensible(team, 1, r.slot)
        assertTrue("${cold}ms", cold < FIT_BUDGET_MS + 600)
        assertTrue("${warm}ms", warm < FIT_BUDGET_MS + 600)
    }

    /** A slow phone: the clock is over before the climb starts. The slot still gets a whole, sensible set. */
    @Test fun `out of time still fills an empty set`() {
        val team = six(farigiraf, TeamSlot("clawitzer", ability = "megalauncher"))
        val r = fitTeam(brain, team, 1, budgetMs = 0)!!
        assertTrue(r.timedOut)
        assertSensible(team, 1, r.slot)
        assertEquals(show(r.slot), 4, r.slot.moves.filterNotNull().size)
        assertTrue(r.after > r.before)
    }

    @Test fun `a new slot's reasons name only what differs from the most-used set`() {
        // Kingambit just picked beside Incineroar: players run Protect on it, so "adds Protect" is no reason to show.
        val team = six(incineroar, TeamSlot("kingambit"))
        val auto = autofill(team, 1)
        assertTrue(show(auto), "protect" in auto.moves)
        val fit = fitTeam(brain, team, 1)!!
        assertTrue("protect" in fit.slot.moves)
        assertTrue(fit.vsMostUsed)
        // Against the empty set it would say so; against the most-used set it doesn't.
        val vsEmpty = fitReasons(brain, brain.score(team), brain.score(team.toMutableList().also { it[1] = fit.slot }))
        println("vs the empty slot: $vsEmpty; vs the most-used set: ${fit.reasons}")
        assertTrue(vsEmpty.toString(), "adds Protect" in vsEmpty)
        assertFalse(fit.reasons.toString(), "adds Protect" in fit.reasons)
        // A set the user built is still compared with itself: no Protect there, so Fit team adding it says so.
        val built = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "stoneedge", item = "lifeorb", nature = Nature.JOLLY, ability = "roughskin")
        val mine = fitTeam(brain, six(incineroar, built), 1)!!
        assertFalse(mine.vsMostUsed)
        if ("protect" in mine.slot.moves) assertTrue(mine.reasons.toString(), mine.reasons.isEmpty() || "adds Protect" in fitReasons(brain, brain.score(six(incineroar, built)), brain.score(six(incineroar, mine.slot))))
        assertEquals("Fit team: the most-used set, tuned for your team", fitLine(FitResult(TeamSlot("garchomp", item = "lifeorb"), 40.0, 41.0, emptyList(), vsMostUsed = true), TeamSlot("garchomp")))
    }

    @Test fun `Fit whole team fits each member on the team as already fitted, kept moves stay`() {
        val kept = TeamSlot("garchomp", moves = listOf("dragonclaw", null, null, null), keep = setOf(0))
        val team = six(farigiraf, incineroar, kept)
        val seen = ArrayList<Pair<Int, Int>>()
        val r = wholeFit(brain, team, onMember = { n, of -> seen += n to of })!!
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), seen)
        assertEquals(3, r.members)
        assertEquals("dragonclaw", r.slots[2].moves[0])
        assertEquals(r.changed, (0 until 3).count { r.slots[it] != team[it] })
        assertEquals(brain.score(r.slots).total, r.after, 1e-6)
        assertTrue(r.after >= r.before - 1e-6)
        if (r.changed > 0) assertTrue("a change must raise the team score", r.after > r.before) // the phone saw 91 -> 90 before the guard
        assertTrue(r.reasons.size <= 2)
        println(wholeFitLine(r))
        assertNull(wholeFit(brain, six(farigiraf)))
        assertEquals("Fitted 4 of 6: adds speed control, answers Incineroar", wholeFitLine(WholeFit(team, 4, 6, 60.0, 66.0, listOf("adds speed control", "answers Incineroar"))))
        assertEquals("Every set already fits your team.", wholeFitLine(WholeFit(team, 0, 6, 60.0, 60.0, emptyList())))
    }
}
