package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.feature.teams.brainui.useAll
import app.pokihelp.feature.teams.slotWithSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The brain's reasoning holds on the shipped path, where usage is always on (USAGE_WEIGHT 120): SetAdviceTest's cases on a
 * brain with usage, the Trick Room clash, the ability a row belongs to, a second Protect, and two real top sets pinned.
 */
class UsageReasoningTest {
    private val pulses = mon("clawitzer", "dragonpulse", "darkpulse", "waterpulse", "aurasphere", ability = "megalauncher")
    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate")
    private val hatterene = mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect")
    private fun allText(a: BuildAdvice) = (a.natureReasons + a.spReasons + a.abilityReasons + a.moves.flatMap { it.reasons } + a.items.suggested.flatMap { it.reasons }).map { it.text }

    @Test fun clawitzerKeepsItsPulseMovesWithUsage() { // no usage row: a control that usage changes nothing it doesn't list
        for (doubles in listOf(true, false)) for (team in listOf(six(pulses), six(pulses, incineroar))) {
            val a = usageBrain(doubles).buildFor(team, 0)
            assertEquals("doubles=$doubles", emptyList<MoveSuggestion>(), a.changes)
            assertTrue(a.abilityReasons.any { it.text.startsWith("Mega Launcher boosts") }) }
    }

    @Test fun farigirafKeepsTrickRoomAndImprisonWithUsage() {
        val giraf = mon("farigiraf", "trickroom", "imprison", "protect", "expandingforce", ability = "armortail")
        for (doubles in listOf(true, false)) { val a = usageBrain(doubles).buildFor(six(giraf), 0)
            assertTrue("doubles=$doubles ${a.changes}", a.changes.none { it.replaceIndex == 0 || it.replaceIndex == 1 })
            val final = useAll(giraf.moves, a.changes); assertTrue("trickroom" in final && "imprison" in final)
            // Spec: bulky or −Speed. In Doubles the most used Smogon nature comes first (Bold, +Def; 0.18.0 B2); Singles has no row: Trick Room's −Speed.
            if (doubles) assertEquals(Stat.DEF, a.nature.plus) else assertEquals("doubles=$doubles", Stat.SPE, a.nature.minus)
            assertNotEquals(Stat.SPE, a.nature.plus)
            assertEquals(0, a.sp.spe)
            assertTrue(allText(a).none { "outspeed" in it.lowercase() }) }
        assertTrue(usageBrain(true).buildFor(six(giraf), 0).changes.none { it.replaceIndex == 2 })
    }

    @Test fun noTrickRoomSpeedAdviceWithoutASetterWithUsage() {
        val a = usageBrain().buildFor(six(pulses, incineroar, mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", ability = "defiant")), 0)
        assertTrue((a.natureReasons + a.spReasons).none { "Trick Room" in it.text })
        assertNotEquals(Stat.SPE, a.nature.minus)
    }

    @Test fun tailwindGoesOnlyWithItsReasonWithUsage() { // Tailwind is on 99% of Talonflame sets
        val a = usageBrain().buildFor(six(mon("talonflame", "bravebird", "tailwind", "protect", "willowisp"), hatterene), 0)
        val c = a.changes.single { it.replaceIndex == 1 }
        assertEquals("Replaces Tailwind: clashes with your Trick Room", c.reasons.first().text)
        assertTrue(a.moves.none { it.moveId == "tailwind" })
    }

    @Test fun tailwindStaysOutOfATrickRoomTeamWhateverItsUsage() { // the zero-clash rule: Tailwind on 59% of Pelipper sets
        val b = usageBrain()
        val team = six(mon("pelipper", "hurricane", "weatherball", "protect", "wideguard", ability = "drizzle"), hatterene)
        assertTrue(b.buildFor(team, 0).moves.none { it.moveId == "tailwind" })
        val u = b.context.usageFor("pelipper")!!
        assertTrue(u.moves.single { it.first.id == "tailwind" }.second > 0.5)
        val needs = b.builds.needs(b.membersOf(listOf(hatterene)))
        val tw = b.builds.utility(data.movesById.getValue("tailwind"), emptyList(), data.speciesById.getValue("pelipper"), "drizzle", needs, true, false, usage = u)
        assertEquals(0.0, tw.value, 0.0)
        assertEquals(listOf("Clashes with Trick Room"), tw.reasons.map { it.text })
    }

    private fun lift(species: String, move: String, ability: String, picks: List<Pick> = emptyList()): Double {
        val b = usageBrain(); val adv = b.builds; val needs = adv.needs(emptyList())
        val form = data.speciesById.getValue(species); val m = data.movesById.getValue(move); val u = b.context.usageFor(species)!!
        return adv.utility(m, picks, form, ability, needs, false, false, usage = u).value - adv.utility(m, picks, form, ability, needs, false, false).value
    }

    @Test fun usageCountsOnlyForAnAbilityPlayersRun() {
        assertEquals(0.0, lift("pelipper", "weatherball", "keeneye"), 0.0) // Keen Eye: 0.07% of Pelipper sets
        assertTrue(lift("pelipper", "weatherball", "drizzle") > 100.0)
        assertEquals(0.0, lift("sylveon", "hypervoice", "cutecharm"), 0.0) // Cute Charm: 0.1% of Sylveon sets
        assertTrue(lift("sylveon", "hypervoice", "pixilate") > 100.0)
        // The shipped path: the slot's own ability decides which place the tips give up.
        val weatherBall = data.movesById.getValue("weatherball"); val keenEye = mon("pelipper", "weatherball", ability = "keeneye")
        assertEquals(brain().builds.valueOnSlot(keenEye, weatherBall, brain().builds.needs(emptyList())),
            usageBrain().builds.valueOnSlot(keenEye, weatherBall, usageBrain().builds.needs(emptyList())), 0.0)
    }

    @Test fun aSecondProtectGetsNoUsagePoints() { // Detect on 59% of Blaziken sets, Protect on 41%
        val protect = Pick(data.movesById.getValue("protect"), 62.0, emptyList())
        assertEquals(0.0, lift("blaziken", "detect", "speedboost", listOf(protect)), 0.0)
        assertTrue("control: Detect alone is lifted", lift("blaziken", "detect", "speedboost") > 50.0)
    }

    @Test fun aProposalTakesTheAbilityPlayersRunOnATie() { // Flame Body and Gale Wings tie in the table; 99% run Gale Wings
        val p = usageBrain().builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue("talonflame")), emptyList())
        assertEquals("galewings", p.slot.ability)
        assertTrue(p.abilityReasons.single().text, p.abilityReasons.single().text.endsWith("% of sets"))
        assertTrue("tailwind" in p.picks.map { it.move.id })
    }

    /** Usage frozen on 2026-12-21, so a new usage.json can't move these; the weight can. */
    private val frozen by lazy {
        val file = parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText())
        DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, usageFor = SlotUsageLookup(UsageInputs(file, null, null), true, data)))
    }
    private fun topSet(id: String) = frozen.builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue(id)), emptyList()).picks.map { it.move.id }.toSet()

    @Test fun realTopSetsComeOutAsPlayersRunThem() {
        assertEquals(setOf("fakeout", "partingshot", "flareblitz", "darkestlariat"), topSet("incineroar"))
        assertEquals(setOf("fakeout", "grassyglide", "woodhammer", "highhorsepower"), topSet("rillaboom"))
    }
}
