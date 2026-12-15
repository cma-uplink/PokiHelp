package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.fresh
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

/** Best 6 plans (spec 4, 5 and 7): setters, plan fit, judged teams, readiness and reasons, on a 12-Pokémon collection. */
class BestSixPlanTest {
    private val ids = listOf("charizard", "gyarados", "snorlax", "gengar", "dragonite", "tyranitar", "garchomp", "lucario", "whimsicott", "sylveon", "incineroar", "corviknight")
    private val owned = ids.map { OwnedEntry(it) }
    private val brain = shared
    private val plans = TeamPlan.entries - TeamPlan.OVERALL - TeamPlan.AROUND
    private fun run(plan: TeamPlan, b: DefaultTeamBrain = brain, around: String? = null) = b.bestSix(BestSixOptions(plan = plan, around = around, budgetMs = 60_000))
    private val results by lazy { plans.associateWith { run(it) } }

    @Test fun everyPlanHasItsSetterAndAReport() {
        for ((plan, t) in results) {
            val r = assertNotNull(t.plan).let { t.plan!! }
            assertEquals(plan, r.plan)
            assertEquals(6, t.slots.count { it.speciesId != null })
            assertEquals(6, r.jobs.size)
            assertTrue(r.checklist.any { it.who.isNotEmpty() })
            assertTrue(r.watch.size <= 3)
            assertTrue(r.compare!!.lines.size in 1..3)
            t.members.forEach { assertTrue("$plan ${it.reasons}", it.reasons.size in 1..3) }
            if (plan.needsSetter) {
                val judge = brain.judge(plan)
                assertTrue("$plan has no setter: ${t.slots.map { it.speciesId }}", t.slots.any { judge.sets(brain.member(it)!!) })
                assertTrue(PlanJob.SETTER in r.jobs)
            }
        }
    }

    @Test fun planTeamsFitTheirPlanAtLeastAsWellAsTheOverallSix() {
        val overall = brain.bestSix(BestSixOptions(budgetMs = 60_000)).slots.map { brain.member(it)!! }
        for ((plan, t) in results) {
            val judge = brain.judge(plan)
            assertTrue("$plan ${t.plan!!.fit} < ${judge.fit(overall)}", t.plan!!.fit + 1e-6 >= judge.fit(overall))
        }
    }

    @Test fun noNonsensePicks() {
        // Trick Room: every Pokémon said to gain moves first more often with it up; the setters build no Speed.
        val tr = results.getValue(TeamPlan.TRICK_ROOM)
        val trJudge = brain.judge(TeamPlan.TRICK_ROOM)
        tr.slots.forEachIndexed { i, s ->
            val f = trJudge.facts(brain.member(s)!!)
            if (tr.plan!!.jobs[i] == PlanJob.SETTER) assertEquals(0, s.sp.spe)
            if (f.gain >= PlanWriter.GAINS) assertTrue("${s.speciesId} ${f.firstOn}/${f.firstOff}", f.firstOn > f.firstOff)
            assertTrue("Scarf in Trick Room", s.item != "choicescarf")
        }
        // Sun: no Water attacks and no other weather setter.
        val sun = results.getValue(TeamPlan.SUN)
        sun.slots.forEach { s ->
            val m = brain.member(s)!!
            assertTrue("${m.id} attacks with Water in sun", m.damaging.none { it.type == "Water" && it.type in m.types })
            assertTrue("${m.id} brings another weather", FIELD_SETTER_ABILITIES[m.ability]?.let { !it.weather || it == FieldKind.SUN } ?: true)
        }
        // Rain: no Fire attacker relying on its own Fire moves.
        results.getValue(TeamPlan.RAIN).slots.forEach { s -> val m = brain.member(s)!!; assertTrue(m.id, m.damaging.none { it.type == "Fire" && it.type in m.types }) }
        // Choice items never lock a Fake Out or a status move.
        results.values.flatMap { it.slots }.filter { it.item in setOf("choiceband", "choicespecs", "choicescarf") }.forEach { s ->
            val m = brain.member(s)!!
            assertTrue("${m.id} ${s.item}", m.status.isEmpty() && FAKE_OUT !in m.moveIds)
        }
    }

    @Test fun noOwnedSetterFillsOneAndSaysSoFirst() {
        // Nobody here can set rain: Pelipper or Politoed comes in, tagged not owned, and the report says so.
        val t = results.getValue(TeamPlan.RAIN)
        val filler = t.members.single { !it.candidate.owned }
        assertTrue(brain.judge(TeamPlan.RAIN).sets(brain.member(filler.candidate.slot)!!))
        val name = data.speciesById.getValue(filler.candidate.speciesId).name
        assertEquals("You have no rain setter. $name is added so the plan works.", t.plan!!.notice)
        // With an owned setter, nothing is filled.
        assertNull(results.getValue(TeamPlan.SUN).plan!!.notice)
        assertEquals(0, results.getValue(TeamPlan.SUN).notOwnedCount)
    }

    @Test fun overallIsBuiltFromJobsTooAndAroundKeepsThePick() {
        val o = brain.bestSix(BestSixOptions(budgetMs = 60_000)).plan!!
        assertNull(o.compare)
        assertTrue(o.checklist.none { it.job == TeamJob.SETTER })
        val t = run(TeamPlan.AROUND, around = "lucario")
        assertTrue(t.slots.any { it.speciesId == "lucario" })
        assertEquals(PlanJob.CHOSEN, t.plan!!.jobs[t.slots.indexOfFirst { it.speciesId == "lucario" }])
    }

    @Test fun deterministic() {
        val a = run(TeamPlan.TAILWIND, fresh(owned = owned))
        val b = run(TeamPlan.TAILWIND, fresh(owned = owned))
        assertEquals(a.copy(evaluated = 0), b.copy(evaluated = 0))
    }

    @Test fun cancelsAndReportsProgressInOrder() {
        var calls = 0
        assertThrows(CancellationException::class.java) {
            fresh(owned = owned).bestSix(BestSixOptions(plan = TeamPlan.SUN), checkCancel = { if (++calls > 30) throw CancellationException("stop") })
        }
        val progress = mutableListOf<Float>()
        fresh(owned = owned).bestSix(BestSixOptions(plan = TeamPlan.SNOW), onProgress = { progress += it })
        assertEquals(progress.sorted(), progress)
        assertEquals(1f, progress.last())
    }

    @Test fun aTinyBudgetStillGivesSixWithASetter() {
        val t = brain.bestSix(BestSixOptions(plan = TeamPlan.TRICK_ROOM, budgetMs = 1))
        assertEquals(6, t.slots.count { it.speciesId != null })
        assertTrue(t.slots.any { brain.judge(TeamPlan.TRICK_ROOM).sets(brain.member(it)!!) })
    }

    @Test fun readinessCountsTheCollection() {
        val r = brain.planReadiness()
        assertEquals(TeamPlan.entries.toSet(), r.keys)
        // Trick Room: Gengar and Whimsicott learn it; Sun: Charizard (Mega Y) and Whimsicott (Prankster Sunny Day).
        assertEquals(ReadyLevel.READY, r.getValue(TeamPlan.TRICK_ROOM).level)
        assertTrue(r.getValue(TeamPlan.TRICK_ROOM).text, r.getValue(TeamPlan.TRICK_ROOM).text.startsWith("Ready: 2 setters"))
        val rain = r.getValue(TeamPlan.RAIN)
        assertEquals(ReadyLevel.NO_SETTER, rain.level)
        assertTrue(rain.text, rain.text.matches(Regex("No setter yet: \\S+ or \\S+ would fix it")) && "Pelipper" in rain.text)
        assertEquals("Ready: 12 Pokémon to pick from", r.getValue(TeamPlan.OVERALL).text)
        // Off "Only my Pokémon", every Pokémon counts.
        assertEquals(ReadyLevel.READY, brain.planReadiness(ownedOnly = false).getValue(TeamPlan.RAIN).level)
        // A saved build that runs Trick Room counts even when the species would not be found by its moves alone.
        val withBuild = fresh(owned = listOf(OwnedEntry("hatterene", listOf(OwnedBuild("t", "TR", mon("hatterene", "trickroom", "psychic"))))))
        assertTrue(withBuild.planReadiness().getValue(TeamPlan.TRICK_ROOM).text.startsWith("Ready: 1 setter") || withBuild.planReadiness().getValue(TeamPlan.TRICK_ROOM).text.startsWith("Thin: 1 setter"))
    }

    @Test fun coverReasonsAndThePayoffAreTrue() {
        val cover = Regex("(Immune to|Resists) (\\w+), which .* weak to")
        var seen = 0
        for ((plan, t) in results) {
            val ms = t.slots.map { brain.member(it)!! }
            t.members.forEach { p ->
                val m = p.reasons.firstNotNullOfOrNull { cover.find(it.text) } ?: return@forEach
                seen++
                assertTrue("$plan ${m.value}", ms[p.slotIndex].takesFrom(m.groupValues[2]) < 1.0 && ms.any { it.takesFrom(m.groupValues[2]) > 1.0 })
            }
            val facts = ms.map { brain.judge(plan).facts(it) }
            if (plan.needsSetter) assertTrue(t.plan!!.payoff!!.startsWith("With ${plan.weather?.label ?: plan.label} up they win ${facts.sumOf { it.winsOn }} of ")) else assertNull(t.plan!!.payoff)
        }
        assertTrue(seen > 0)
    }

    @Test fun settersNeverKnockThemselvesOutUnlessTheUserSavedIt() {
        val ids = listOf("torkoal", "venusaur", "hatterene", "gengar", "metagross", "froslass", "abomasnow", "hippowdon", "pelipper", "incineroar", "garchomp", "charizard")
        val b = fresh(owned = ids.map { OwnedEntry(it) })
        for (plan in plans.filter { it.needsSetter }) for (must in listOf(emptySet(), ids.filter { id -> b.judge(plan).setterWays(data.speciesById.getValue(id)).isNotEmpty() }.take(3).toSet())) {
            val t = b.bestSix(BestSixOptions(plan = plan, mustInclude = must, budgetMs = 60_000))
            t.slots.map { b.member(it)!! }.filter(b.judge(plan)::sets).forEach { m -> assertTrue("$plan ${m.id} ${m.moveIds}", m.moveIds.none { it in SELF_KO_MOVES }) }
        }
        // Torkoal's best attack is Eruption, so its nature never lowers Sp. Atk.
        b.bestSix(BestSixOptions(plan = TeamPlan.SUN, mustInclude = setOf("torkoal"), budgetMs = 60_000)).slots.single { it.speciesId == "torkoal" }
            .let { if ("eruption" in it.moves) assertTrue("${it.nature}", it.nature.minus != app.pokihelp.core.domain.Stat.SPA) }
        // Nor does the Pokémon a team is built around.
        assertTrue(run(TeamPlan.AROUND, b, "torkoal").slots.single { it.speciesId == "torkoal" }.moves.none { it in SELF_KO_MOVES })
        // A saved build keeps its moves.
        val mine = mon("torkoal", "eruption", "selfdestruct", "protect", "bodypress", ability = "drought", item = "heatrock")
        val saved = fresh(owned = ids.drop(1).filter { it != "charizard" }.map { OwnedEntry(it) } + OwnedEntry("torkoal", listOf(OwnedBuild("t", "Mine", mine))))
        val t = saved.bestSix(BestSixOptions(plan = TeamPlan.SUN, budgetMs = 60_000))
        val torkoal = t.members.single { it.candidate.speciesId == "torkoal" }.candidate
        if (torkoal.source == BuildSource.OWNED_BUILD) assertTrue("selfdestruct" in torkoal.slot.moves) else assertTrue("selfdestruct" !in torkoal.slot.moves)
        assertEquals(mine, cleanBuild(data, mine).first) // never edited
    }

    @Test fun everyJobLabelIsBackedByItsReason() {
        val sun = fresh(owned = listOf("torkoal", "venusaur", "hatterene", "farigiraf", "camerupt", "gengar", "charizard", "garchomp", "whimsicott", "sylveon", "incineroar", "corviknight", "tyranitar", "kingambit").map { OwnedEntry(it) })
            .bestSix(BestSixOptions(plan = TeamPlan.SUN, budgetMs = 60_000))
        // Tailwind on a Pokémon with no other part in the plan reads as speed support.
        sun.members.firstOrNull { it.candidate.speciesId == "whimsicott" && "tailwind" in it.candidate.slot.moves && sun.plan!!.jobs[it.slotIndex] !in setOf(PlanJob.SETTER, PlanJob.BACKUP_SETTER) }?.let { assertEquals(PlanJob.SPEED, sun.plan!!.jobs[it.slotIndex]) }
        for (t in results.values + sun) t.members.forEach { p ->
            val job = t.plan!!.jobs[p.slotIndex]
            val keys = p.reasons.map { it.key }
            val needs = PlanWriter.JOB_REASON[job]
            if (needs != null) assertEquals("${t.plan!!.plan} ${p.candidate.speciesId} $job ${p.reasons.map { it.text }}", needs, keys.first())
        }
    }

    @Test fun upToThreeTeamsAtLeastTwoPokemonApart() {
        val big = fresh(owned = (ids + listOf("torkoal", "venusaur", "hatterene", "farigiraf", "camerupt", "pelipper", "basculegion", "archaludon", "excadrill", "ninetalesalola", "kingambit", "rillaboom")).map { OwnedEntry(it) })
        for (plan in listOf(TeamPlan.OVERALL, TeamPlan.RAIN)) {
            val t = big.bestSix(BestSixOptions(plan = plan, teams = 3, budgetMs = 60_000))
            val all = listOf(t) + t.others
            assertEquals("$plan", 3, all.size)
            val sixes = all.map { x -> x.slots.map { it.speciesId }.toSet() }
            for (i in sixes.indices) for (j in i + 1 until sixes.size) assertTrue("$plan ${sixes[i]} ${sixes[j]}", (sixes[i] intersect sixes[j]).size <= 4)
            if (plan.needsSetter) all.forEach { x -> assertTrue(x.slots.any { big.judge(plan).sets(big.member(it)!!) }) }
        }
        assertEquals(0, big.bestSix(BestSixOptions(budgetMs = 60_000)).others.size) // one team unless asked
    }

    @Test fun requiredJobsAreFilledOrNamed() {
        val t = brain.bestSix(BestSixOptions(requiredJobs = setOf(TeamJob.PIVOT, TeamJob.SPEED, TeamJob.FAKE_OUT), budgetMs = 60_000))
        assertEquals(emptyList<TeamJob>(), t.plan!!.unmet)
        assertTrue(t.plan!!.checklist.filter { it.job in setOf(TeamJob.PIVOT, TeamJob.SPEED, TeamJob.FAKE_OUT) }.all { it.who.isNotEmpty() })
        val noFake = fresh(owned = listOf("garchomp", "gyarados", "tyranitar", "lucario", "corviknight", "dragonite", "gengar").map { OwnedEntry(it) })
        assertEquals(listOf(TeamJob.FAKE_OUT), noFake.bestSix(BestSixOptions(requiredJobs = setOf(TeamJob.FAKE_OUT), budgetMs = 60_000)).plan!!.unmet)
    }

    /** Spec 9.5: the owner's Sun case. */
    @Test fun sunMegaCharizardHasHeatWaveAndProtectAndTorkoalIsNoAttacker() {
        val pool = listOf("venusaur", "torkoal", "whimsicott", "incineroar", "garchomp").map { OwnedEntry(it) } +
            OwnedEntry("charizard", listOf(OwnedBuild("y", "Mega Y", mon("charizard", "heatwave", "protect", "weatherball", "solarbeam", item = "charizarditey", ability = "blaze"))))
        val b = fresh(owned = pool)
        val t = b.bestSix(BestSixOptions(plan = TeamPlan.SUN, budgetMs = 60_000))
        val zard = t.slots.single { it.speciesId == "charizard" }
        assertEquals("charizarditey", zard.item)
        assertTrue(zard.moves.containsAll(listOf("heatwave", "protect")))
        t.slots.indexOfFirst { it.speciesId == "torkoal" }.takeIf { it >= 0 }?.let { i ->
            assertTrue(t.plan!!.jobs[i] != PlanJob.ATTACKER)
            assertTrue("eruption" !in t.slots[i].moves)
        }
        // With Trick Room in the pool, Torkoal's Eruption is a real option there, and its card says why.
        val tr = fresh(owned = pool + OwnedEntry("hatterene")).bestSix(BestSixOptions(plan = TeamPlan.TRICK_ROOM, mustInclude = setOf("torkoal"), budgetMs = 60_000))
        val i = tr.slots.indexOfFirst { it.speciesId == "torkoal" }
        assertTrue(tr.slots[i].moves.toString(), "eruption" in tr.slots[i].moves)
        assertTrue(tr.members[i].reasons.toString(), tr.members[i].reasons.any { "Trick Room" in it.text })
    }

    @Test fun reasonsMatchTheFacts() {
        val t = results.getValue(TeamPlan.TAILWIND)
        val judge = brain.judge(TeamPlan.TAILWIND)
        val facts = t.slots.map { judge.facts(brain.member(it)!!) }
        val numbers = Regex("moves before (\\d+) of (\\d+) meta Pokémon(?:, up from (\\d+)| \\((\\d+) without\\))")
        val said = t.members.flatMap { m -> m.reasons.map { it.text } }
        val checked = said.mapNotNull { numbers.find(it) }.onEach { m ->
            val (on, all) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
            val off = (m.groupValues[3].ifEmpty { m.groupValues[4] }).toInt()
            assertEquals(judge.foeCount, all)
            assertTrue("no member moves first $on/$off: ${m.value}", facts.any { it.firstOn == on && it.firstOff == off })
        }
        assertTrue("nothing to check in $said", checked.isNotEmpty())
        // The fit level follows the fit.
        assertEquals(fitLevel(t.plan!!.fit), t.plan!!.level)
        assertEquals(FitLevel.STRONG, fitLevel(80.0)); assertEquals(FitLevel.GOOD, fitLevel(60.0)); assertEquals(FitLevel.THIN, fitLevel(59.9))
    }

    companion object {
        /** One brain for the class: its member and plan caches warm once. */
        private val shared by lazy { fresh(owned = listOf("charizard", "gyarados", "snorlax", "gengar", "dragonite", "tyranitar", "garchomp", "lucario", "whimsicott", "sylveon", "incineroar", "corviknight").map { OwnedEntry(it) }) }
    }
}
