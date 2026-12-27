package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's real Reg M-D team on 0.41.0 (2026-12-26, two screenshots): Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran (Air
 * Balloon), Primarina. Their collection held only these six, so Improve team swapped from owned Pokémon only and offered nothing but
 * "Meganium: Meganiumite → Life Orb" with a garbled reason. The brain is built as the app builds it ([MetaBrainFixture]: the bundled
 * usage file stands in for live data, the bundled tournament file for the top teams).
 */
class ImproveOwnerTeamTest {
    private fun log(label: String, r: Improvement) {
        println("$label: ${"%.2f".format(r.before)} -> ${"%.2f".format(r.after)} timedOut=${r.timedOut} | ${r.plan}")
        r.changes.forEach { println("  change ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) | ${it.reason} | ${it.source}") }
        r.options.forEach { println("  option ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) | ${it.reason} | ${it.source}") }
        println("  ${heldBackLine(r.heldBack, r.changes.isEmpty())}")
    }

    /** Top threats, top-team members and benchmark words: what every reason line must name (owner: "explain in battle terms"). */
    private fun namesMeta(brain: DefaultTeamBrain, line: String): Boolean {
        val names = brain.threats.map { it.name } + brain.context.metaTeams.flatMap { t -> t.slots.mapNotNull { s -> s.speciesId?.let { app.pokihelp.core.domain.displayName(data, it) } } }
        return names.any { it in line } || BENCHMARK_WORDS.any { it in line }
    }

    @Test fun theOwnersCollectionStillGetsRealSwapsWithBattleReasons() {
        val brain = MetaBrainFixture.newBrain(ownerTeam.map { OwnedEntry(it.speciesId!!) })
        val s = brain.score(ownerTeam)
        println("start ${"%.2f".format(s.total)} ${s.grade}")
        s.parts.forEach { p -> println("  ${p.part} ${"%.2f".format(p.points)}/${p.max}  ${p.reasons.filter { it.points < 0 }.take(3).joinToString(" | ") { it.text }}") }
        val r = improveTeam(brain, ownerTeam, emptySet(), null) {}
        log("collection of the six", r)
        println("  jobs: ${jobsLine(data, ownerTeam)}")
        // 2026-12-26 hard rules: a change wins a real duel or answers a thin top-10 threat; else an honest verdict, never noise.
        assertTrue("never empty", r.changes.isNotEmpty() || r.options.isNotEmpty() || r.verdict != null)
        (r.changes + r.options).forEach { c -> assertTrue("names the meta: ${c.reason}", namesMeta(brain, c.reason)) }
        (r.changes + r.options).forEach { c -> assertTrue("${c.to} wins a duel or a top fix: ${c.gain}", c.gain >= CHANGE_MIN || "Beats" in c.reason || BENCHMARK_WORDS.any { it in c.reason }) }
        // A collection of only the team's six tracks nothing: no row says "Not owned".
        (r.changes + r.options).forEach { assertFalse("${it.to}: ${it.source}", it.source?.contains("Not owned") == true) }
        assertEquals(r.after, brain.score(applyChanges(ownerTeam, r.changes)).total, 1e-6)
        assertTrue("at most $MAX_MEMBER_SWAPS swaps", r.changes.count { it.kind == ChangeKind.SWAP } <= MAX_MEMBER_SWAPS)
    }

    @Test fun noOptionDropsTheMegaWithoutABetterPlan() {
        val brain = MetaBrainFixture.newBrain(ownerTeam.map { OwnedEntry(it.speciesId!!) })
        val r = improveTeam(brain, ownerTeam, emptySet(), null) {}
        for (c in r.changes + r.options) {
            if (c.slot != 0) continue
            assertFalse("never an item change off the stone: ${c.from} -> ${c.to}", c.kind == ChangeKind.ITEM)
            val after = c.apply(ownerTeam[0])
            if (after.speciesId == "meganium") assertEquals("a set change keeps the stone", "meganiumite", after.item)
            else assertTrue("a swap of the Mega says why: ${c.reason}", "Mega" in c.reason)
        }
        val end = applyChanges(ownerTeam, r.changes)
        assertTrue("the team keeps a Mega", end.any { battleSpecies(data, it)?.isMega == true })
    }

    @Test fun fitWholeTeamNeverSuggestsNoise() {
        val brain = MetaBrainFixture.brain
        val fit = wholeFit(brain, ownerTeam, budgetMs = 3000)!!
        println("whole fit ${"%.2f".format(fit.before)} -> ${"%.2f".format(fit.after)}: ${wholeFitLine(fit)}")
        val preview = fitPreview(brain, ownerTeam, fit.slots)
        preview.members.forEach { m -> m.changes.forEach { println("  ${m.name} ${it.label}: ${it.old} -> ${it.new} | ${it.why}") } }
        val tr = ownerTeam.any { "trickroom" in it.moves }
        fit.slots.forEachIndexed { i, now ->
            val was = ownerTeam[i]
            if (now.nature != was.nature || now.sp != was.sp) {
                assertTrue("${now.speciesId}: SP change must cross a benchmark", benchmarks(brain, now.copy(nature = was.nature, sp = was.sp), now, tr).isNotEmpty())
            }
        }
        assertFalse("no Sunny Day on Mega Meganium for nothing", "sunnyday" in fit.slots[0].moves && "sunnyday" !in ownerTeam[0].moves)
        preview.members.flatMap { it.changes }.filter { it.field == FitField.SP }.forEach { assertTrue("SP reason is a benchmark: ${it.why}", BENCHMARK_WORDS.any { w -> w in it.why.orEmpty() }) }
    }

    /** A 27-0 Reg M-D ladder team from 2026-12-24 as a named foe: the owner's team gets a verdict and reasons that name its threats. */
    @Test fun againstThe27And0LadderTeam() {
        val base = MetaBrainFixture.brain
        val foe = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
            .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }
        val brain = DefaultTeamBrain(base.context.copy(metaTeams = listOf(MetaTeam("27-0 ladder team", foe))))
        val m = brain.metaCheck(ownerTeam) {}.single()
        println("vs 27-0: ${m.verdict} ${"%.2f".format(m.value)}")
        m.reasons.forEach { println("  ${it.tone} ${it.text}") }
        val plan = brain.bringFour(ownerTeam, foe) {}
        plan.reasons.forEach { println("  plan: ${it.text}") }
        val foeNames = listOf("Dragapult", "Charizard", "Sneasler", "Basculegion", "Rillaboom", "Kingambit")
        assertTrue(m.reasons.isNotEmpty())
        assertTrue("the plan names their Pokémon", plan.reasons.any { r -> foeNames.any { it in r.text } } || m.reasons.any { r -> foeNames.any { it in r.text } })
        val poison = brain.score(ownerTeam).parts.first { it.part == Part.TYPE_BALANCE }.reasons.first { it.key.startsWith("weak:Poison") }
        val line = battleWeakLine(brain, ownerTeam, poison)
        println("  $line")
        assertNotNull(line)
        assertTrue(line!!, "Sneasler" in line)
    }

    /** Run again on the improved team: each run either finds more or says what holds the team back, with options. */
    @Test fun atThePlateauItOffersOptionsAndSaysWhy() {
        val brain = MetaBrainFixture.brain
        var team = ownerTeam
        repeat(2) { n ->
            val r = improveTeam(brain, team, emptySet(), null) {}
            log("run ${n + 1}", r)
            assertTrue("run ${n + 1}: never empty", r.changes.isNotEmpty() || r.options.isNotEmpty() || r.verdict != null || heldBackLine(r.heldBack, true) != null)
            if (r.changes.isEmpty()) assertTrue(r.options.all { it.reason.isNotBlank() && it.gain >= -OPTION_SLACK - 1e-9 })
            team = applyChanges(team, r.changes)
        }
    }

    /** The owner keeps their six: with every member locked but one, changes and options stay on that slot. */
    @Test fun keepingTheirPokemonStillGetsSomething() {
        val r = improveTeam(MetaBrainFixture.brain, ownerTeam, setOf(0, 1, 3, 4, 5), null) {}
        log("only Grimmsnarl open", r)
        assertTrue(r.changes.isNotEmpty() || r.options.isNotEmpty() || r.verdict != null)
        assertTrue((r.changes + r.options).all { it.slot == 2 })
        // Grimmsnarl is the team's only Fake Out and screens: a swap keeps both jobs.
        (r.changes + r.options).filter { it.kind == ChangeKind.SWAP }.forEach { c ->
            val m = memberFacts(data, c.apply(ownerTeam[2]))!!
            assertTrue(c.to, Job.FAKE_OUT in jobsOf(m) && Job.SCREENS in jobsOf(m))
        }
    }

    companion object {
        val BENCHMARK_WORDS = listOf("Outspeeds", "Survives", "HKO", "Moves before", "Minimum Speed")

        /** The owner's six as on their screenshots, with usual sets; Farigiraf holds Colbur Berry because Primarina holds the Sitrus Berry. */
        val ownerTeam: List<TeamSlot> = listOf(
            mon("meganium", "solarbeam", "weatherball", "protect", "dazzlinggleam", item = "meganiumite", nature = Nature.MODEST, sp = Stats(2, 0, 1, 32, 0, 31), ability = "overgrow"),
            mon("clawitzer", "waterpulse", "aurasphere", "darkpulse", "protect", item = "choicespecs", nature = Nature.MODEST, sp = Stats(32, 0, 2, 32, 0, 0), ability = "megalauncher"),
            mon("grimmsnarl", "fakeout", "spiritbreak", "partingshot", "reflect", item = "lightclay", nature = Nature.CAREFUL, sp = Stats(32, 0, 19, 0, 15, 0), ability = "prankster"),
            mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", item = "colburberry", nature = Nature.CALM, sp = Stats(31, 0, 15, 0, 20, 0), ability = "armortail"),
            mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", item = "airballoon", nature = Nature.MODEST, sp = Stats(32, 0, 2, 32, 0, 0), ability = "flashfire"),
            mon("primarina", "moonblast", "hypervoice", "protect", "calmmind", item = "sitrusberry", nature = Nature.MODEST, sp = Stats(22, 0, 24, 4, 0, 16), ability = "liquidvoice"),
        )
    }
}
