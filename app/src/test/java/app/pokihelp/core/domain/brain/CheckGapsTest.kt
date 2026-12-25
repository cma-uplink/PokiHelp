package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Check gaps (owner 2026-12-25): the team's real gaps, most serious first, each with fixes that really raise the team score. */
class CheckGapsTest {
    private val brain = BrainFixtures.usageBrain()

    /** The owner's kind of team: Trick Room around Farigiraf, Clawitzer and Mega Meganium. */
    private val owner = listOf(
        mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", sp = Stats(32, 0, 32, 0, 2, 0), item = "sitrusberry", nature = Nature.RELAXED, ability = "armortail"),
        mon("clawitzer", "waterpulse", "darkpulse", "aurasphere", "protect", sp = Stats(32, 0, 2, 32, 0, 0), item = "lifeorb", nature = Nature.MODEST, ability = "megalauncher"),
        mon("meganium", "solarbeam", "weatherball", "dazzlinggleam", "protect", sp = Stats(32, 0, 2, 32, 0, 0), item = "meganiumite", nature = Nature.MODEST),
        mon("incineroar", "fakeout", "flareblitz", "darkestlariat", "partingshot", sp = Stats(32, 32, 2, 0, 0, 0), item = "chopleberry", nature = Nature.ADAMANT, ability = "intimidate"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", sp = Stats(32, 32, 0, 0, 2, 0), item = "blackglasses", nature = Nature.ADAMANT, ability = "defiant"),
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", sp = Stats(2, 32, 0, 0, 0, 32), item = "choicescarf", nature = Nature.JOLLY, ability = "roughskin"),
    )

    /** A "Built around Garchomp" kind of team: no Trick Room, Tailwind and Fake Out support. */
    private val aroundGarchomp = listOf(
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", sp = Stats(2, 32, 0, 0, 0, 32), item = "lifeorb", nature = Nature.JOLLY, ability = "roughskin"),
        mon("salamence", "dracometeor", "hurricane", "tailwind", "protect", sp = Stats(2, 0, 0, 32, 0, 32), item = "salamencite", nature = Nature.TIMID, ability = "intimidate"),
        mon("scizor", "bulletpunch", "closecombat", "dualwingbeat", "protect", sp = Stats(32, 32, 0, 0, 2, 0), item = "occaberry", nature = Nature.ADAMANT, ability = "technician"),
        mon("sneasler", "fakeout", "closecombat", "direclaw", "protect", sp = Stats(2, 32, 0, 0, 0, 32), item = "focussash", nature = Nature.JOLLY, ability = "unburden"),
        mon("maushold", "populationbomb", "followme", "encore", "protect", sp = Stats(2, 32, 0, 0, 0, 32), item = "widelens", nature = Nature.JOLLY, ability = "technician"),
        mon("indeedeef", "followme", "psychic", "helpinghand", "protect", sp = Stats(32, 0, 32, 0, 2, 0), item = "psychicseed", nature = Nature.BOLD, ability = "psychicsurge"),
    )

    private fun print(label: String, team: List<TeamSlot>, r: GapReport, ms: Long) {
        println("== $label (score ${"%.1f".format(r.before)}, ${ms}ms, timedOut=${r.timedOut})")
        team.forEach { s -> println("   ${s.speciesId} @${s.item} ${s.nature} " + s.moves.joinToString(" / ") { it?.let { id -> data.movesById[id]?.name } ?: "-" }) }
        r.gaps.forEach { g ->
            println(" ! ${g.title}  (${"%.1f".format(g.severity)})")
            g.fixes.forEach { f -> println("     ${f.kind.label}: ${f.line}  ${gainText(f.gain)}  - ${f.why}") }
        }
    }

    private fun timed(label: String, team: List<TeamSlot>, anchor: String? = null): GapReport {
        val t0 = System.nanoTime()
        val r = checkGaps(brain, team, anchor)
        print(label, team, r, (System.nanoTime() - t0) / 1_000_000)
        return r
    }

    private fun gainText(g: Double) = "+" + "%.1f".format(g)

    /** Every fix: applying its Change as one edit gives exactly the gain it shows, breaks no team rule, and a new move is learnable. */
    private fun assertHonest(team: List<TeamSlot>, r: GapReport) {
        assertTrue(r.gaps.size <= MAX_GAPS)
        assertEquals(r.gaps.sortedByDescending { it.severity }, r.gaps)
        for (g in r.gaps) {
            assertTrue(g.title, g.fixes.size <= FIXES_PER_GAP)
            assertEquals(g.title, g.fixes.sortedBy { it.kind == FixKind.SWAP }, g.fixes)
            for (f in g.fixes) {
                val next = applyChanges(team, listOf(f.change))
                assertNull(f.line, improveClash(data, next, team))
                assertTrue(f.line, if (g.key == "unslowed") f.gain >= -1e-9 && f.kind == FixKind.NATURE else f.gain > 0)
                assertEquals(f.line, brain.score(team).total + f.gain, brain.score(next).total, 1e-6)
                val s = next[f.change.slot]
                val added = s.moves.filterNotNull() - team[f.change.slot].moves.filterNotNull().toSet()
                assertTrue(f.line, added.all { it in data.speciesById.getValue(s.speciesId!!).learnset })
                assertTrue(f.line, f.line.isNotBlank() && f.why.isNotBlank())
            }
        }
    }

    @Test fun `d - every fix is legal and raises the team score by what it shows`() {
        val reports = listOf(
            owner to timed("owner kind", owner),
            aroundGarchomp to timed("Built around Garchomp", aroundGarchomp, anchor = "garchomp"),
            BrainFixtures.reviewTeam1 to timed("review team 1", BrainFixtures.reviewTeam1),
        )
        reports.forEach { (team, r) -> assertHonest(team, r) }
        val moveFixes = reports.flatMap { it.second.gaps }.flatMap { it.fixes }.filter { it.kind == FixKind.MOVE }
        assertTrue("some gap is fixed by changing a move", moveFixes.isNotEmpty())
        // A move fix keeps the Pokémon's set sensible: no new rule break, the old move named, the new one its own.
        moveFixes.forEach { f -> assertTrue(f.line, f.line.startsWith("${f.change.who}: ${f.change.from} → ${f.change.to}")) }
    }

    @Test fun `the owner's Trick Room team is told who is not slowed, with a slower nature as the fix`() {
        val r = checkGaps(brain, owner)
        val slow = r.gaps.firstOrNull { it.key == "unslowed" || it.title.contains("Trick Room") }
        assertTrue(r.gaps.map { it.title }.toString(), slow != null)
        val nature = r.gaps.flatMap { it.fixes }.firstOrNull { it.kind == FixKind.NATURE }
        assertTrue(r.gaps.toString(), nature != null && nature.line.contains("0 Speed"))
    }

    @Test fun `the anchor of a Built around team is never swapped out`() {
        val r = checkGaps(brain, aroundGarchomp, anchor = "garchomp")
        assertFalse(r.gaps.flatMap { it.fixes }.any { it.kind == FixKind.SWAP && it.change.slot == 0 })
    }

    @Test fun `e - a team with no big gap gets none`() {
        // No meta threats to answer and an empty team: nothing to report.
        assertTrue(checkGaps(BrainFixtures.brain(withMeta = false), six()).gaps.isEmpty())
        assertTrue(checkGaps(brain, six()).gaps.isEmpty())
    }

    @Test fun `f - Check gaps stays inside its budget`() {
        val t0 = System.nanoTime()
        val r = checkGaps(brain, owner)
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("Check gaps, owner team: ${ms}ms, timedOut=${r.timedOut}")
        assertTrue("${ms}ms", ms < GAP_BUDGET_MS + 1000)
    }
}
