package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.setProblems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The steps of building around a Pokémon, on the owner's examples: Mega Pinsir with Thrash and Quick Attack locked, and Mega Camerupt. */
class BuildStepsTest {
    private val brain: DefaultTeamBrain get() = MetaBrainFixture.brain
    private val data get() = brain.data

    private val pinsir = TeamSlot("pinsir", item = "pinsirite", moves = listOf("thrash", "quickattack", null, null), keep = setOf(0, 1), locks = SlotLocks(pokemon = true))
    private val camerupt = TeamSlot("camerupt", item = "cameruptite", locks = SlotLocks(pokemon = true))

    private fun around(vararg slots: TeamSlot, style: BuilderStyle = BuilderStyle.ANY) =
        BuilderRequest(BuilderTask.AROUND, slots.toList() + List(TEAM_SIZE - slots.size) { TeamSlot() }, slots.first().speciesId, ChangeLimit.ANY, style)

    private val asked = ArrayList<BuilderRequest>()
    private val none = BuilderChoice("", null, emptyList())
    private fun step(r: BuilderRequest, s: BuildStep, b: DefaultTeamBrain = brain) = builderStep(b, r, s, { req, _, _ -> asked += req; none })
    private fun set(slot: TeamSlot) = step(around(slot), BuildStep.SET).slots[0]

    /** Aerilate and Pixilate turn Normal moves into the Mega's own type: a set without one leaves its best attack at home. */
    @Test fun aMegaThatChangesNormalMovesGetsOne() {
        val megas = data.species.filter { it.isMega && it.abilities.slot0 in setOf("aerilate", "pixilate", "refrigerate") }
        assertTrue("${megas.map { it.id }}", megas.any { it.id == "pinsirmega" })
        for (m in megas) {
            val base = m.baseSpecies ?: continue
            val s = set(TeamSlot(base, item = m.megaItem, locks = SlotLocks(pokemon = true)))
            println("MEGA ${m.id}: ${s.nature} ${s.moves}")
            assertTrue("${m.id}: ${s.moves}", s.moves.any { id -> data.movesById[id]?.let { it.type == "Normal" && it.power >= 40 && it.category != "Status" } == true })
        }
    }

    @Test fun theSetIsFilledAroundWhatIsLocked() {
        val v = step(around(pinsir), BuildStep.SET)
        val s = v.slots[0]
        assertEquals("pinsir", s.speciesId)
        assertEquals("pinsirite", s.item)
        assertEquals(listOf("thrash", "quickattack"), s.moves.take(2))
        assertEquals(4, s.moves.filterNotNull().distinct().size)
        assertEquals(setOf(0, 1), s.keep)
        assertTrue("points are spent", s.sp.total > 0)
        assertEquals(emptyList<String>(), setProblems(data, s))
        assertTrue("what it knocks out", v.lines.any { it.key.startsWith("set:one") || it.key.startsWith("set:two") })
        assertTrue("what walls it", v.lines.any { it.key == "set:walls" })
        assertTrue("Thrash has a price", v.lines.any { it.key == "set:lock" && it.tone == Tone.WARN })
        assertEquals(NUMBERS_AFTER_MEGA, v.formNote)
    }

    @Test fun everyLockedDetailOfTheSetStays() {
        val own = TeamSlot("pinsir", "hypercutter", "pinsirite", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), listOf("thrash", null, null, null), keep = setOf(0),
            locks = SlotLocks(pokemon = true, item = true, ability = true, nature = true, points = true))
        val s = set(own)
        assertEquals(own.copy(moves = s.moves), s)
        assertEquals("thrash", s.moves[0])
    }

    @Test fun aSetThatIsCompleteStaysAsItIs() {
        val full = set(pinsir)
        assertEquals(full, set(full))
    }

    @Test fun thePokemonComesFromTheRequestWhenNoPlaceHoldsItYet() {
        val r = BuilderRequest(BuilderTask.AROUND, List(TEAM_SIZE) { TeamSlot() }, "cameruptmega")
        val s = step(r, BuildStep.SET).slots[0]
        assertEquals("camerupt" to "cameruptite", s.speciesId to s.item)
    }

    @Test fun speedShowsAllFourPlansAgainstTheRealSpeeds() {
        val slot = set(pinsir)
        val v = step(around(slot), BuildStep.SPEED)
        assertEquals(listOf(SpeedPlan.TAILWIND, SpeedPlan.TRICK_ROOM, SpeedPlan.DUAL, SpeedPlan.NONE), v.speeds.map { it.plan })
        val mine = brain.member(slot)!!.speed
        val before = brain.threats.count { mine > it.speed }
        val by = v.speeds.associateBy { it.plan }
        assertTrue(v.speeds.all { it.of == brain.threats.size && it.firstBefore == before })
        assertEquals(brain.threats.count { mine * 2 > it.speed }, by.getValue(SpeedPlan.TAILWIND).firstAfter)
        assertEquals(brain.threats.count { mine < it.speed }, by.getValue(SpeedPlan.TRICK_ROOM).firstAfter)
        assertEquals(before, by.getValue(SpeedPlan.NONE).firstAfter)
        assertEquals(1, v.speeds.count { it.advised })
        assertFalse("Trick Room is no plan for base 105", by.getValue(SpeedPlan.TRICK_ROOM).advised)
        v.speeds.forEach { s -> assertTrue("${s.plan} has both sides", s.good.isNotEmpty() && s.bad.isNotEmpty()) }
    }

    @Test fun aSlowPokemonIsAdvisedTrickRoom() {
        val v = step(around(set(camerupt)), BuildStep.SPEED)
        assertEquals(SpeedPlan.TRICK_ROOM, v.speeds.single { it.advised }.plan)
        val tr = v.speeds.single { it.advised }
        assertTrue(tr.firstAfter > tr.firstBefore)
    }

    @Test fun whatStopsItStartsWithRockAndNamesOnlyRealMoves() {
        val slot = set(pinsir)
        val v = step(around(slot), BuildStep.STOPS)
        assertEquals("Rock", v.stoppers.first().type)
        assertEquals(4.0, v.stoppers.first().multiplier, 0.0)
        v.stoppers.forEach { s ->
            assertTrue("${s.type} is carried", s.foes.isNotEmpty())
            assertEquals(s.foes.size, s.damage.size)
            assertTrue(s.damage.toString(), s.damage.all { Regex(".+: \\d+ to \\d+%").matches(it) })
        }
        assertEquals(NUMBERS_AFTER_MEGA, v.formNote)
        // The blockers of its own Quick Attack are worth a line when the top foes bring one.
        if (brain.threats.any { it.ability == "armortail" }) assertTrue(v.lines.any { it.key == "stop:priority" })
    }

    @Test fun whoHelpsAsksForTheWorstOpenTypeFirst() {
        val v = step(around(set(pinsir)), BuildStep.HELP)
        assertEquals(BuilderProblem.Type("Rock"), asked.last().problem)
        assertEquals(1, v.choices.size)
        assertTrue(v.lines.isNotEmpty())
    }

    @Test fun aPartnerThatTakesRockMovesTheQuestionOn() {
        val rock = step(around(set(pinsir)), BuildStep.STOPS).stoppers.first().type
        val swampert = BrainFixtures.mon("swampert", "wavecrash", "highhorsepower", "wideguard", "protect", item = "sitrusberry", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0))
        val v = step(around(set(pinsir), swampert), BuildStep.HELP)
        assertTrue(v.lines.toString(), v.lines.any { rock in it.text && it.tone == Tone.GOOD })
        assertFalse("Rock is not asked again", asked.last().problem == BuilderProblem.Type(rock))
    }

    @Test fun supportOffersTheSpeedSetterOfTheChosenPlan() {
        val v = step(around(set(camerupt), style = BuilderStyle.TRICK_ROOM), BuildStep.SUPPORT)
        val setter = v.choices.first()
        val best = setter.best!!
        assertTrue(Role.TRICK_ROOM in brain.member(best.set)!!.roles)
        (listOf(best) + setter.alsoGood).forEach { p ->
            assertTrue(Role.TRICK_ROOM in brain.member(p.set)!!.roles)
            assertTrue("a good line", p.good.isNotEmpty())
            assertEquals(p.speciesId, p.slots[p.place].speciesId)
            if (p.gain < 0) assertTrue("a cost is said", p.catches.isNotEmpty())
        }
        assertNull(best.betterWhen)
        setter.alsoGood.forEach { p -> assertNotNull(p.betterWhen); assertTrue(p.betterAt.isNotEmpty() || p.worseAt.isNotEmpty()) }
        // With neither, nobody is asked to set anything.
        val neither = step(around(set(pinsir), style = BuilderStyle.BALANCE), BuildStep.SUPPORT)
        assertFalse(neither.choices.any { "Tailwind" in it.title || "Trick Room" in it.title })
    }

    @Test fun leftOutPokemonAreNotOffered() {
        val r = around(set(camerupt), style = BuilderStyle.TRICK_ROOM)
        val first = step(r, BuildStep.SUPPORT).choices.first().best!!.speciesId
        val next = step(r.copy(exclude = setOf(first)), BuildStep.SUPPORT).choices
        assertFalse(next.flatMap { listOfNotNull(it.best) + it.alsoGood }.any { it.speciesId == first })
    }

    @Test fun gapsSayWhatIsStillOpen() {
        val v = step(around(set(pinsir)), BuildStep.GAPS)
        assertTrue(v.lines.isNotEmpty())
        assertNull(asked.last().problem)
        assertEquals(1, v.choices.size)
    }

    @Test fun finishKeepsEveryLockAndNamesWhatThePointsAreFor() {
        val main = set(pinsir).copy(locks = SlotLocks(pokemon = true, nature = true, points = true))
        val partners = MetaBrainFixture.usualTeam("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit").map { it.copy(locks = SlotLocks(item = true)) }
        val slots = listOf(main) + partners
        val v = step(around(*slots.toTypedArray()), BuildStep.FINISH)
        slots.forEachIndexed { i, s ->
            val now = v.slots[i]
            assertEquals(s.speciesId, now.speciesId)
            assertEquals("item of ${s.speciesId}", s.item, now.item)
            s.keep.forEach { p -> assertEquals(s.moves[p], now.moves[p]) }
            assertTrue("a purpose for ${s.speciesId}", v.lines.any { pointsPlace(it) == i })
        }
        assertEquals(main.nature to main.sp, v.slots[0].nature to v.slots[0].sp)
        val items = v.slots.mapNotNull { it.item }
        assertEquals("one of each item", items.size, items.distinct().size)
        assertTrue("never worse", brain.score(v.slots).total >= brain.score(slots).total - 1e-9)
    }

    @Test fun aFullTeamIsNotAskedForMore() {
        val full = around(*(listOf(set(pinsir)) + MetaBrainFixture.usualTeam("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit")).toTypedArray())
        for (s in listOf(BuildStep.HELP, BuildStep.SUPPORT, BuildStep.GAPS)) assertEquals("$s", emptyList<BuilderChoice>(), step(full, s).choices)
        assertEquals(emptyList<BuilderRequest>(), asked)
    }

    @Test fun singlesAsksForNoPartnerJobs() {
        val b = BrainFixtures.usageBrain(doubles = false)
        val v = step(around(pinsir), BuildStep.SUPPORT, b)
        val jobs = v.choices.flatMap { listOfNotNull(it.best) + it.alsoGood }.flatMap { it.good + it.catches }.map { it.text } + v.lines.map { it.text }
        assertFalse(jobs.toString(), jobs.any { "Follow Me" in it || "Wide Guard" in it || "partner" in it })
    }

    @Test fun nothingTopTeamsSayUsesPercentOrShorthand() {
        for (slot in listOf(pinsir, camerupt)) {
            val r = around(set(slot))
            for (s in listOf(BuildStep.SET, BuildStep.SPEED, BuildStep.STOPS)) {
                val v = step(r, s)
                val texts = v.lines.map { it.text } + v.speeds.flatMap { it.good + it.bad }
                texts.forEach { assertFalse(it, "HKO" in it) }
            }
        }
    }

    @Test fun theBrainsShortWordsAreWrittenOut() {
        fun p(t: String) = plain(Reason("x", t)).text
        assertEquals("then Wood Hammer 30%, beats it: knocks it out in one hit with Brave Bird", p("then Wood Hammer 30%, beats it: OHKO with Brave Bird"))
        assertEquals("knocks it out in two hits with Brave Bird, it needs two hits back, but you move first", p("2HKO with Brave Bird, it 2HKOs back, but you move first"))
        assertEquals("Rillaboom's Wood Hammer knocks out Garchomp in one hit and 5 more of the top 20", p("Rillaboom's Wood Hammer OHKOs Garchomp and 5 more of the top 20"))
        assertEquals("safe once: Wood Hammer then knocks it out", p("safe once: Wood Hammer then KOs it"))
        assertEquals("Fake Out", p("Fake Out"))
    }

    @Test fun supportPicksSayBothSidesInPlainWords() {
        for (c in step(around(set(camerupt), style = BuilderStyle.TRICK_ROOM), BuildStep.SUPPORT).choices) for (p in listOfNotNull(c.best) + c.alsoGood) {
            assertTrue("a catch for ${p.speciesId}", p.catches.isNotEmpty())
            (p.good + p.catches).forEach { assertFalse(it.text, Regex("(O|\\d)HKO").containsMatchIn(it.text)) }
        }
    }
}
