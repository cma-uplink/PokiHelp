package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.page.GAPS_NO_FIX
import app.pokihelp.feature.teams.page.GAPS_OUT_OF_TIME_FIXES
import app.pokihelp.feature.teams.page.gapLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.SWAP_POOL_RANKS
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.usageTop
import app.pokihelp.core.data.sample.metaThreats
import java.io.File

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

    /** The phone's "Built around Garchomp" team (owner 2026-12-25), each member on its proposed set. */
    private val phone by lazy { listOf("garchomp", "salamence", "arcanine", "regigigas", "regidrago", "baxcalibur").map { brain.proposed(data.speciesById.getValue(it)) } }

    private fun print(label: String, team: List<TeamSlot>, r: GapReport, ms: Long) {
        println("== $label (score ${"%.1f".format(r.before)}, ${ms}ms, timedOut=${r.timedOut})")
        team.forEach { s -> println("   ${s.speciesId} @${s.item} ${s.nature} " + s.moves.joinToString(" / ") { it?.let { id -> data.movesById[id]?.name } ?: "-" }) }
        r.gaps.forEach { g ->
            println(" ! ${g.title}  (${"%.1f".format(g.severity)}) ${g.stage} ${g.why ?: ""}")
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
                assertTrue(f.line, if (g.key == "unslowed") f.gain >= -1e-9 && f.kind == FixKind.NATURE
                // An answer to a top foe may cost up to a point (guided spec G3).
                else f.gain > if (g.key.startsWith("hit:")) -OPTION_SLACK else 0.0)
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
            phone to timed("phone's Built around Garchomp", phone, anchor = "garchomp"),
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
        // Garchomp is weak to Dragon, Ice and Fairy, so a weak-spot swap would try it if the anchor were not kept.
        val p = checkGaps(brain, phone, anchor = "garchomp", budgetMs = 60_000)
        assertTrue(p.gaps.any { it.key.startsWith("weak:") && it.fixes.any { f -> f.kind == FixKind.SWAP } })
        assertFalse(p.gaps.flatMap { it.fixes }.any { it.kind == FixKind.SWAP && it.change.slot == 0 })
    }

    @Test fun `a cold run out of time reports gaps still being searched, never no fix`() {
        val r = checkGaps(brain, phone, anchor = "garchomp", budgetMs = 0)
        assertTrue(r.timedOut)
        assertTrue(r.searching)
        assertTrue(r.gaps.isNotEmpty())
        r.gaps.forEach { g ->
            assertEquals(g.title, GapStage.OWN, g.stage)
            assertNull(g.title, g.why)
            assertEquals(g.title, GAPS_OUT_OF_TIME_FIXES, gapLine(g, running = false))
            assertTrue(g.title, gapLine(g, running = false) != GAPS_NO_FIX)
        }
    }

    @Test fun `own fixes come first, then swaps from the same check`() {
        val check = GapCheck.fresh(brain, phone, anchor = "garchomp")
        val own = check.own(budgetMs = 60_000)
        assertFalse(own.timedOut)
        assertTrue(own.gaps.none { it.stage == GapStage.OWN })
        assertTrue(own.gaps.flatMap { it.fixes }.none { it.kind == FixKind.SWAP })
        // A gap that may still get a swap is told so, never "no fix".
        val pending = own.gaps.filter { it.stage == GapStage.SWAPS }
        assertTrue(pending.isNotEmpty())
        pending.forEach { g -> assertNull(g.why); assertTrue(g.title, gapLine(g, running = true) != GAPS_NO_FIX) }
        val all = check.swaps(budgetMs = 60_000)
        assertFalse(all.searching)
        assertTrue(all.gaps.flatMap { it.fixes }.any { it.kind == FixKind.SWAP })
        assertHonest(phone, all)
        // Carried on from the caches: a fresh check gives the same rows.
        assertEquals(checkGaps(brain, phone, anchor = "garchomp", budgetMs = 60_000).gaps.map { g -> g.fixes.map { it.line } }, all.gaps.map { g -> g.fixes.map { it.line } })
    }

    @Test fun `a weak-spot swap takes out a weak member or brings in one that takes the type`() {
        val r = checkGaps(brain, phone, anchor = "garchomp", budgetMs = 60_000)
        val swaps = r.gaps.filter { it.key.startsWith("weak:") }.flatMap { g -> g.fixes.filter { it.kind == FixKind.SWAP }.map { g to it } }
        assertTrue(swaps.map { it.second.line }.toString(), swaps.isNotEmpty())
        // Each takes out a member weak to that type, or (a swap of a weakest member) brings in one that resists it: 2026-12-26 weights
        // make Regigigas this team's weakest member, and Whimsicott in its place is immune to Dragon.
        swaps.forEach { (g, f) ->
            val t = ALL_TYPES.indexOf(g.key.removePrefix("weak:"))
            val incoming = brain.member(f.change.apply(phone[f.change.slot]))!!
            assertTrue("${g.key}: ${f.line}", brain.member(phone[f.change.slot])!!.takes[t] > 1.0 || incoming.takes[t] < 1.0)
        }
    }

    @Test fun `a weak spot's why names exactly the weak members and the types that resist it`() {
        val dragon = ALL_TYPES.indexOf("Dragon")
        val weak = phone.filter { brain.member(it)!!.takes[dragon] > 1.0 }.map { displayName(data, it.speciesId!!) }
        assertEquals(listOf("Garchomp", "Salamence", "Regidrago", "Baxcalibur"), weak)
        assertEquals(listOf("Steel", "Fairy"), ALL_TYPES.filter { multiplier(data.typeChart, "Dragon", listOf(it)) < 1.0 })
        assertEquals(
            "Garchomp, Salamence, Regidrago and Baxcalibur are weak to Dragon and none resists it; a Steel or Fairy type would take it.",
            weakSpotWhy(brain, phone, "Dragon"),
        )
        // Fairy: the chart's Fire, Poison and Steel, and Arcanine resists it.
        assertEquals(listOf("Fire", "Poison", "Steel"), ALL_TYPES.filter { multiplier(data.typeChart, "Fairy", listOf(it)) < 1.0 })
        assertEquals(
            "Garchomp, Salamence, Regidrago and Baxcalibur are weak to Fairy and only Arcanine resists it; a Fire, Poison or Steel type would take it.",
            weakSpotWhy(brain, phone, "Fairy"),
        )
    }

    @Test fun `None of your six learns Fake Out only when none of them does`() {
        assertTrue(phone.none { FAKE_OUT in data.speciesById.getValue(it.speciesId!!).learnset })
        assertEquals("None of your six learns Fake Out.", learnsWhy(data, phone, listOf(FAKE_OUT), emptySet()))
        assertEquals("None of your six learns Follow Me or Rage Powder.", learnsWhy(data, phone, REDIRECT_MOVES, emptySet()))
        // Incineroar learns it: never "None", but who could and why it isn't a fix.
        val withRoar = phone.toMutableList().also { it[5] = mon("incineroar", "flareblitz", "knockoff", "partingshot", "protect", ability = "intimidate") }
        assertEquals("Incineroar learns Fake Out, but it doesn't fit its set.", learnsWhy(data, withRoar, listOf(FAKE_OUT), emptySet()))
        assertEquals("Incineroar could learn Fake Out, but the change doesn't raise the team score.", learnsWhy(data, withRoar, listOf(FAKE_OUT), setOf(5)))
        // In the report: the phone team's redirection gap, done with no fix, says it.
        val r = checkGaps(brain, phone, anchor = "garchomp", budgetMs = 60_000)
        r.gaps.filter { it.key == "redirect" && it.fixes.isEmpty() }.forEach { assertEquals("None of your six learns Follow Me or Rage Powder.", it.why) }
        r.gaps.filter { it.fixes.isEmpty() }.forEach { assertTrue(it.title, it.why != null || gapLine(it, running = false) == GAPS_NO_FIX) }
    }

    @Test fun `e - a team with no big gap gets none`() {
        // No meta threats to answer and an empty team: nothing to report.
        assertTrue(checkGaps(BrainFixtures.brain(withMeta = false), six()).gaps.isEmpty())
        assertTrue(checkGaps(brain, six()).gaps.isEmpty())
    }

    @Test fun `f - Check gaps stays inside its budget`() {
        val t0 = System.nanoTime()
        val own = GapCheck.fresh(brain, owner).own()
        val ownMs = (System.nanoTime() - t0) / 1_000_000
        println("Check gaps, owner team, own fixes: ${ownMs}ms, timedOut=${own.timedOut}")
        assertTrue("${ownMs}ms", ownMs < GAP_BUDGET_MS + 1000)
        val t1 = System.nanoTime()
        val r = checkGaps(brain, owner)
        val ms = (System.nanoTime() - t1) / 1_000_000
        println("Check gaps, owner team, all: ${ms}ms, timedOut=${r.timedOut}")
        assertTrue("${ms}ms", ms < GAP_TOTAL_MS + 1000)
    }

    /** The bundled Smogon usage file's top [SWAP_POOL_RANKS] (it holds fewer), and a brain that reads it as its swap pool. */
    private val usageFile by lazy { parseUsageFile(File("src/main/assets/meta/usage.json").readText()) }
    private val pool by lazy { usageTop(usageFile.doubles!!, data) }
    private val pooled by lazy {
        val threats = BrainThreats(metaThreats(BrainFixtures.meta), "Sample", "Sample teams, not real usage", isSample = true, fromTeams = true, usageTop = pool)
        DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, threats, SlotUsageLookup(UsageInputs(usageFile, null, null), true, data)))
    }

    private fun swapIns(r: GapReport) = r.gaps.flatMap { it.fixes }.filter { it.kind == FixKind.SWAP }.map { it.change.to to it.swapIn!!.speciesId!! }

    @Test fun `swaps only bring in Pokemon in the top usage ranks, and any Pokemon without usage`() {
        assertTrue(pool.size <= SWAP_POOL_RANKS)
        assertEquals(SWAP_POOL_RANKS, 100)
        val r = checkGaps(pooled, phone, anchor = "garchomp", budgetMs = 60_000)
        print("phone team, swaps from the top $SWAP_POOL_RANKS", phone, r, 0)
        val ins = swapIns(r)
        assertTrue("some swap is proposed", ins.isNotEmpty())
        ins.forEach { (name, id) -> assertTrue("$name is not in the usage ranks", id in pool) }
        assertTrue(ins.none { it.second == "mrmime" })
        assertHonest(phone, r)
        // Improve team shares the partners: its swaps come from the same pool.
        val improved = improveTeam(pooled, phone, emptySet(), "garchomp", budgetMs = 60_000) {}
        improved.changes.filter { it.kind == ChangeKind.SWAP }.forEach { c ->
            val id = applyChanges(phone, listOf(c))[c.slot].speciesId!!
            assertTrue(c.to, id in pool)
        }
        // No usage ranks at all: today's behaviour, any Pokémon may come in.
        assertNull(brain.swapPool)
        val free = swapIns(checkGaps(brain, phone, anchor = "garchomp", budgetMs = 60_000))
        assertTrue(free.isNotEmpty())
        println("without usage: ${free.map { it.first }}; with usage: ${ins.map { it.first }}")
    }

    @Test fun `a team with empty slots skips them and says what the next Pokemon should cover`() {
        val three = phone.take(3) + List(3) { TeamSlot() }
        val r = checkGaps(brain, three, anchor = "garchomp", budgetMs = 60_000)
        print("first three of the phone team", three, r, 0)
        assertHonest(three, r)
        // No swap fills (or takes out) an empty slot, and nothing else changes one.
        assertTrue(r.gaps.flatMap { it.fixes }.all { three[it.change.slot].speciesId != null })
        assertTrue(r.cover.isNotEmpty())
        assertTrue(r.cover.size <= MAX_COVER)
        // Weak types first (as badges), then the jobs and threats.
        val firstWord = r.cover.indexOfFirst { it.type == null }.takeIf { it >= 0 } ?: r.cover.size
        assertTrue(r.cover.drop(firstWord).none { it.type != null })
        r.cover.filter { it.type != null }.forEach { assertTrue(it.type, it.type in ALL_TYPES && it.words == it.type) }
        // Garchomp, Salamence and Arcanine: Garchomp and Salamence are weak to Ice and Dragon.
        println("cover: ${r.cover.map { it.words }}")
        // A full team has no cover row.
        assertTrue(checkGaps(brain, phone, anchor = "garchomp", budgetMs = 0).cover.isEmpty())
    }
}
